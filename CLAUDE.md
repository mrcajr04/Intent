# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build Commands

Java is not on the WSL PATH. All Gradle commands must be run from the project root using the Windows `cmd.exe` wrapper with Android Studio's JBR explicitly set:

```bash
# Compile Kotlin sources (fastest check — no APK needed)
cmd.exe /c "set JAVA_HOME=C:\Program Files\Android\Android Studio\jbr&& set PATH=C:\Program Files\Android\Android Studio\jbr\bin;%PATH%&& gradlew.bat compileDebugKotlin --no-daemon"

# Run unit tests
cmd.exe /c "set JAVA_HOME=C:\Program Files\Android\Android Studio\jbr&& set PATH=C:\Program Files\Android\Android Studio\jbr\bin;%PATH%&& gradlew.bat testDebugUnitTest --no-daemon"

# Run a single test class
cmd.exe /c "set JAVA_HOME=C:\Program Files\Android\Android Studio\jbr&& set PATH=C:\Program Files\Android\Android Studio\jbr\bin;%PATH%&& gradlew.bat testDebugUnitTest --tests com.example.intent.core.engine.BehaviorStateMachineTest --no-daemon"

# Full debug build
cmd.exe /c "set JAVA_HOME=C:\Program Files\Android\Android Studio\jbr&& set PATH=C:\Program Files\Android\Android Studio\jbr\bin;%PATH%&& gradlew.bat assembleDebug --no-daemon"
```

Tests run as JVM unit tests (no emulator required). Instrumented tests in `androidTest/` require a connected device.

## Architecture Overview

Intent is a mindful screen-time intervention system for Android. It intercepts restricted app launches and presents adaptive friction overlays before granting access. The codebase is mid-implementation (Phase 2 in progress).

### Two-Package Split

There are two source roots with different responsibilities:

| Package | Path | Role |
|---|---|---|
| `com.example.intent` | `src/main/java/com/example/intent/` | Phase 1 engine, UI shell, navigation |
| `com.intent.app` | `src/main/java/com/intent/app/` | Phase 2 platform services, Application class |

This split is **intentional and must be preserved**. Background service hooks (`com.intent.app.platform.*`) must never import from layout or Compose files, and Compose screens must never import from platform service classes directly.

### Core Engine (`com.example.intent.core`)

`BehaviorStateMachine` is the heart of the app. It owns all state and must be the single source of truth — nothing else should make behavioral decisions.

- **`AppState`** — the active screen the user should see (`HOME`, `PROTECTED_WINDOW`, `INTERVENTION_L1/L2/L3`, `OVERRIDE_SCRAMBLE`, `REASON_SELECTION`, `IN_RESTRICTED_APP`, `IN_APP_CHECK_IN`, `GROUNDING_ACTIVE`, `SETUP`)
- **`SystemPhase`** — whether the daily protected window is currently active (`PHASE_1_PROTECTED`) or not (`PHASE_2_CONSCIOUS`)
- **`FrictionLevel`** — dynamically computed friction intensity for Phase 2 opens (`LEVEL_1/2/3`, `AUTO`)

The state machine is driven by explicit callback methods (`onRestrictedAppOpened`, `onReasonSelected`, `onGroundingActivityCompleted`, etc.) called by platform services or UI interactions.

**`IClock`** is injected everywhere time is read. `ProductionClock` wraps `System.currentTimeMillis()`. `SimulativeDeveloperClock` supports `advanceByMinutes`, `setTime`, and a `timeMultiplier` — used only in unit tests and the planned developer panel.

### Application Singleton (`com.intent.app.IntentApplication`)

`IntentApplication` owns the three global singletons: `clock`, `repository`, and `stateMachine`. Retrieve them from any context with `(applicationContext as IntentApplication).stateMachine`. Config is pre-seeded in `onCreate` before the state machine is constructed, so `BehaviorStateMachine.init { evaluateState() }` always finds a populated repository.

### Platform Layer (`com.intent.app.platform`) — Phase 2, in progress

- **`AppInterceptionService`** — `AccessibilityService` stub declared in the manifest. Will listen for `TYPE_WINDOW_STATE_CHANGED` events and call `stateMachine.onRestrictedAppOpened(packageName)`.
- **`OverlayWindowManager`** — will use `SYSTEM_ALERT_WINDOW` to draw a Compose overlay over the intercepted app.

These two classes must remain separate files. The service does detection only; the window manager does rendering only.

### Friction Rules (enforced inside `BehaviorStateMachine`)

| Trigger | Level |
|---|---|
| Default Phase 2 open | L1 |
| 3+ opens in rolling 10-min window | L2 |
| Late night (22:00–07:00) outside bedtime wind-down | L2 |
| Reopen after 30+ continuous minutes in app | L2 |
| 3+ overrides today | L3 |

### Data Layer

`IntentRepository` is an interface. `InMemoryIntentRepository` is the current implementation (Phase 1/2 testing). The addendum specifies Room as the production target — the interface is the seam for that swap.

### Phase Roadmap

- **Phase 1** ✅ — State machine, IClock, in-memory repository, passing unit tests
- **Phase 2** 🔄 — `IntentApplication`, manifest, `AppInterceptionService`, `OverlayWindowManager` (Compose over WindowManager)
- **Phase 3** — Sentence reconstruction UI, Protected Window screen, friction intervention screens
- **Phase 4** — Weekly reflection reports, hold gestures, bedtime wind-down UI, developer panel

### UI Shell

Navigation uses Jetpack Navigation3 (`rememberNavBackStack` / `NavDisplay`). The only current destination is `Main` (key in `NavigationKeys.kt`). New screens add a new key data class and an `entry<NewKey> { }` block in `Navigation.kt`.
