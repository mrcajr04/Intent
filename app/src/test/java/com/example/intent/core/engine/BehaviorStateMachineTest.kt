package com.example.intent.core.engine

import com.example.intent.core.database.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.Calendar

class BehaviorStateMachineTest {

    private lateinit var repository: InMemoryIntentRepository
    private lateinit var clock: SimulativeDeveloperClock
    private lateinit var stateMachine: BehaviorStateMachine

    @Before
    fun setUp() {
        repository = InMemoryIntentRepository()
        
        // Pin the simulated clock to a specific baseline (e.g., 2026-05-21 09:00:00)
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 21, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        clock = SimulativeDeveloperClock(cal.timeInMillis)
        
        // Define baseline configuration
        val config = Configuration(
            restrictedApps = listOf("com.tiktok.app", "com.instagram.app"),
            intentionText = "I want to be more present.",
            chosenActivities = listOf("Stretch briefly", "Drink water", "Sit quietly"),
            weeklyTargetHours = 4, // ~34 mins daily
            vulnerabilityTime = "18:00",
            bedtimeOptional = "22:00",
            updatedAt = clock.getCurrentTimeMs()
        )
        repository.saveConfig(config)
        
        stateMachine = BehaviorStateMachine(repository, clock)
    }

    @Test
    fun testScenario1_FullDayLifecycle() {
        // --- 1. Begin at 9 AM ---
        stateMachine.evaluateState()
        assertEquals(AppState.HOME, stateMachine.currentAppState)
        assertEquals(SystemPhase.PHASE_2_CONSCIOUS, stateMachine.currentSystemPhase)

        // Open restricted app -> Phase 2 Level 1 pause
        stateMachine.onRestrictedAppOpened("com.tiktok.app")
        assertEquals(AppState.INTERVENTION_L1, stateMachine.currentAppState)
        assertEquals(FrictionLevel.LEVEL_1, stateMachine.currentFrictionLevel)

        // Cancel the intervention
        stateMachine.onCancelIntervention()
        assertEquals(AppState.HOME, stateMachine.currentAppState)

        // --- 2. Jump to vulnerability time (6 PM / 18:00) ---
        clock.setTime(18, 0)
        stateMachine.evaluateState()
        assertEquals(SystemPhase.PHASE_1_PROTECTED, stateMachine.currentSystemPhase)
        assertEquals(AppState.PROTECTED_WINDOW, stateMachine.currentAppState)

        // --- 3. Complete 2 grounding activities during window ---
        stateMachine.onStartGroundingActivity("Stretch briefly")
        assertEquals(AppState.GROUNDING_ACTIVE, stateMachine.currentAppState)
        
        // Fast-forward by 2 minutes
        clock.advanceByMinutes(2)
        stateMachine.onGroundingActivityCompleted(completed = true)
        assertEquals(AppState.PROTECTED_WINDOW, stateMachine.currentAppState)

        stateMachine.onStartGroundingActivity("Drink water")
        assertEquals(AppState.GROUNDING_ACTIVE, stateMachine.currentAppState)
        
        // Fast-forward by 1 minute
        clock.advanceByMinutes(1)
        stateMachine.onGroundingActivityCompleted(completed = true)
        assertEquals(AppState.PROTECTED_WINDOW, stateMachine.currentAppState)

        // Verify logs count in repository
        val logs = repository.getActivityLogs()
        assertEquals(2, logs.size)
        assertTrue(logs.all { it.context == "PROTECTED_WINDOW" })

        // --- 4. Attempt to open restricted app during window -> Reconstruction override ---
        stateMachine.onRestrictedAppOpened("com.instagram.app")
        assertEquals(AppState.OVERRIDE_SCRAMBLE, stateMachine.currentAppState)

        // Complete reconstruction
        stateMachine.onReconstructionCompleted()
        assertEquals(AppState.REASON_SELECTION, stateMachine.currentAppState)

        // Select reason chip -> Access granted
        stateMachine.onReasonSelected("STRESSED")
        assertEquals(AppState.IN_RESTRICTED_APP, stateMachine.currentAppState)
        assertEquals("com.instagram.app", stateMachine.inAppTargetPackage)

        // Close app
        stateMachine.onRestrictedAppClosed()
        assertEquals(AppState.PROTECTED_WINDOW, stateMachine.currentAppState)

        // --- 5. Jump past protected window ---
        // 18:00 + 34 minutes + 5 minutes = 18:39
        clock.setTime(18, 39)
        stateMachine.evaluateState()
        assertEquals(SystemPhase.PHASE_2_CONSCIOUS, stateMachine.currentSystemPhase)
        assertEquals(AppState.HOME, stateMachine.currentAppState)

        // --- 6. Simulate rapid reopens (inject 3 opens) -> Level 2 friction ---
        stateMachine.injectRapidReopens(3)
        stateMachine.onRestrictedAppOpened("com.tiktok.app")
        assertEquals(AppState.INTERVENTION_L2, stateMachine.currentAppState)
        assertEquals(FrictionLevel.LEVEL_2, stateMachine.currentFrictionLevel)

        stateMachine.onCancelIntervention()

        // --- 7. Override 3 times -> Level 3 with hold gesture ---
        // Override 1 (already counted in dailyOverrideCount = 1 from the 6 PM override)
        // Let's manually set daily override count to 2, or simulate them
        stateMachine.setOverrideCount(2)
        
        // Perform 3rd override
        stateMachine.onRestrictedAppOpened("com.tiktok.app")
        stateMachine.onL1ContinueTapped() // transitions to reason selection
        stateMachine.onReasonSelected("STRESSED")
        assertEquals(AppState.IN_RESTRICTED_APP, stateMachine.currentAppState)
        stateMachine.onRestrictedAppClosed()

        // Now dailyOverrideCount is 3. The next open should escalate to Level 3
        stateMachine.onRestrictedAppOpened("com.tiktok.app")
        assertEquals(AppState.INTERVENTION_L3, stateMachine.currentAppState)
        assertEquals(FrictionLevel.LEVEL_3, stateMachine.currentFrictionLevel)

        // Complete hold gesture -> Reason -> Access
        stateMachine.onL3HoldCompleted()
        assertEquals(AppState.REASON_SELECTION, stateMachine.currentAppState)
        stateMachine.onReasonSelected("HABIT")
        assertEquals(AppState.IN_RESTRICTED_APP, stateMachine.currentAppState)
        stateMachine.onRestrictedAppClosed()

        // --- 8. Verify weekly report generation ---
        // Trigger report for this week (week starts on Monday, May 18 to Sunday, May 24, 2026)
        val startMs = clock.getCurrentTimeMs() - (3 * 24 * 60 * 60 * 1000L) // roughly Monday
        val endMs = clock.getCurrentTimeMs() + (3 * 24 * 60 * 60 * 1000L)
        
        stateMachine.triggerWeeklyReportGenerationManually("2026-W21", startMs, endMs)
        
        val report = repository.getWeeklyReport("2026-W21")
        assertNotNull(report)
        assertEquals(3, report?.totalOverridesCount)
        assertEquals(2, report?.groundingActivitiesCompletedCount)
        assertEquals("STRESSED", report?.mostCommonOverrideReason) // BORED, HABIT, STRESSED (2 STRESSED count)

        // --- 9. Advance day -> Verify daily state resets ---
        // Day changes from Day 20594 to 20595
        clock.advanceByMinutes(24 * 60)
        stateMachine.evaluateState()
        assertEquals(0, stateMachine.getDailyOverrideCount())
        assertEquals(0, stateMachine.getRecentOpensCount())
        assertEquals(AppState.HOME, stateMachine.currentAppState)
    }

    @Test
    fun testScenario2_BedtimeWindDown() {
        // Set bedtime to 10 PM. Jump to 9:30 PM (21:30) -> Wind-down is active
        clock.setTime(21, 30)
        stateMachine.evaluateState()

        // Open restricted app -> Minimal friction Level 1
        stateMachine.onRestrictedAppOpened("com.tiktok.app")
        assertEquals(FrictionLevel.LEVEL_1, stateMachine.currentFrictionLevel)
        assertEquals(AppState.INTERVENTION_L1, stateMachine.currentAppState)
        stateMachine.onCancelIntervention()

        // Jump to 11 PM (23:00) -> Wind-down expired. Open restricted app -> Level 2 (late night)
        clock.setTime(23, 0)
        stateMachine.evaluateState()
        stateMachine.onRestrictedAppOpened("com.tiktok.app")
        assertEquals(FrictionLevel.LEVEL_2, stateMachine.currentFrictionLevel)
        assertEquals(AppState.INTERVENTION_L2, stateMachine.currentAppState)
    }

    @Test
    fun testScenario3_CompulsivePatternEscationAndDecay() {
        // Inject 3 rapid reopens
        stateMachine.injectRapidReopens(3)
        stateMachine.onRestrictedAppOpened("com.tiktok.app")
        assertEquals(FrictionLevel.LEVEL_2, stateMachine.currentFrictionLevel)
        stateMachine.onCancelIntervention()

        // Set override count to 3
        stateMachine.setOverrideCount(3)
        stateMachine.onRestrictedAppOpened("com.tiktok.app")
        assertEquals(FrictionLevel.LEVEL_3, stateMachine.currentFrictionLevel)
        stateMachine.onCancelIntervention()

        // Decay: advance time by 15 minutes (rolling 10 minutes clears rapid reopens)
        // Reset override count to 0 to simulate new day or manual decay
        stateMachine.setOverrideCount(0)
        clock.advanceByMinutes(15)
        stateMachine.evaluateState()
        
        stateMachine.onRestrictedAppOpened("com.tiktok.app")
        assertEquals(FrictionLevel.LEVEL_1, stateMachine.currentFrictionLevel)
    }

    @Test
    fun testScenario4_InSessionCheckIn() {
        // Open app
        stateMachine.onRestrictedAppOpened("com.tiktok.app")
        stateMachine.onL1ContinueTapped()
        stateMachine.onReasonSelected("BORED")
        assertEquals(AppState.IN_RESTRICTED_APP, stateMachine.currentAppState)

        // Remain in app for 45 minutes
        clock.advanceByMinutes(45)
        stateMachine.evaluateState()
        assertEquals(AppState.IN_APP_CHECK_IN, stateMachine.currentAppState)

        // Tap "Keep going"
        stateMachine.onCheckInDismissed(keepGoing = true)
        assertEquals(AppState.IN_RESTRICTED_APP, stateMachine.currentAppState)
    }
}
