package com.intent.app.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "configuration")
data class ConfigurationEntity(
    @PrimaryKey val id: String,
    val restrictedApps: List<String>,
    val intentionText: String,
    val chosenActivities: List<String>,
    val weeklyTargetHours: Int,
    val vulnerabilityTime: String,
    val bedtimeOptional: String?,
    val updatedAt: Long
)

@Entity(tableName = "activity_log")
data class ActivityLogEntity(
    @PrimaryKey val id: String,
    val activityName: String,
    val timestamp: Long,
    val context: String,
    val dayNumber: Int
)

@Entity(tableName = "override_event")
data class OverrideEventEntity(
    @PrimaryKey val id: String,
    val timestamp: Long,
    val phase: Int,
    val frictionLevelTriggered: Int,
    val reasonChipSelected: String,
    val targetAppPackage: String
)

@Entity(tableName = "weekly_report")
data class WeeklyReportEntity(
    @PrimaryKey val weekIdentifier: String,
    val startTimestamp: Long,
    val endTimestamp: Long,
    val protectedWindowsCompleted: Int,
    val groundingActivitiesCompletedCount: Int,
    val activitiesBreakdown: Map<String, Int>,
    val totalOverridesCount: Int,
    val mostCommonOverrideReason: String,
    val weeklyConsistencyScore: Int
)
