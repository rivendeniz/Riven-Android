package com.example.data.runtime

import android.app.ActivityManager
import android.content.Context
import com.example.domain.model.JavaMajorVersion
import com.example.domain.model.JavaRuntimeInfo
import com.example.domain.model.JvmLaunchConfig
import com.example.domain.model.MinecraftJavaSelector
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Riven Launcher JVM Çalışma Zamanı Yöneticisi (`JavaRuntimeManager`).
 * - `data/runtime/jre-{versiyon}/` altındaki kurulu JVM'leri listeler ve sürüm tespiti yapar
 * - Minecraft sürümüne göre (Java 8 / 17 / 21 / 25) doğru runtime'ı otomatik seçer
 * - Runtime silme ve indirme dizini yönetimini yürütür
 * - JAVA_HOME, LD_LIBRARY_PATH, classpath, -Xmx/-Xms ve cihaz RAM'ine göre
 *   otomatik G1GC bayrak optimizasyonunu üretir
 */
@Singleton
class JavaRuntimeManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val runtimeRootDir: File
        get() = File(context.filesDir, "data/runtime")

    val downloadCacheDir: File
        get() = File(runtimeRootDir, ".downloads")

    private val _runtimes = MutableStateFlow<List<JavaRuntimeInfo>>(emptyList())
    val runtimes: StateFlow<List<JavaRuntimeInfo>> = _runtimes.asStateFlow()

    fun getRuntimeDir(version: JavaMajorVersion): File =
        File(runtimeRootDir, version.folderName)

    fun getPartialArchiveFile(version: JavaMajorVersion): File =
        File(downloadCacheDir, "${version.folderName}-arm64.tar.gz.part")

    /**
     * Kurulu tüm JRE dizinlerini tarar ve durumu reaktif olarak günceller.
     */
    suspend fun refreshRuntimes(): List<JavaRuntimeInfo> = withContext(Dispatchers.IO) {
        runtimeRootDir.mkdirs()
        val list = JavaMajorVersion.entries.map { version ->
            val dir = getRuntimeDir(version)
            val installed = isRuntimeValid(dir)
            val fullVersion = if (installed) parseReleaseFileVersion(dir) else null
            val sizeBytes = if (installed) calculateDirectorySize(dir) else 0L

            JavaRuntimeInfo(
                version = version,
                isInstalled = installed,
                installPath = dir.absolutePath,
                detectedFullVersion = fullVersion,
                sizeBytes = sizeBytes
            )
        }
        _runtimes.value = list
        list
    }

    /**
     * Belirtilen Minecraft sürümü için en uygun Java sürümünü tespit eder.
     */
    fun detectRequiredJava(mcVersion: String): JavaMajorVersion {
        return MinecraftJavaSelector.selectJavaForMinecraftVersion(mcVersion)
    }

    /**
     * Belirtilen Java sürümünün cihazda geçerli bir kuruluma sahip olup olmadığını doğrular.
     */
    fun isRuntimeInstalled(version: JavaMajorVersion): Boolean {
        return isRuntimeValid(getRuntimeDir(version))
    }

    /**
     * İndirilmesi gereken eksik Java sürümünü belirler; kuruluysa null döner.
     */
    fun findMissingJavaForMinecraft(
        mcVersion: String,
        overrideMajorVersion: Int? = null
    ): JavaMajorVersion? {
        val target = if (overrideMajorVersion != null && overrideMajorVersion > 0) {
            JavaMajorVersion.fromMajor(overrideMajorVersion)
        } else {
            detectRequiredJava(mcVersion)
        }
        return if (isRuntimeInstalled(target)) null else target
    }

    /**
     * Kurulu JRE dizinini ve varsa yarım kalmış indirme önbelleğini siler.
     */
    suspend fun deleteRuntime(version: JavaMajorVersion): Boolean = withContext(Dispatchers.IO) {
        val deletedDir = getRuntimeDir(version).deleteRecursively()
        val partial = getPartialArchiveFile(version)
        if (partial.exists()) partial.delete()
        refreshRuntimes()
        deletedDir
    }

    /**
     * Cihazın toplam fiziksel belleğini MB cinsinden okur.
     */
    fun getDeviceTotalRamMb(): Int {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return 4096
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        return (memInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(1024)
    }

    /**
     * Seçilen Java sürümü, bellek tahsisi ve cihaz RAM kapasitesine göre
     * eksiksiz JVM başlatma yapılandırması ve G1GC bayraklarını oluşturur.
     */
    fun buildJvmLaunchConfig(
        mcVersion: String,
        allocatedRamMb: Int,
        autoGcOptimization: Boolean,
        customJvmArgs: String,
        classpathEntries: List<String> = emptyList(),
        mainClass: String = "net.minecraft.client.main.Main",
        overrideMajorVersion: Int? = null
    ): JvmLaunchConfig {
        val selectedJava = if (overrideMajorVersion != null && overrideMajorVersion > 0) {
            JavaMajorVersion.fromMajor(overrideMajorVersion)
        } else {
            detectRequiredJava(mcVersion)
        }

        val javaHomeDir = getRuntimeDir(selectedJava)
        val javaHome = javaHomeDir.absolutePath
        val javaBin = File(javaHomeDir, "bin/java").absolutePath
        val ldLibraryPath = listOf(
            "$javaHome/lib",
            "$javaHome/lib/jli",
            "$javaHome/lib/server",
            "$javaHome/lib/aarch64",
            "$javaHome/lib/aarch64/jli"
        ).joinToString(File.pathSeparator)

        val safeXmx = allocatedRamMb.coerceIn(512, 16384)
        val safeXms = (safeXmx / 4).coerceIn(256, minOf(1024, safeXmx))

        val gcFlags = if (autoGcOptimization) {
            buildOptimalG1GcFlags(
                deviceTotalRamMb = getDeviceTotalRamMb(),
                javaVersion = selectedJava
            )
        } else {
            emptyList()
        }

        val parsedCustomArgs = customJvmArgs
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        val classpath = classpathEntries
            .filter { it.isNotBlank() }
            .joinToString(File.pathSeparator)

        val commandArgs = buildList {
            add("-Xms${safeXms}M")
            add("-Xmx${safeXmx}M")
            addAll(gcFlags)
            addAll(parsedCustomArgs)
            if (classpath.isNotEmpty()) {
                add("-cp")
                add(classpath)
            }
            add(mainClass)
        }

        return JvmLaunchConfig(
            javaVersion = selectedJava,
            javaHome = javaHome,
            javaBinaryPath = javaBin,
            ldLibraryPath = ldLibraryPath,
            classpath = classpath,
            xmsMb = safeXms,
            xmxMb = safeXmx,
            gcFlags = gcFlags,
            customArgs = parsedCustomArgs,
            fullCommandArgs = commandArgs
        )
    }

    /**
     * Cihazın toplam RAM miktarına göre otomatik G1GC çöp toplayıcı bayrakları üretir.
     */
    fun buildOptimalG1GcFlags(
        deviceTotalRamMb: Int,
        javaVersion: JavaMajorVersion
    ): List<String> {
        val base = mutableListOf(
            "-XX:+UseG1GC",
            "-XX:+ParallelRefProcEnabled"
        )

        when {
            deviceTotalRamMb < 4096 -> {
                // Düşük bellekli cihazlar (< 4 GB): Düşük bellek ayak izi odaklı G1GC
                base.addAll(
                    listOf(
                        "-XX:MaxGCPauseMillis=80",
                        "-XX:G1NewSizePercent=20",
                        "-XX:G1MaxNewSizePercent=35",
                        "-XX:G1HeapRegionSize=8M",
                        "-XX:G1ReservePercent=15",
                        "-XX:InitiatingHeapOccupancyPercent=20"
                    )
                )
            }
            deviceTotalRamMb < 8192 -> {
                // Orta segment cihazlar (4 - 7.9 GB): Dengeli Aikar G1GC profili
                base.addAll(
                    listOf(
                        "-XX:MaxGCPauseMillis=60",
                        "-XX:+UnlockExperimentalVMOptions",
                        "-XX:G1NewSizePercent=30",
                        "-XX:G1MaxNewSizePercent=40",
                        "-XX:G1HeapRegionSize=16M",
                        "-XX:G1ReservePercent=20",
                        "-XX:InitiatingHeapOccupancyPercent=15"
                    )
                )
            }
            else -> {
                // Yüksek bellekli cihazlar (8 GB+): Yüksek verim & düşük takılma G1GC
                base.addAll(
                    listOf(
                        "-XX:MaxGCPauseMillis=50",
                        "-XX:+UnlockExperimentalVMOptions",
                        "-XX:G1NewSizePercent=30",
                        "-XX:G1MaxNewSizePercent=50",
                        "-XX:G1HeapRegionSize=32M",
                        "-XX:G1ReservePercent=20",
                        "-XX:InitiatingHeapOccupancyPercent=15",
                        "-XX:+AlwaysPreTouch"
                    )
                )
            }
        }

        if (javaVersion.major >= 17) {
            base.add("-XX:+DisableExplicitGC")
        }

        return base
    }

    private fun isRuntimeValid(dir: File): Boolean {
        if (!dir.exists() || !dir.isDirectory) return false
        val javaBin = File(dir, "bin/java")
        val releaseFile = File(dir, "release")
        val libDir = File(dir, "lib")
        return javaBin.exists() || (releaseFile.exists() && libDir.exists())
    }

    private fun parseReleaseFileVersion(dir: File): String? {
        val releaseFile = File(dir, "release")
        if (!releaseFile.exists()) return null
        return runCatching {
            releaseFile.useLines { lines ->
                lines.firstOrNull { it.startsWith("JAVA_VERSION=") }
                    ?.substringAfter("=")
                    ?.trim()
                    ?.removeSurrounding("\"")
            }
        }.getOrNull()
    }

    private fun calculateDirectorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { file ->
            if (file.isFile) total += file.length()
        }
        return total
    }
}
