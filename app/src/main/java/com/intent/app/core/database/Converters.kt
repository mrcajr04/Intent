package com.intent.app.core.database

import androidx.room.TypeConverter
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class Converters {

    @TypeConverter
    fun fromStringList(value: List<String>): String = Json.encodeToString(value)

    @TypeConverter
    fun toStringList(value: String): List<String> = Json.decodeFromString(value)

    @TypeConverter
    fun fromStringIntMap(value: Map<String, Int>): String = Json.encodeToString(value)

    @TypeConverter
    fun toStringIntMap(value: String): Map<String, Int> = Json.decodeFromString(value)
}
