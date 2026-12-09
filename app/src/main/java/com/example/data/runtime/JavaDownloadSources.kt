package com.example.data.runtime

import com.example.domain.model.JavaMajorVersion
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Android ARM64 (aarch64) uyumlu PojavLauncher / OpenJDK JRE indirme kaynaklarını çözümler.
 * Önce bilinen kararlı PojavLauncher build adreslerini, erişilemezse GitHub Releases API
 * üzerinden en güncel ARM64 JRE tar.gz varlığını dinamik olarak bulur.
 */
@Singleton
class JavaDownloadSources @Inject constructor(
    private val okHttpClient: OkHttpClient
) {
    /**
     * Belirtilen Java sürümü için denenebilecek sıralı ARM64 tar.gz indirme URL'lerini döndürür.
     */
    fun resolveCandidateUrls(version: JavaMajorVersion): List<String> {
        val staticCandidates = when (version) {
            JavaMajorVersion.JAVA_8 -> listOf(
                "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre8-pojav-20240415/jre8-arm64-20240415-release.tar.gz",
                "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/latest/download/jre8-arm64.tar.gz"
            )
            JavaMajorVersion.JAVA_17 -> listOf(
                "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre17-pojav-20240415/jre17-arm64-20240415-release.tar.gz",
                "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/latest/download/jre17-arm64.tar.gz"
            )
            JavaMajorVersion.JAVA_21 -> listOf(
                "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre21-pojav-20240415/jre21-arm64-20240415-release.tar.gz",
                "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/latest/download/jre21-arm64.tar.gz"
            )
            JavaMajorVersion.JAVA_25 -> listOf(
                "https://api.adoptium.net/v3/binary/latest/25/ga/linux/aarch64/jre/hotspot/normal/eclipse",
                "https://api.adoptium.net/v3/binary/latest/25/ea/linux/aarch64/jre/hotspot/normal/eclipse"
            )
        }

        val dynamicUrl = discoverPojavReleaseUrl(version)
        return buildList {
            if (dynamicUrl != null) add(dynamicUrl)
            addAll(staticCandidates)
        }.distinct()
    }

    /**
     * GitHub API üzerinden PojavLauncherTeam/android-openjdk-build-multiarch
     * sürümlerindeki en güncel arm64 tar.gz bağlantısını tarar.
     */
    private fun discoverPojavReleaseUrl(version: JavaMajorVersion): String? {
        return runCatching {
            val request = Request.Builder()
                .url("https://api.github.com/repos/PojavLauncherTeam/android-openjdk-build-multiarch/releases?per_page=20")
                .header("Accept", "application/vnd.github+json")
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val releases = JSONArray(body)
                val targetPrefix = "jre${version.major}"

                for (i in 0 until releases.length()) {
                    val release = releases.getJSONObject(i)
                    val tagName = release.optString("tag_name", "").lowercase()
                    if (!tagName.contains(targetPrefix)) continue

                    val assets = release.optJSONArray("assets") ?: continue
                    for (j in 0 until assets.length()) {
                        val asset = assets.getJSONObject(j)
                        val name = asset.optString("name", "").lowercase()
                        if (name.endsWith(".tar.gz") &&
                            (name.contains("arm64") || name.contains("aarch64"))
                        ) {
                            return asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                        }
                    }
                }
                null
            }
        }.getOrNull()
    }
}
