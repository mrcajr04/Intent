package com.intent.app.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ConfigurationDao {

    @Query("SELECT * FROM configuration WHERE id = :id LIMIT 1")
    fun getById(id: String): ConfigurationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(entity: ConfigurationEntity)

    @Query("DELETE FROM configuration")
    fun deleteAll()
}
