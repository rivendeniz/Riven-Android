package com.example.data.tools

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("published_at") val publishedAt: String = ""
)

sealed interface AppUpdateStatus {
    data object Idle : AppUpdateStatus
    data object Checking : AppUpdateStatus
    data class UpToDate(val currentVersion: String) : AppUpdateStatus
    data class UpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val changelog: String,
        val releaseUrl: String
    ) : AppUpdateStatus
    data class Error(val message: String) : AppUpdateStatus
}

/**
 * Uygulama içi sürüm güncelleme denetleyicisi.
 * Play Politikası ile uyumluluk için yalnızca uzaktaki sürüm meta bilgisini denetler
 * ve güncelleme mevcutsa güvenli tarayıcı/mağaza bağlantısı sunar (dinamik kod yüklemesi yapmaz).
 */
@Singleton
class AppUpdateChecker @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {

    suspend fun checkForUpdate(
        manifestUrl: String = DEFAULT_RELEASE_API_URL
    ): AppUpdateStatus = withContext(Dispatchers.IO) {
        val current = BuildConfig.VERSION_NAME
        runCatching {
            val request = Request.Builder()
                .url(manifestUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "RivenLauncher/$current")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    // Yayın henüz oluşturulmamışsa mevcut yerel sürüm güncel kabul edilir
                    return@runCatching AppUpdateStatus.UpToDate(current)
                }
                if (!response.isSuccessful) {
                    throw IllegalStateException("Güncelleme sunucusu HTTP ${response.code} döndürdü.")
                }
                val raw = response.body?.string().orEmpty()
                val dto = json.decodeFromString(GitHubReleaseDto.serializer(), raw)
                val remoteClean = dto.tagName.trim().removePrefix("v").removePrefix("V")
                if (remoteClean.isBlank()) {
                    AppUpdateStatus.UpToDate(current)
                } else if (isNewerVersion(remoteClean, current)) {
                    AppUpdateStatus.UpdateAvailable(
                        currentVersion = current,
                        latestVersion = remoteClean,
                        changelog = dto.body.ifBlank { dto.name },
                        releaseUrl = dto.htmlUrl.ifBlank { "https://github.com/RivenLauncher/RivenLauncher/releases" }
                    )
                } else {
                    AppUpdateStatus.UpToDate(current)
                }
            }
        }.getOrElse { err ->
            AppUpdateStatus.Error(err.localizedMessage ?: "Güncelleme denetimi başarısız.")
        }
    }

    fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = remote.split(".").mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        val cParts = current.split(".").mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
        val len = maxOf(rParts.size, cParts.size)
        for (i in 0 until len) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    companion object {
        const val DEFAULT_RELEASE_API_URL =
            "https://api.github.com/repos/RivenLauncher/RivenLauncher/releases/latest"
    }
}
