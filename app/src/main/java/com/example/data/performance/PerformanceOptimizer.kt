package com.example.data.performance

import android.content.Context
import com.example.domain.model.DeviceHardwareInfo
import com.example.domain.model.HardwareTier
import com.example.domain.model.MinecraftChunkBuilderMode
import com.example.domain.model.MinecraftCloudsMode
import com.example.domain.model.MinecraftGraphicsMode
import com.example.domain.model.MinecraftParticlesMode
import com.example.domain.model.PerformanceProfile
import com.example.domain.model.RecommendedPerformanceSettings
import com.example.domain.repository.AccountRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Akıllı Performans Motoru:
 * - Cihaz donanım katmanına (RAM, CPU çekirdek, GPU, çözünürlük) ve seçilen profile göre
 *   en iyi Minecraft `options.txt` ayarlarını + ideal JVM `-Xmx` bellek tahsisini hesaplar.
 * - Mevcut `options.txt` dosyasını koruyarak atomik şekilde günceller.
 */
@Singleton
class PerformanceOptimizer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val accountRepository: AccountRepository
) {

    /**
     * Cihaz donanımı ve profile göre optimum ayar setini hesaplar.
     */
    fun computeRecommendedSettings(
        hardware: DeviceHardwareInfo,
        profile: PerformanceProfile
    ): RecommendedPerformanceSettings {
        val suggestedXmx = suggestXmxMb(hardware, profile)

        return when (profile) {
            PerformanceProfile.BATTERY_SAVER -> {
                val rd = when (hardware.hardwareTier) {
                    HardwareTier.LOW -> 4
                    HardwareTier.MID -> 5
                    else -> 6
                }
                RecommendedPerformanceSettings(
                    profile = profile,
                    renderDistance = rd,
                    simulationDistance = 4,
                    graphicsMode = MinecraftGraphicsMode.FAST,
                    particles = MinecraftParticlesMode.MINIMAL,
                    mipmapLevels = 0,
                    entityShadows = false,
                    cloudsMode = MinecraftCloudsMode.OFF,
                    fpsCap = 30,
                    chunkBuilder = MinecraftChunkBuilderMode.THREADED,
                    suggestedXmxMb = suggestedXmx,
                    smoothLighting = false,
                    vsync = true
                )
            }

            PerformanceProfile.BALANCED -> {
                val rd = when (hardware.hardwareTier) {
                    HardwareTier.LOW -> 6
                    HardwareTier.MID -> 8
                    HardwareTier.HIGH -> 10
                    HardwareTier.FLAGSHIP -> 12
                }
                val sim = (rd - 2).coerceIn(5, 10)
                RecommendedPerformanceSettings(
                    profile = profile,
                    renderDistance = rd,
                    simulationDistance = sim,
                    graphicsMode = if (hardware.hardwareTier == HardwareTier.LOW) {
                        MinecraftGraphicsMode.FAST
                    } else {
                        MinecraftGraphicsMode.FANCY
                    },
                    particles = MinecraftParticlesMode.DECREASED,
                    mipmapLevels = if (hardware.hardwareTier == HardwareTier.LOW) 1 else 2,
                    entityShadows = hardware.hardwareTier != HardwareTier.LOW,
                    cloudsMode = MinecraftCloudsMode.FAST,
                    fpsCap = hardware.refreshRateHz.coerceIn(60, 90),
                    chunkBuilder = MinecraftChunkBuilderMode.THREADED,
                    suggestedXmxMb = suggestedXmx,
                    smoothLighting = true,
                    vsync = false
                )
            }

            PerformanceProfile.PERFORMANCE -> {
                val rd = when (hardware.hardwareTier) {
                    HardwareTier.LOW -> 6
                    HardwareTier.MID -> 8
                    HardwareTier.HIGH -> 10
                    HardwareTier.FLAGSHIP -> 12
                }
                RecommendedPerformanceSettings(
                    profile = profile,
                    renderDistance = rd,
                    simulationDistance = 6.coerceAtMost(rd),
                    graphicsMode = MinecraftGraphicsMode.FAST,
                    particles = MinecraftParticlesMode.MINIMAL,
                    mipmapLevels = 0,
                    entityShadows = false,
                    cloudsMode = MinecraftCloudsMode.OFF,
                    fpsCap = 260, // Sınırsız FPS
                    chunkBuilder = MinecraftChunkBuilderMode.THREADED,
                    suggestedXmxMb = suggestedXmx,
                    smoothLighting = false,
                    vsync = false
                )
            }

            PerformanceProfile.ULTRA -> {
                val rd = when (hardware.hardwareTier) {
                    HardwareTier.LOW -> 8
                    HardwareTier.MID -> 10
                    HardwareTier.HIGH -> 14
                    HardwareTier.FLAGSHIP -> 16
                }
                val sim = when (hardware.hardwareTier) {
                    HardwareTier.LOW -> 6
                    HardwareTier.MID -> 8
                    HardwareTier.HIGH -> 10
                    HardwareTier.FLAGSHIP -> 12
                }
                val graphics = if (hardware.hardwareTier == HardwareTier.FLAGSHIP && hardware.isArm64) {
                    MinecraftGraphicsMode.FABULOUS
                } else {
                    MinecraftGraphicsMode.FANCY
                }
                RecommendedPerformanceSettings(
                    profile = profile,
                    renderDistance = rd,
                    simulationDistance = sim,
                    graphicsMode = graphics,
                    particles = MinecraftParticlesMode.ALL,
                    mipmapLevels = 4,
                    entityShadows = true,
                    cloudsMode = MinecraftCloudsMode.FANCY,
                    fpsCap = hardware.refreshRateHz.coerceAtLeast(60),
                    chunkBuilder = MinecraftChunkBuilderMode.SEMI_BLOCKING,
                    suggestedXmxMb = suggestedXmx,
                    smoothLighting = true,
                    vsync = false
                )
            }
        }
    }

    /**
     * Cihazın toplam RAM'ine göre Android işletim sistemine pay bırakarak
     * 256 MB adımlı güvenli `-Xmx` değeri önerir.
     */
    fun suggestXmxMb(
        hardware: DeviceHardwareInfo,
        profile: PerformanceProfile
    ): Int {
        val ratio = when (profile) {
            PerformanceProfile.BATTERY_SAVER -> 0.30f
            PerformanceProfile.BALANCED -> 0.40f
            PerformanceProfile.PERFORMANCE -> 0.45f
            PerformanceProfile.ULTRA -> 0.55f
        }
        val maxSafe = if (!hardware.isArm64) {
            1536
        } else {
            (hardware.totalRamMb - 1536).coerceAtLeast(1024).coerceAtMost(8192)
        }
        val raw = (hardware.totalRamMb * ratio).roundToInt().coerceIn(1024, maxSafe)
        return ((raw + 128) / 256 * 256).coerceIn(1024, maxSafe)
    }

    fun recommendDefaultProfile(hardware: DeviceHardwareInfo): PerformanceProfile =
        when (hardware.hardwareTier) {
            HardwareTier.LOW -> PerformanceProfile.PERFORMANCE
            HardwareTier.MID -> PerformanceProfile.BALANCED
            HardwareTier.HIGH -> PerformanceProfile.BALANCED
            HardwareTier.FLAGSHIP -> PerformanceProfile.ULTRA
        }

    /**
     * Aktif oyun/instance dizini altındaki `options.txt` dosyasını çözer.
     */
    suspend fun resolveActiveOptionsFile(): File {
        val prefs = accountRepository.observePreferences().first()
        val gameDir = if (!prefs.activeInstanceDir.isNullOrBlank()) {
            File(prefs.activeInstanceDir)
        } else {
            File(context.filesDir, "minecraft")
        }
        return File(gameDir, "options.txt")
    }

    /**
     * Mevcut `options.txt` ayarlarını koruyarak hesaplanan performans değerlerini
     * atomik olarak yazar ve DataStore'da profil + `-Xmx` değerini günceller.
     */
    suspend fun applyPerformanceSettings(
        settings: RecommendedPerformanceSettings,
        applySuggestedXmx: Boolean = true,
        targetOptionsFile: File? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val optionsFile = targetOptionsFile ?: resolveActiveOptionsFile()
            writeOptionsTxt(optionsFile, settings)

            accountRepository.updatePerformanceProfile(settings.profile.id)
            if (applySuggestedXmx) {
                accountRepository.updateAllocatedRam(settings.suggestedXmxMb)
            }
            optionsFile
        }
    }

    /**
     * Minecraft `options.txt` (`anahtar:değer`) dosyasını diğer tuş/dil/ses ayarlarını
     * bozmadan günceller veya sıfırdan oluşturur.
     */
    fun writeOptionsTxt(
        optionsFile: File,
        settings: RecommendedPerformanceSettings
    ) {
        optionsFile.parentFile?.mkdirs()

        val existingMap = linkedMapOf<String, String>()
        if (optionsFile.exists()) {
            optionsFile.readLines().forEach { line ->
                val idx = line.indexOf(':')
                if (idx > 0) {
                    val key = line.substring(0, idx).trim()
                    val value = line.substring(idx + 1)
                    if (key.isNotEmpty()) {
                        existingMap[key] = value
                    }
                }
            }
        }

        existingMap["renderDistance"] = settings.renderDistance.toString()
        existingMap["simulationDistance"] = settings.simulationDistance.toString()
        existingMap["graphicsMode"] = settings.graphicsMode.optionsValue.toString()
        existingMap["fancyGraphics"] = (settings.graphicsMode != MinecraftGraphicsMode.FAST).toString()
        existingMap["particles"] = settings.particles.optionsValue.toString()
        existingMap["mipmapLevels"] = settings.mipmapLevels.toString()
        existingMap["entityShadows"] = settings.entityShadows.toString()
        existingMap["renderClouds"] = "\"${settings.cloudsMode.optionsValue}\""
        existingMap["maxFps"] = settings.fpsCap.toString()
        existingMap["prioritizeChunkUpdates"] = settings.chunkBuilder.optionsValue.toString()
        existingMap["enableVsync"] = settings.vsync.toString()
        existingMap["ao"] = settings.smoothLighting.toString()

        val content = existingMap.entries.joinToString(separator = "\n", postfix = "\n") { (k, v) ->
            "$k:$v"
        }

        val tempFile = File(optionsFile.parentFile, "${optionsFile.name}.tmp")
        tempFile.writeText(content)
        if (optionsFile.exists()) optionsFile.delete()
        if (!tempFile.renameTo(optionsFile)) {
            tempFile.copyTo(optionsFile, overwrite = true)
            tempFile.delete()
        }
    }
}
