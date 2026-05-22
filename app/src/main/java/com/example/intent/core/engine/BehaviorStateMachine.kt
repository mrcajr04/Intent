package com.example.intent.core.engine

import com.example.intent.core.database.*
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppState {
    SETUP,
    HOME,
    PROTECTED_WINDOW,
    OVERRIDE_SCRAMBLE,
    REASON_SELECTION,
    INTERVENTION_L1,
    INTERVENTION_L2,
    INTERVENTION_L3,
    IN_APP_CHECK_IN,
    IN_RESTRICTED_APP,
    GROUNDING_ACTIVE
}

enum class SystemPhase {
    NONE,
    PHASE_1_PROTECTED,
    PHASE_2_CONSCIOUS
}

enum class FrictionLevel {
    AUTO,
    LEVEL_1,
    LEVEL_2,
    LEVEL_3
}

class BehaviorStateMachine(
    private val repository: IntentRepository,
    private val clock: IClock
) {
    // Current state variables — currentAppState is backed by a StateFlow so the UI
    // can observe transitions without polling.
    private val _appState = MutableStateFlow(AppState.SETUP)
    val appState: StateFlow<AppState> = _appState.asStateFlow()

    var currentAppState: AppState
        get() = _appState.value
        private set(value) { _appState.value = value }

    var currentSystemPhase: SystemPhase = SystemPhase.NONE
        private set

    var currentFrictionLevel: FrictionLevel = FrictionLevel.LEVEL_1
        private set

    // Tracking variables
    private val recentOpenTimestamps = mutableListOf<Long>()
    private var dailyOverrideCount = 0
    private var lastActivityDayNumber = -1
    
    // In-session tracking
    private var inAppStartTimeMs: Long = 0
    var inAppTargetPackage: String? = null
        private set
    private var hasTriggeredCheckInForCurrentSession = false
    private var lastSessionWasExtended = false

    // Grounding Activity tracking
    var activeGroundingActivityName: String? = null
        private set
    private var activeGroundingTimerStartMs: Long = 0

    // Developer State Force overrides
    private var forcedFrictionLevel: FrictionLevel = FrictionLevel.AUTO
    private var forcedIsNight: Boolean? = null
    private var forcedIsBedtimeWindDown: Boolean? = null

    // Standard grounding durations in milliseconds
    private val groundingActivityDurations = mapOf(
        "Stretch briefly" to 2 * 60 * 1000L,
        "Drink water" to 1 * 60 * 1000L,
        "Do 10 pushups" to 1 * 60 * 1000L,
        "Walk around the block" to 5 * 60 * 1000L,
        "Relax your shoulders" to 1 * 60 * 1000L,
        "Do a plank" to 2 * 60 * 1000L,
        "Read one page" to 3 * 60 * 1000L,
        "Journal for 2 min" to 2 * 60 * 1000L,
        "Breathe slowly" to 2 * 60 * 1000L,
        "Sit quietly" to 3 * 60 * 1000L,
        "Step outside" to 4 * 60 * 1000L,
        "Get sunlight" to 3 * 60 * 1000L,
        "Listen to one song" to 3 * 60 * 1000L,
        "Meditate briefly" to 4 * 60 * 1000L,
        "Tidy workspace" to 3 * 60 * 1000L,
        "Make the bed" to 3 * 60 * 1000L,
        "Clean a small area" to 4 * 60 * 1000L,
        "Practice guitar briefly" to 3 * 60 * 1000L
    )

    init {
        evaluateState()
    }

    fun getDailyOverrideCount(): Int = dailyOverrideCount
    fun getRecentOpensCount(): Int = recentOpenTimestamps.size

    /**
     * Re-evaluates system phase, updates active state, and checks thresholds.
     */
    fun evaluateState() {
        val config = repository.getConfig()
        if (config == null) {
            currentAppState = AppState.SETUP
            currentSystemPhase = SystemPhase.NONE
            return
        }

        if (currentAppState == AppState.SETUP) {
            currentAppState = AppState.HOME
        }

        val now = clock.getCurrentTimeMs()
        updateDayTracking(now)
        checkWeeklyReportRollover(now)

        // Determine current phase
        currentSystemPhase = calculateSystemPhase(now, config)

        // Transition states based on phase and timing
        if (currentSystemPhase == SystemPhase.PHASE_1_PROTECTED && currentAppState == AppState.HOME) {
            currentAppState = AppState.PROTECTED_WINDOW
        } else if (currentSystemPhase == SystemPhase.PHASE_2_CONSCIOUS && currentAppState == AppState.PROTECTED_WINDOW) {
            currentAppState = AppState.HOME
        }

        // Handle in-app tracking
        if (currentAppState == AppState.IN_RESTRICTED_APP) {
            val elapsedMs = now - inAppStartTimeMs
            // Scenario 4: Continuous session check-in at 45 minutes
            val checkInThresholdMs = 45 * 60 * 1000L
            if (elapsedMs >= checkInThresholdMs && !hasTriggeredCheckInForCurrentSession) {
                currentAppState = AppState.IN_APP_CHECK_IN
                hasTriggeredCheckInForCurrentSession = true
            }

            // Extended session marker (30+ minutes)
            val extendedSessionThresholdMs = 30 * 60 * 1000L
            if (elapsedMs >= extendedSessionThresholdMs) {
                lastSessionWasExtended = true
            }
        }
    }

    /**
     * Cleans up open timestamps older than 10 minutes.
     */
    private fun cleanRecentOpenTimestamps(now: Long) {
        val tenMinutesAgo = now - (10 * 60 * 1000L)
        recentOpenTimestamps.removeAll { it < tenMinutesAgo }
    }

    /**
     * Updates daily tracking variable and resets counters on day change.
     */
    private fun updateDayTracking(now: Long) {
        val currentDay = getDayNumber(now)
        if (lastActivityDayNumber == -1) {
            lastActivityDayNumber = currentDay
            // Load initial override count from repository for today
            val todayStart = getDayStartMs(now)
            dailyOverrideCount = repository.getOverrideEventsInRange(todayStart, now).size
        } else if (currentDay > lastActivityDayNumber) {
            lastActivityDayNumber = currentDay
            dailyOverrideCount = 0
            recentOpenTimestamps.clear()
            lastSessionWasExtended = false
        }
    }

    /**
     * Checks if a new week has started and generates the WeeklyReport for the previous week.
     */
    private fun checkWeeklyReportRollover(now: Long) {
        val currentWeek = getWeekIdentifier(now)
        // Check if we need to generate reports for past weeks with data
        val reports = repository.getWeeklyReports()
        if (reports.none { it.weekIdentifier == currentWeek }) {
            // Find last recorded event/log to see if there's data from a previous week
            val allEvents = repository.getOverrideEvents()
            val allLogs = repository.getActivityLogs()
            
            val earliestTimestamp = listOfNotNull(
                allEvents.map { it.timestamp }.minOrNull(),
                allLogs.map { it.timestamp }.minOrNull()
            ).minOrNull()

            if (earliestTimestamp != null) {
                var tempTime = earliestTimestamp
                while (tempTime < now) {
                    val tempWeekId = getWeekIdentifier(tempTime)
                    if (tempWeekId != currentWeek && reports.none { it.weekIdentifier == tempWeekId }) {
                        val startOfWeek = getWeekStartMs(tempTime)
                        val endOfWeek = startOfWeek + (7 * 24 * 60 * 60 * 1000L) - 1
                        val report = generateWeeklyReport(tempWeekId, startOfWeek, endOfWeek)
                        repository.insertWeeklyReport(report)
                    }
                    // Move to next week
                    tempTime += 7 * 24 * 60 * 60 * 1000L
                }
            }
        }
    }

    private fun generateWeeklyReport(weekId: String, startMs: Long, endMs: Long): WeeklyReport {
        val logs = repository.getActivityLogsInRange(startMs, endMs)
        val overrides = repository.getOverrideEventsInRange(startMs, endMs)
        
        val totalGrounding = logs.size
        val breakdown = logs.groupBy { it.activityName }.mapValues { it.value.size }
        
        val totalOverrides = overrides.size
        val reasonCounts = overrides.groupBy { it.reasonChipSelected }.mapValues { it.value.size }
        val mostCommonReason = reasonCounts.maxByOrNull { it.value }?.key ?: "NONE"
        
        val activeDays = logs.map { it.dayNumber }.distinct().size
        val consistencyScore = if (activeDays > 0) (activeDays * 100) / 7 else 0
        
        val protectedWindowsCompletedCount = logs.filter { it.context == "PROTECTED_WINDOW" }.map { it.dayNumber }.distinct().size

        return WeeklyReport(
            weekIdentifier = weekId,
            startTimestamp = startMs,
            endTimestamp = endMs,
            protectedWindowsCompleted = protectedWindowsCompletedCount,
            groundingActivitiesCompletedCount = totalGrounding,
            activitiesBreakdown = breakdown,
            totalOverridesCount = totalOverrides,
            mostCommonOverrideReason = mostCommonReason,
            weeklyConsistencyScore = consistencyScore
        )
    }

    fun triggerWeeklyReportGenerationManually(weekId: String, startMs: Long, endMs: Long) {
        val report = generateWeeklyReport(weekId, startMs, endMs)
        repository.insertWeeklyReport(report)
    }

    /**
     * Determines whether we are in Phase 1 (Protected Window) or Phase 2.
     */
    private fun calculateSystemPhase(now: Long, config: Configuration): SystemPhase {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        
        // Parse vulnerability time e.g. "18:00"
        val parts = config.vulnerabilityTime.split(":")
        if (parts.size != 2) return SystemPhase.PHASE_2_CONSCIOUS
        val vulnHour = parts[0].toIntOrNull() ?: 0
        val vulnMin = parts[1].toIntOrNull() ?: 0

        val vulnStartCal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, vulnHour)
            set(Calendar.MINUTE, vulnMin)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val vulnStartMs = vulnStartCal.timeInMillis
        val durationMs = (config.weeklyTargetHours * 60 * 60 * 1000L) / 7

        return if (now >= vulnStartMs && now < (vulnStartMs + durationMs)) {
            SystemPhase.PHASE_1_PROTECTED
        } else {
            SystemPhase.PHASE_2_CONSCIOUS
        }
    }

    /**
     * Computes the active friction level in Phase 2 based on rules.
     */
    private fun computeFrictionLevel(now: Long, config: Configuration): FrictionLevel {
        if (forcedFrictionLevel != FrictionLevel.AUTO) {
            return forcedFrictionLevel
        }

        // Rule 1: Level 3 Escalation on 3+ overrides today
        if (dailyOverrideCount >= 3) {
            return FrictionLevel.LEVEL_3
        }

        // Rule 2: Level 2 on 3+ opens in rolling 10-minute window
        cleanRecentOpenTimestamps(now)
        if (recentOpenTimestamps.size >= 3) {
            return FrictionLevel.LEVEL_2
        }

        // Rule 3: Level 2 on late night opens (10 PM to 7 AM) unless Bedtime Wind-Down is active
        val windDownActive = isBedtimeWindDownActive(now, config)
        val nightActive = isNightTimeActive(now)
        if (nightActive && !windDownActive) {
            return FrictionLevel.LEVEL_2
        }

        // Rule 4: Level 2 on reopen after an extended session (30+ continuous minutes)
        if (lastSessionWasExtended) {
            return FrictionLevel.LEVEL_2
        }

        return FrictionLevel.LEVEL_1
    }

    private fun isNightTimeActive(now: Long): Boolean {
        forcedIsNight?.let { return it }
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return hour >= 22 || hour < 7
    }

    private fun isBedtimeWindDownActive(now: Long, config: Configuration): Boolean {
        forcedIsBedtimeWindDown?.let { return it }
        val bedtime = config.bedtimeOptional ?: return false
        val parts = bedtime.split(":")
        if (parts.size != 2) return false
        val bedtimeHour = parts[0].toIntOrNull() ?: 0
        val bedtimeMin = parts[1].toIntOrNull() ?: 0

        val bedtimeCal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, bedtimeHour)
            set(Calendar.MINUTE, bedtimeMin)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val bedtimeMs = bedtimeCal.timeInMillis
        val windDownStartMs = bedtimeMs - (60 * 60 * 1000L) // 1 hour prior

        return now >= windDownStartMs && now < bedtimeMs
    }

    // Callbacks from platform interception / User interactions
    fun onRestrictedAppOpened(packageName: String) {
        val config = repository.getConfig() ?: return
        if (!config.restrictedApps.contains(packageName)) return

        val now = clock.getCurrentTimeMs()
        inAppTargetPackage = packageName
        hasTriggeredCheckInForCurrentSession = false

        // Compute friction and record open event
        evaluateState()

        if (currentSystemPhase == SystemPhase.PHASE_1_PROTECTED) {
            currentAppState = AppState.OVERRIDE_SCRAMBLE
        } else {
            // Apply Phase 2 friction level
            val friction = computeFrictionLevel(now, config)
            currentFrictionLevel = friction

            // Consume/Reset extended session flag upon trigger
            if (lastSessionWasExtended) {
                lastSessionWasExtended = false
            }

            // Record open timestamp
            cleanRecentOpenTimestamps(now)
            recentOpenTimestamps.add(now)

            when (friction) {
                FrictionLevel.LEVEL_1 -> currentAppState = AppState.INTERVENTION_L1
                FrictionLevel.LEVEL_2 -> currentAppState = AppState.INTERVENTION_L2
                FrictionLevel.LEVEL_3 -> currentAppState = AppState.INTERVENTION_L3
                else -> currentAppState = AppState.INTERVENTION_L1
            }
        }
    }

    fun onRestrictedAppClosed() {
        if (currentAppState == AppState.IN_RESTRICTED_APP || currentAppState == AppState.IN_APP_CHECK_IN) {
            inAppTargetPackage = null
            evaluateState()
            currentAppState = if (currentSystemPhase == SystemPhase.PHASE_1_PROTECTED) {
                AppState.PROTECTED_WINDOW
            } else {
                AppState.HOME
            }
        }
    }

    fun onReconstructionCompleted() {
        if (currentAppState == AppState.OVERRIDE_SCRAMBLE) {
            currentAppState = AppState.REASON_SELECTION
        }
    }

    fun onReasonSelected(reason: String) {
        val now = clock.getCurrentTimeMs()
        val phaseVal = if (currentSystemPhase == SystemPhase.PHASE_1_PROTECTED) 1 else 2
        val frictionInt = if (phaseVal == 1) 0 else currentFrictionLevel.ordinal

        val event = OverrideEvent(
            timestamp = now,
            phase = phaseVal,
            frictionLevelTriggered = frictionInt,
            reasonChipSelected = reason,
            targetAppPackage = inAppTargetPackage ?: ""
        )
        repository.insertOverrideEvent(event)
        
        dailyOverrideCount++
        
        // Grant app entry
        currentAppState = AppState.IN_RESTRICTED_APP
        inAppStartTimeMs = now
    }

    fun onL1ContinueTapped() {
        if (currentAppState == AppState.INTERVENTION_L1) {
            currentAppState = AppState.REASON_SELECTION
        }
    }

    fun onL2ContinueTapped() {
        if (currentAppState == AppState.INTERVENTION_L2) {
            currentAppState = AppState.REASON_SELECTION
        }
    }

    fun onL3HoldCompleted() {
        if (currentAppState == AppState.INTERVENTION_L3) {
            currentAppState = AppState.REASON_SELECTION
        }
    }

    fun onCancelIntervention() {
        currentAppState = if (currentSystemPhase == SystemPhase.PHASE_1_PROTECTED) {
            AppState.PROTECTED_WINDOW
        } else {
            AppState.HOME
        }
        inAppTargetPackage = null
    }

    // Grounding Activities
    fun onStartGroundingActivity(activityName: String) {
        activeGroundingActivityName = activityName
        activeGroundingTimerStartMs = clock.getCurrentTimeMs()
        currentAppState = AppState.GROUNDING_ACTIVE
    }

    fun getActiveGroundingRemainingSeconds(): Long {
        val durationMs = groundingActivityDurations[activeGroundingActivityName] ?: (3 * 60 * 1000L)
        val elapsedMs = clock.getCurrentTimeMs() - activeGroundingTimerStartMs
        val remainingMs = durationMs - elapsedMs
        return if (remainingMs > 0) remainingMs / 1000 else 0
    }

    fun onGroundingActivityCompleted(completed: Boolean) {
        val activityName = activeGroundingActivityName ?: return
        if (completed) {
            val now = clock.getCurrentTimeMs()
            val contextVal = if (currentSystemPhase == SystemPhase.PHASE_1_PROTECTED) {
                "PROTECTED_WINDOW"
            } else {
                "FRICTION_INTERVENTION"
            }
            val log = ActivityLog(
                activityName = activityName,
                timestamp = now,
                context = contextVal,
                dayNumber = lastActivityDayNumber
            )
            repository.insertActivityLog(log)
        }

        activeGroundingActivityName = null
        evaluateState()
        currentAppState = if (currentSystemPhase == SystemPhase.PHASE_1_PROTECTED) {
            AppState.PROTECTED_WINDOW
        } else {
            AppState.HOME
        }
    }

    // In-App Check-In interaction
    fun onCheckInDismissed(keepGoing: Boolean) {
        if (currentAppState == AppState.IN_APP_CHECK_IN) {
            if (keepGoing) {
                currentAppState = AppState.IN_RESTRICTED_APP
                // Reset check-in trigger so it doesn't immediately reappear
                hasTriggeredCheckInForCurrentSession = true
            } else {
                onRestrictedAppClosed()
            }
        }
    }

    // Developer state manipulation APIs
    fun forceFrictionLevel(level: FrictionLevel) {
        forcedFrictionLevel = level
        evaluateState()
    }

    fun injectRapidReopens(count: Int) {
        val now = clock.getCurrentTimeMs()
        recentOpenTimestamps.clear()
        for (i in 0 until count) {
            recentOpenTimestamps.add(now - (i * 1000))
        }
        evaluateState()
    }

    fun setOverrideCount(count: Int) {
        dailyOverrideCount = count
        evaluateState()
    }

    fun toggleLateNight(isNight: Boolean?) {
        forcedIsNight = isNight
        evaluateState()
    }

    fun toggleBedtimeWindDown(isWindDown: Boolean?) {
        forcedIsBedtimeWindDown = isWindDown
        evaluateState()
    }

    fun resetAllState() {
        repository.clearAll()
        recentOpenTimestamps.clear()
        dailyOverrideCount = 0
        lastActivityDayNumber = -1
        inAppTargetPackage = null
        hasTriggeredCheckInForCurrentSession = false
        lastSessionWasExtended = false
        activeGroundingActivityName = null
        forcedFrictionLevel = FrictionLevel.AUTO
        forcedIsNight = null
        forcedIsBedtimeWindDown = null
        currentAppState = AppState.SETUP
        currentSystemPhase = SystemPhase.NONE
    }

    fun clearWeeklyDataOnly() {
        repository.clearActivityLogs()
        repository.clearOverrideEvents()
        repository.clearWeeklyReports()
        recentOpenTimestamps.clear()
        dailyOverrideCount = 0
        lastSessionWasExtended = false
        evaluateState()
    }

    // Date Utilities
    private fun getDayNumber(timestamp: Long): Int {
        val tz = TimeZone.getDefault()
        val offset = tz.getOffset(timestamp)
        return ((timestamp + offset) / (24 * 60 * 60 * 1000)).toInt()
    }

    private fun getDayStartMs(timestamp: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun getWeekStartMs(timestamp: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timestamp
            set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun getWeekIdentifier(timestamp: Long): String {
        val sdf = SimpleDateFormat("yyyy-'W'ww", Locale.US)
        return sdf.format(Date(timestamp))
    }
}
