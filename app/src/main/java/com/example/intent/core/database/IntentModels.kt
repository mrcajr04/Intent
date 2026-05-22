package com.example.intent.core.database

data class Configuration(
    val id: String = "current_config",
    val restrictedApps: List<String>,
    val intentionText: String,
    val chosenActivities: List<String>,
    val weeklyTargetHours: Int,
    val vulnerabilityTime: String, // HH:mm
    val bedtimeOptional: String?, // HH:mm
    val updatedAt: Long
)

data class ActivityLog(
    val id: Long = 0,
    val activityName: String,
    val timestamp: Long,
    val context: String, // "PROTECTED_WINDOW" | "FRICTION_INTERVENTION"
    val dayNumber: Int
)

data class OverrideEvent(
    val id: Long = 0,
    val timestamp: Long,
    val phase: Int, // 1 (Protected Window) vs 2 (Conscious Access Layer)
    val frictionLevelTriggered: Int,
    val reasonChipSelected: String, // "STRESSED" | "BORED" | "HABIT" | "LONELY" | "AVOIDING" | "BREAK" | "OTHER"
    val targetAppPackage: String
)

data class WeeklyReport(
    val weekIdentifier: String, // YYYY-Www
    val startTimestamp: Long,
    val endTimestamp: Long,
    val protectedWindowsCompleted: Int,
    val groundingActivitiesCompletedCount: Int,
    val activitiesBreakdown: Map<String, Int>, // Activity name -> count
    val totalOverridesCount: Int,
    val mostCommonOverrideReason: String,
    val weeklyConsistencyScore: Int // Percentage of targeted days fulfilled
)
