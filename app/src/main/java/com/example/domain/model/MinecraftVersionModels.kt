package com.example.domain.model

/**
 * Mojang sürüm kategorileri.
 */
enum class VersionReleaseType(val apiKey: String, val label: String) {
    RELEASE("release", "Release"),
    SNAPSHOT("snapshot", "Snapshot"),
    OLD_BETA("old_beta", "Eski Beta"),
    OLD_ALPHA("old_alpha", "Eski Alpha");

    companion object {
        fun fromApi(raw: String): VersionReleaseType =
            entries.firstOrNull { it.apiKey.equals(raw, ignoreCase = true) } ?: RELEASE
    }
}

/**
 * Mojang version_manifest_v2.json'dan gelen sürüm özeti.
 */
data class MinecraftVersionSummary(
    val id: String,
    val type: VersionReleaseType,
    val url: String,
    val sha1: String,
    val releaseTime: String,
    val isInstalled: Boolean = false,
    val requiredJava: JavaMajorVersion = MinecraftJavaSelector.selectJavaForMinecraftVersion(id)
)

/**
 * Sürüm manifesti sonucu (en son kararlı ve snapshot bilgisi dahil).
 */
data class VersionManifestResult(
    val latestRelease: String,
    val latestSnapshot: String,
    val versions: List<MinecraftVersionSummary>
)

/**
 * Sürüm ve varlık indirme ilerleme durumu.
 */
sealed interface VersionDownloadProgress {
    data object Idle : VersionDownloadProgress

    data class FetchingManifest(val versionId: String) : VersionDownloadProgress

    data class Downloading(
        val versionId: String,
        val stage: String,
        val completedFiles: Int,
        val totalFiles: Int,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : VersionDownloadProgress {
        val progress: Float
            get() = if (totalFiles > 0) {
                (completedFiles.toFloat() / totalFiles.toFloat()).coerceIn(0f, 1f)
            } else 0f
    }

    data class Completed(val versionId: String) : VersionDownloadProgress

    data class Error(val versionId: String, val message: String) : VersionDownloadProgress
}
