package com.example.domain.model

/**
 * Riven Launcher tarafından desteklenen Java ana sürümleri.
 */
enum class JavaMajorVersion(
    val major: Int,
    val displayName: String,
    val folderName: String,
    val mcRangeLabel: String
) {
    JAVA_8(
        major = 8,
        displayName = "Java 8 (LTS)",
        folderName = "jre-8",
        mcRangeLabel = "MC ≤ 1.16.5"
    ),
    JAVA_17(
        major = 17,
        displayName = "Java 17 (LTS)",
        folderName = "jre-17",
        mcRangeLabel = "MC 1.17 – 1.20.4"
    ),
    JAVA_21(
        major = 21,
        displayName = "Java 21 (LTS)",
        folderName = "jre-21",
        mcRangeLabel = "MC 1.20.5 – 1.21.11"
    ),
    JAVA_25(
        major = 25,
        displayName = "Java 25 (LTS)",
        folderName = "jre-25",
        mcRangeLabel = "MC 1.22+ & Yeni Snapshot'lar"
    );

    companion object {
        fun fromMajor(major: Int): JavaMajorVersion {
            return entries.firstOrNull { it.major == major } ?: JAVA_21
        }
    }
}

/**
 * Minecraft sürüm dizgesine göre otomatik olarak uyumlu Java sürümünü seçer.
 * - MC ≤ 1.16.x → Java 8
 * - MC 1.17 – 1.20.4 → Java 17
 * - MC 1.20.5 – 1.21.11 → Java 21
 * - MC 1.22+ / 26w+ snapshotlar → Java 25
 */
object MinecraftJavaSelector {

    private val SEMVER_REGEX = Regex("""(\d+)\.(\d+)(?:\.(\d+))?""")
    private val SNAPSHOT_REGEX = Regex("""^(\d{2})w(\d{2})[a-z]?$""", RegexOption.IGNORE_CASE)

    fun selectJavaForMinecraftVersion(mcVersion: String): JavaMajorVersion {
        val clean = mcVersion.trim()
        if (clean.isEmpty()) return JavaMajorVersion.JAVA_21

        // Snapshot biçimi kontrolü (ör. 24w14a, 25w10a, 26w02a)
        SNAPSHOT_REGEX.matchEntire(clean)?.let { match ->
            val year = match.groupValues[1].toIntOrNull() ?: 24
            val week = match.groupValues[2].toIntOrNull() ?: 1
            return when {
                year >= 26 || (year == 25 && week >= 40) -> JavaMajorVersion.JAVA_25
                year > 24 || (year == 24 && week >= 14) -> JavaMajorVersion.JAVA_21
                year >= 21 -> JavaMajorVersion.JAVA_17
                else -> JavaMajorVersion.JAVA_8
            }
        }

        // Standart sürüm biçimi kontrolü (1.x.y veya 26.x)
        val semverMatch = SEMVER_REGEX.find(clean) ?: return JavaMajorVersion.JAVA_21
        val major = semverMatch.groupValues[1].toIntOrNull() ?: 1
        val minor = semverMatch.groupValues[2].toIntOrNull() ?: 21
        val patch = semverMatch.groupValues[3].toIntOrNull() ?: 0

        return when {
            major >= 2 -> JavaMajorVersion.JAVA_25
            minor <= 16 -> JavaMajorVersion.JAVA_8
            minor in 17..19 -> JavaMajorVersion.JAVA_17
            minor == 20 && patch <= 4 -> JavaMajorVersion.JAVA_17
            minor == 20 && patch >= 5 -> JavaMajorVersion.JAVA_21
            minor == 21 -> JavaMajorVersion.JAVA_21 // 1.21.11 dahil
            else -> JavaMajorVersion.JAVA_25 // 1.22+ ve sonrası
        }
    }
}

/**
 * Kurulmuş veya indirilebilir JRE çalışma zamanı bilgisi.
 */
data class JavaRuntimeInfo(
    val version: JavaMajorVersion,
    val isInstalled: Boolean,
    val installPath: String,
    val detectedFullVersion: String? = null,
    val sizeBytes: Long = 0L,
    val architecture: String = "arm64 (aarch64)"
)

/**
 * JRE indirme ve çıkarma durum makinesi.
 */
sealed interface JavaDownloadState {
    data object Idle : JavaDownloadState

    data class Downloading(
        val version: JavaMajorVersion,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long
    ) : JavaDownloadState {
        val progress: Float
            get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    }

    data class Paused(
        val version: JavaMajorVersion,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : JavaDownloadState {
        val progress: Float
            get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    }

    data class Extracting(
        val version: JavaMajorVersion,
        val entriesExtracted: Int
    ) : JavaDownloadState

    data class Completed(
        val version: JavaMajorVersion
    ) : JavaDownloadState

    data class Error(
        val version: JavaMajorVersion,
        val message: String
    ) : JavaDownloadState
}

/**
 * JVM başlatma ortamı, bellek ve GC bayrakları yapılandırması.
 */
data class JvmLaunchConfig(
    val javaVersion: JavaMajorVersion,
    val javaHome: String,
    val javaBinaryPath: String,
    val ldLibraryPath: String,
    val classpath: String,
    val xmsMb: Int,
    val xmxMb: Int,
    val gcFlags: List<String>,
    val customArgs: List<String>,
    val fullCommandArgs: List<String>
)
