package com.intent.app.platform

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.example.intent.core.engine.AppState
import com.intent.app.IntentApplication

class AppInterceptionService : AccessibilityService() {

    private lateinit var overlayWindowManager: OverlayWindowManager

    // Packages that produce TYPE_WINDOW_STATE_CHANGED but are never restricted apps.
    // The state machine also self-filters, but skipping these early avoids unnecessary
    // repository lookups on every launcher/system chrome interaction.
    private val ignoredPackages = setOf(
        "android",
        "com.android.systemui",
        "com.android.launcher",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.example.intent"   // own app UI windows
    )

    private val interventionStates = setOf(
        AppState.INTERVENTION_L1,
        AppState.INTERVENTION_L2,
        AppState.INTERVENTION_L3,
        AppState.OVERRIDE_SCRAMBLE
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlayWindowManager = OverlayWindowManager(this)
        Log.d(TAG, "Service connected — OverlayWindowManager ready")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val packageName = event.packageName?.toString()
        if (packageName.isNullOrBlank() || packageName in ignoredPackages) return

        val app = application as? IntentApplication ?: run {
            Log.w(TAG, "Application context is not IntentApplication — skipping event")
            return
        }

        // Diagnostic: flag monitored (restricted) packages for easier tracing during Phase 2 QA
        val isMonitored = app.repository.getConfig()
            ?.restrictedApps
            ?.contains(packageName) == true

        Log.d(TAG, "Window → $packageName${if (isMonitored) " [MONITORED — notifying engine]" else ""}")

        // onRestrictedAppOpened self-filters: returns immediately if the package is not
        // in the restricted list, so calling it unconditionally here is safe.
        app.stateMachine.onRestrictedAppOpened(packageName)

        val newState = app.stateMachine.currentAppState
        if (newState !in interventionStates) return

        // Capture state now — the lambda must reference the state that triggered this
        // overlay, not whatever state the machine is in when the button is tapped later.
        val capturedState = newState
        val intentionText = app.repository.getConfig()?.intentionText
            ?: "I want to be more present."

        Log.d(TAG, "Intervention triggered — state=$capturedState, showing overlay")

        overlayWindowManager.showOverlay(
            intentionText = intentionText,
            onNeverMind = {
                app.stateMachine.onCancelIntervention()
                triggerHomeRedirect()
                Log.d(TAG, "User chose Never Mind — home redirect issued")
            },
            onContinue = {
                when (capturedState) {
                    AppState.INTERVENTION_L1 -> app.stateMachine.onL1ContinueTapped()
                    AppState.INTERVENTION_L2 -> app.stateMachine.onL2ContinueTapped()
                    AppState.INTERVENTION_L3 -> app.stateMachine.onL3HoldCompleted()
                    AppState.OVERRIDE_SCRAMBLE -> app.stateMachine.onReconstructionCompleted()
                    else -> {}
                }
                Log.d(TAG, "User chose Continue — engine state=${app.stateMachine.currentAppState}")
            }
        )
    }

    override fun onInterrupt() {
        Log.d(TAG, "Service interrupted by system")
    }

    /**
     * Sends the user to the home screen. Called when an intervention is cancelled or
     * the user backs out — prevents the restricted app from remaining in the foreground.
     */
    fun triggerHomeRedirect() {
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    companion object {
        private const val TAG = "AppInterceptionService"
    }
}
