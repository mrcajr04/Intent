package com.intent.app.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        ConfigurationEntity::class,
        ActivityLogEntity::class,
        OverrideEventEntity::class,
        WeeklyReportEntity::class,
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun configurationDao(): ConfigurationDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun overrideEventDao(): OverrideEventDao
    abstract fun weeklyReportDao(): WeeklyReportDao
}
