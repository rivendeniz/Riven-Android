package com.example.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Yapısal uygulama veya profil ayarlarını saklayan Room varlığı.
 */
@Entity(tableName = "app_settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAt: Long = System.currentTimeMillis()
)
