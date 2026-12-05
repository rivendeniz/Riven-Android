package com.riven.amethyst.data.converter

import androidx.room.TypeConverter
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class Converters {

    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromStringList(value: String?): List<String> {
        return value?.let { json.decodeFromString<List<String>>(it) } ?: emptyList()
    }

    @TypeConverter
    fun toStringList(list: List<String>?): String {
        return json.encodeToString(list ?: emptyList())
    }

    @TypeConverter
    fun fromStringMap(value: String?): Map<String, String> {
        return value?.let { json.decodeFromString<Map<String, String>>(it) } ?: emptyMap()
    }

    @TypeConverter
    fun toStringMap(map: Map<String, String>?): String {
        return json.encodeToString(map ?: emptyMap())
    }

    @TypeConverter
    fun fromLongList(value: String?): List<Long> {
        return value?.let { json.decodeFromString<List<Long>>(it) } ?: emptyList()
    }

    @TypeConverter
    fun toLongList(list: List<Long>?): String {
        return json.encodeToString(list ?: emptyList())
    }

    @TypeConverter
    fun fromIntList(value: String?): List<Int> {
        return value?.let { json.decodeFromString<List<Int>>(it) } ?: emptyList()
    }

    @TypeConverter
    fun toIntList(list: List<Int>?): String {
        return json.encodeToString(list ?: emptyList())
    }
}