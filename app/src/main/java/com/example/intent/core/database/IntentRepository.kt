package com.example.intent.core.database

interface IntentRepository {
    fun getConfig(): Configuration?
    fun saveConfig(config: Configuration)
    
    fun getActivityLogs(): List<ActivityLog>
    fun getActivityLogsInRange(startMs: Long, endMs: Long): List<ActivityLog>
    fun insertActivityLog(log: ActivityLog)
    fun clearActivityLogs()
    
    fun getOverrideEvents(): List<OverrideEvent>
    fun getOverrideEventsInRange(startMs: Long, endMs: Long): List<OverrideEvent>
    fun insertOverrideEvent(event: OverrideEvent)
    fun clearOverrideEvents()
    
    fun getWeeklyReports(): List<WeeklyReport>
    fun getWeeklyReport(weekIdentifier: String): WeeklyReport?
    fun insertWeeklyReport(report: WeeklyReport)
    fun clearWeeklyReports()
    
    fun clearAll()
}

class InMemoryIntentRepository : IntentRepository {
    private var config: Configuration? = null
    private val activityLogs = mutableListOf<ActivityLog>()
    private val overrideEvents = mutableListOf<OverrideEvent>()
    private val weeklyReports = mutableMapOf<String, WeeklyReport>()
    
    private var activityLogIdCounter = 1L
    private var overrideEventIdCounter = 1L

    override fun getConfig(): Configuration? = config

    override fun saveConfig(config: Configuration) {
        this.config = config
    }

    override fun getActivityLogs(): List<ActivityLog> = activityLogs.toList()

    override fun getActivityLogsInRange(startMs: Long, endMs: Long): List<ActivityLog> {
        return activityLogs.filter { it.timestamp in startMs..endMs }
    }

    override fun insertActivityLog(log: ActivityLog) {
        activityLogs.add(log.copy(id = activityLogIdCounter++))
    }

    override fun clearActivityLogs() {
        activityLogs.clear()
        activityLogIdCounter = 1L
    }

    override fun getOverrideEvents(): List<OverrideEvent> = overrideEvents.toList()

    override fun getOverrideEventsInRange(startMs: Long, endMs: Long): List<OverrideEvent> {
        return overrideEvents.filter { it.timestamp in startMs..endMs }
    }

    override fun insertOverrideEvent(event: OverrideEvent) {
        overrideEvents.add(event.copy(id = overrideEventIdCounter++))
    }

    override fun clearOverrideEvents() {
        overrideEvents.clear()
        overrideEventIdCounter = 1L
    }

    override fun getWeeklyReports(): List<WeeklyReport> = weeklyReports.values.toList()

    override fun getWeeklyReport(weekIdentifier: String): WeeklyReport? = weeklyReports[weekIdentifier]

    override fun insertWeeklyReport(report: WeeklyReport) {
        weeklyReports[report.weekIdentifier] = report
    }

    override fun clearWeeklyReports() {
        weeklyReports.clear()
    }

    override fun clearAll() {
        config = null
        clearActivityLogs()
        clearOverrideEvents()
        clearWeeklyReports()
    }
}
