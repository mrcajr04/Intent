package com.intent.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface WeeklyReportDao {

    @Query("SELECT * FROM weekly_report ORDER BY weekIdentifier ASC")
    fun getAll(): List<WeeklyReportEntity>

    @Query("SELECT * FROM weekly_report WHERE weekIdentifier = :weekIdentifier LIMIT 1")
    fun getById(weekIdentifier: String): WeeklyReportEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(entity: WeeklyReportEntity)

    @Query("DELETE FROM weekly_report")
    fun deleteAll()
}
