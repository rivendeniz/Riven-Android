package com.riven.amethyst.data.converter

import androidx.room.TypeConverter
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class Converters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter fun fromStringList(value: String?): List<String> = value?.let { json.decodeFromString<List<String>>(it) } ?: emptyList()
    @TypeConverter fun toStringList(list: List<String>?): String = json.encodeToString(list ?: emptyList())
    @TypeConverter fun fromStringMap(value: String?): Map<String, String> = value?.let { json.decodeFromString<Map<String, String>>(it) } ?: emptyMap()
    @TypeConverter fun toStringMap(map: Map<String, String>?): String = json.encodeToString(map ?: emptyMap())
    @TypeConverter fun fromLongList(value: String?): List<Long> = value?.let { json.decodeFromString<List<Long>>(it) } ?: emptyList()
    @TypeConverter fun toLongList(list: List<Long>?): String = json.encodeToString(list ?: emptyList())
    @TypeConverter fun fromIntList(value: String?): List<Int> = value?.let { json.decodeFromString<List<Int>>(it) } ?: emptyList()
    @TypeConverter fun toIntList(list: List<Int>?): String = json.encodeToString(list ?: emptyList())
}