package com.example.domain.model

/**
 * Cihaz donanım analiz sonucu: CPU, RAM, GPU (GLES/EGL), Android ve ekran çözünürlüğü bilgileri.
 */
data class DeviceHardwareInfo(
    val cpuCores: Int,
    val primaryAbi: String,
    val supportedAbis: List<String>,
    val isArm64: Boolean,
    val socOrHardware: String,
    val deviceModel: String,
    val totalRamMb: Int,
    val availableRamMb: Int,
    val glesVersion: String,
    val gpuRenderer: String,
    val gpuVendor: String,
    val androidVersion: String,
    val sdkInt: Int,
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val refreshRateHz: Int,
    val hardwareTier: HardwareTier
)

enum class HardwareTier(val label: String) {
    LOW("Giriş Seviyesi"),
    MID("Orta Seviye"),
    HIGH("Üst Seviye"),
    FLAGSHIP("Amiral Gemisi")
}

/**
 * Akıllı Performans Motoru profilleri.
 */
enum class PerformanceProfile(
    val id: String,
    val displayName: String,
    val description: String
) {
    BATTERY_SAVER(
        id = "BATTERY_SAVER",
        displayName = "Pil Tasarrufu",
        description = "Isınmayı ve pil tüketimini en aza indirir (30 FPS sınırı)"
    ),
    BALANCED(
        id = "BALANCED",
        displayName = "Dengeli",
        description = "Akıcı oynanış ile görsel kalite arasında ideal denge"
    ),
    PERFORMANCE(
        id = "PERFORMANCE",
        displayName = "Performans",
        description = "Yüksek FPS ve akıcı chunk yükleme odaklı"
    ),
    ULTRA(
        id = "ULTRA",
        displayName = "Ultra",
        description = "Maksimum görüş mesafesi ve en yüksek grafik kalitesi"
    );

    companion object {
        fun fromId(id: String): PerformanceProfile =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: BALANCED
    }
}

enum class MinecraftGraphicsMode(val label: String, val optionsValue: Int) {
    FAST("Hızlı (Fast)", 0),
    FANCY("Süslü (Fancy)", 1),
    FABULOUS("Muhteşem (Fabulous)", 2)
}

enum class MinecraftParticlesMode(val label: String, val optionsValue: Int) {
    ALL("Tümü", 0),
    DECREASED("Azaltılmış", 1),
    MINIMAL("En Az", 2)
}

enum class MinecraftCloudsMode(val label: String, val optionsValue: String) {
    OFF("Kapalı", "false"),
    FAST("Hızlı", "fast"),
    FANCY("Detaylı", "true")
}

enum class MinecraftChunkBuilderMode(val label: String, val optionsValue: Int) {
    THREADED("Çoklu İş Parçacıklı (Threaded)", 0),
    SEMI_BLOCKING("Yarı Engelli (Semi-Blocking)", 1),
    FULLY_BLOCKING("Tam Senkron (Fully Blocking)", 2)
}

/**
 * Donanıma ve seçilen profile göre hesaplanan Minecraft `options.txt` ve JVM bellek önerisi.
 */
data class RecommendedPerformanceSettings(
    val profile: PerformanceProfile,
    val renderDistance: Int,
    val simulationDistance: Int,
    val graphicsMode: MinecraftGraphicsMode,
    val particles: MinecraftParticlesMode,
    val mipmapLevels: Int,
    val entityShadows: Boolean,
    val cloudsMode: MinecraftCloudsMode,
    val fpsCap: Int, // 260 = Sınırsız (Minecraft options.txt standardı)
    val chunkBuilder: MinecraftChunkBuilderMode,
    val suggestedXmxMb: Int,
    val smoothLighting: Boolean = true,
    val vsync: Boolean = false
) {
    val fpsCapDisplay: String
        get() = if (fpsCap >= 260) "Sınırsız" else "$fpsCap FPS"
}
