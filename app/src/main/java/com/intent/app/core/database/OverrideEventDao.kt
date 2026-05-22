package com.intent.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface OverrideEventDao {

    @Query("SELECT * FROM override_event ORDER BY timestamp ASC")
    fun getAll(): List<OverrideEventEntity>

    @Query("SELECT * FROM override_event WHERE timestamp BETWEEN :startMs AND :endMs ORDER BY timestamp ASC")
    fun getInRange(startMs: Long, endMs: Long): List<OverrideEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(entity: OverrideEventEntity)

    @Query("DELETE FROM override_event")
    fun deleteAll()
}
