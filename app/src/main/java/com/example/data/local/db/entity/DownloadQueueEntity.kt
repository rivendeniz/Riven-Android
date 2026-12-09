package com.example.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.DownloadTaskItem
import com.example.domain.model.DownloadTaskStatus

@Entity(tableName = "download_queue")
data class DownloadQueueEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val url: String,
    val targetPath: String,
    val expectedSha1: String,
    val status: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val retryCount: Int,
    val errorMessage: String?,
    val createdAt: Long
) {
    fun toDomain(speedBytesPerSec: Long = 0L, etaSeconds: Long? = null): DownloadTaskItem {
        val parsedStatus = runCatching { DownloadTaskStatus.valueOf(status) }
            .getOrDefault(DownloadTaskStatus.QUEUED)
        return DownloadTaskItem(
            id = id,
            title = title,
            category = category,
            url = url,
            targetPath = targetPath,
            expectedSha1 = expectedSha1,
            status = parsedStatus,
            downloadedBytes = downloadedBytes,
            totalBytes = totalBytes,
            speedBytesPerSec = speedBytesPerSec,
            etaSeconds = etaSeconds,
            retryCount = retryCount,
            errorMessage = errorMessage,
            createdAt = createdAt
        )
    }

    companion object {
        fun fromDomain(item: DownloadTaskItem): DownloadQueueEntity = DownloadQueueEntity(
            id = item.id,
            title = item.title,
            category = item.category,
            url = item.url,
            targetPath = item.targetPath,
            expectedSha1 = item.expectedSha1,
            status = item.status.name,
            downloadedBytes = item.downloadedBytes,
            totalBytes = item.totalBytes,
            retryCount = item.retryCount,
            errorMessage = item.errorMessage,
            createdAt = item.createdAt
        )
    }
}
