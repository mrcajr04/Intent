package com.intent.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ActivityLogDao {

    @Query("SELECT * FROM activity_log ORDER BY timestamp ASC")
    fun getAll(): List<ActivityLogEntity>

    @Query("SELECT * FROM activity_log WHERE timestamp BETWEEN :startMs AND :endMs ORDER BY timestamp ASC")
    fun getInRange(startMs: Long, endMs: Long): List<ActivityLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(entity: ActivityLogEntity)

    @Query("DELETE FROM activity_log")
    fun deleteAll()
}
