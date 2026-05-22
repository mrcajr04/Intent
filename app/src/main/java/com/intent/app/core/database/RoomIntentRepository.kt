package com.intent.app.core.database

import com.example.intent.core.database.ActivityLog
import com.example.intent.core.database.Configuration
import com.example.intent.core.database.IntentRepository
import com.example.intent.core.database.OverrideEvent
import com.example.intent.core.database.WeeklyReport
import java.util.UUID

class RoomIntentRepository(private val db: AppDatabase) : IntentRepository {

    // ── Configuration ─────────────────────────────────────────────────────────

    override fun getConfig(): Configuration? =
        db.configurationDao().getById(CONFIGURATION_ID)?.toDomain()

    override fun saveConfig(config: Configuration) =
        db.configurationDao().insert(config.toEntity())

    // ── Activity logs ─────────────────────────────────────────────────────────

    override fun getActivityLogs(): List<ActivityLog> =
        db.activityLogDao().getAll().map { it.toDomain() }

    override fun getActivityLogsInRange(startMs: Long, endMs: Long): List<ActivityLog> =
        db.activityLogDao().getInRange(startMs, endMs).map { it.toDomain() }

    override fun insertActivityLog(log: ActivityLog) =
        db.activityLogDao().insert(log.toEntity())

    override fun clearActivityLogs() =
        db.activityLogDao().deleteAll()

    // ── Override events ───────────────────────────────────────────────────────

    override fun getOverrideEvents(): List<OverrideEvent> =
        db.overrideEventDao().getAll().map { it.toDomain() }

    override fun getOverrideEventsInRange(startMs: Long, endMs: Long): List<OverrideEvent> =
        db.overrideEventDao().getInRange(startMs, endMs).map { it.toDomain() }

    override fun insertOverrideEvent(event: OverrideEvent) =
        db.overrideEventDao().insert(event.toEntity())

    override fun clearOverrideEvents() =
        db.overrideEventDao().deleteAll()

    // ── Weekly reports ────────────────────────────────────────────────────────

    override fun getWeeklyReports(): List<WeeklyReport> =
        db.weeklyReportDao().getAll().map { it.toDomain() }

    override fun getWeeklyReport(weekIdentifier: String): WeeklyReport? =
        db.weeklyReportDao().getById(weekIdentifier)?.toDomain()

    override fun insertWeeklyReport(report: WeeklyReport) =
        db.weeklyReportDao().insert(report.toEntity())

    override fun clearWeeklyReports() =
        db.weeklyReportDao().deleteAll()

    // ── Clear all ─────────────────────────────────────────────────────────────

    override fun clearAll() {
        db.configurationDao().deleteAll()
        clearActivityLogs()
        clearOverrideEvents()
        clearWeeklyReports()
    }

    // ── Mapping helpers ───────────────────────────────────────────────────────

    private fun ConfigurationEntity.toDomain() = Configuration(
        id = id,
        restrictedApps = restrictedApps,
        intentionText = intentionText,
        chosenActivities = chosenActivities,
        weeklyTargetHours = weeklyTargetHours,
        vulnerabilityTime = vulnerabilityTime,
        bedtimeOptional = bedtimeOptional,
        updatedAt = updatedAt
    )

    private fun Configuration.toEntity() = ConfigurationEntity(
        id = id,
        restrictedApps = restrictedApps,
        intentionText = intentionText,
        chosenActivities = chosenActivities,
        weeklyTargetHours = weeklyTargetHours,
        vulnerabilityTime = vulnerabilityTime,
        bedtimeOptional = bedtimeOptional,
        updatedAt = updatedAt
    )

    private fun ActivityLogEntity.toDomain() = ActivityLog(
        id = 0L,
        activityName = activityName,
        timestamp = timestamp,
        context = context,
        dayNumber = dayNumber
    )

    private fun ActivityLog.toEntity() = ActivityLogEntity(
        id = UUID.randomUUID().toString(),
        activityName = activityName,
        timestamp = timestamp,
        context = context,
        dayNumber = dayNumber
    )

    private fun OverrideEventEntity.toDomain() = OverrideEvent(
        id = 0L,
        timestamp = timestamp,
        phase = phase,
        frictionLevelTriggered = frictionLevelTriggered,
        reasonChipSelected = reasonChipSelected,
        targetAppPackage = targetAppPackage
    )

    private fun OverrideEvent.toEntity() = OverrideEventEntity(
        id = UUID.randomUUID().toString(),
        timestamp = timestamp,
        phase = phase,
        frictionLevelTriggered = frictionLevelTriggered,
        reasonChipSelected = reasonChipSelected,
        targetAppPackage = targetAppPackage
    )

    private fun WeeklyReportEntity.toDomain() = WeeklyReport(
        weekIdentifier = weekIdentifier,
        startTimestamp = startTimestamp,
        endTimestamp = endTimestamp,
        protectedWindowsCompleted = protectedWindowsCompleted,
        groundingActivitiesCompletedCount = groundingActivitiesCompletedCount,
        activitiesBreakdown = activitiesBreakdown,
        totalOverridesCount = totalOverridesCount,
        mostCommonOverrideReason = mostCommonOverrideReason,
        weeklyConsistencyScore = weeklyConsistencyScore
    )

    private fun WeeklyReport.toEntity() = WeeklyReportEntity(
        weekIdentifier = weekIdentifier,
        startTimestamp = startTimestamp,
        endTimestamp = endTimestamp,
        protectedWindowsCompleted = protectedWindowsCompleted,
        groundingActivitiesCompletedCount = groundingActivitiesCompletedCount,
        activitiesBreakdown = activitiesBreakdown,
        totalOverridesCount = totalOverridesCount,
        mostCommonOverrideReason = mostCommonOverrideReason,
        weeklyConsistencyScore = weeklyConsistencyScore
    )

    companion object {
        private const val CONFIGURATION_ID = "current_config"
    }
}
