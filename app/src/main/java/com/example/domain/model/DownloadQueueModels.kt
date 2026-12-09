package com.example.domain.model

import java.util.Locale

enum class DownloadTaskStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELED
}

data class DownloadTaskItem(
    val id: String,
    val title: String,
    val category: String,
    val url: String,
    val targetPath: String,
    val expectedSha1: String,
    val status: DownloadTaskStatus,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long? = null,
    val retryCount: Int = 0,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val progress: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val progressPercent: Int
        get() = (progress * 100f).toInt().coerceIn(0, 100)

    val formattedSpeed: String
        get() = DownloadFormatters.formatSpeed(speedBytesPerSec)

    val formattedEta: String
        get() = DownloadFormatters.formatEta(etaSeconds)
}

data class NetworkStatusSummary(
    val isConnected: Boolean = true,
    val isWifi: Boolean = true,
    val isMetered: Boolean = false
)

object DownloadFormatters {
    fun computeEtaSeconds(downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long): Long? {
        if (totalBytes <= 0L || speedBytesPerSec <= 0L) return null
        val remaining = (totalBytes - downloadedBytes).coerceAtLeast(0L)
        return (remaining / speedBytesPerSec).coerceAtLeast(0L)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 KB/s"
        return "${formatBytes(bytesPerSec)}/s"
    }

    fun formatEta(seconds: Long?): String {
        if (seconds == null || seconds < 0L) return "--"
        if (seconds < 60L) return "${seconds}sn"
        val mins = seconds / 60L
        val secs = seconds % 60L
        if (mins < 60L) return "${mins}dk ${secs}sn"
        val hrs = mins / 60L
        val remMins = mins % 60L
        return "${hrs}sa ${remMins}dk"
    }
}
