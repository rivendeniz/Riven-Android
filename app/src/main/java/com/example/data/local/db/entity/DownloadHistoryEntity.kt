package com.example.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.DownloadHistoryItem

/**
 * Sürüm, mod ve modpack indirme geçmişini saklayan Room varlığı.
 */
@Entity(tableName = "download_history")
data class DownloadHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val version: String,
    val status: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toDomain(): DownloadHistoryItem = DownloadHistoryItem(
        id = id,
        title = title,
        category = category,
        version = version,
        status = status,
        timestamp = timestamp
    )
}
