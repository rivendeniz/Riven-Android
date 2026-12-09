package com.example.domain.model

/**
 * DataStore üzerinden saklanan başlatıcı tercihleri.
 */
data class LauncherPreferences(
    val dynamicColorEnabled: Boolean = false,
    val allocatedRamMb: Int = 2048,
    val lastPlayedVersion: String = "1.21.4",
    val selectedLoader: String = "Fabric 0.16.10",
    val customMicrosoftClientId: String = "",
    val activeAccountId: String? = null,
    val autoGcOptimization: Boolean = true,
    val customJvmArgs: String = "",
    val selectedJavaOverride: Int? = null,
    val pojavRenderer: String = "GL4ES",
    val virtualControlsJson: String = "",
    val activeInstanceId: String = "default",
    val activeInstanceDir: String? = null,
    val performanceProfile: String = "BALANCED",
    val fpsOverlayEnabled: Boolean = true,
    val appLanguage: String = "system",
    val wifiOnlyDownloads: Boolean = false
)

/**
 * Room veritabanında tutulan indirme geçmişi kaydı.
 */
data class DownloadHistoryItem(
    val id: Long = 0,
    val title: String,
    val category: String,
    val version: String,
    val status: String,
    val timestamp: Long
)
