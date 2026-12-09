package com.example.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_servers")
data class SavedServerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val address: String,
    val port: Int = 25565,
    val preferredVersion: String = "",
    val lastPingMs: Long? = null,
    val lastCheckedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
