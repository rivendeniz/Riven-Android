package com.example.data.tools

import com.example.data.minecraft.MinecraftVersionDownloader
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class CrashSeverity(val label: String) {
    CRITICAL("Kritik"),
    HIGH("Yüksek"),
    MEDIUM("Orta"),
    INFO("Bilgi")
}

enum class CrashQuickAction(val label: String) {
    OPEN_JAVA_SETTINGS("Java Ayarlarına Git"),
    OPEN_PERFORMANCE("Performans Motorunu Aç"),
    OPEN_MODS("Mod Merkezini Aç"),
    NONE("")
}

data class CrashDiagnosis(
    val issueTitle: String,
    val severity: CrashSeverity,
    val explanation: String,
    val recommendations: List<String>,
    val quickAction: CrashQuickAction = CrashQuickAction.NONE
)

/**
 * JVM, PojavLauncher ve Minecraft crash raporlarını tarayarak kök nedeni tespit eden
 * ve uygulanabilir çözüm önerileri sunan tanı motoru.
 */
@Singleton
class CrashLogAnalyzer @Inject constructor(
    private val versionDownloader: MinecraftVersionDownloader
) {

    fun loadLatestCrashReport(instanceDirOverride: String? = null): Pair<String, String>? {
        val base = instanceDirOverride?.takeIf { it.isNotBlank() }?.let { File(it) }
            ?: versionDownloader.minecraftBaseDir
        val crashDir = File(base, "crash-reports")
        val latestCrash = crashDir.listFiles()
            ?.filter { it.isFile && (it.name.endsWith(".txt") || it.name.endsWith(".log")) }
            ?.maxByOrNull { it.lastModified() }
        if (latestCrash != null) {
            return latestCrash.name to latestCrash.readText().take(32_000)
        }
        val latestLog = File(base, "logs/latest.log")
        if (latestLog.exists() && latestLog.isFile) {
            return latestLog.name to latestLog.readText().takeLast(32_000)
        }
        return null
    }

    fun analyze(rawLog: String): List<CrashDiagnosis> {
        if (rawLog.isBlank()) {
            return listOf(
                CrashDiagnosis(
                    issueTitle = "Analiz Edilecek Log Boş",
                    severity = CrashSeverity.INFO,
                    explanation = "Henüz crash raporu veya JVM çıktısı bulunmuyor.",
                    recommendations = listOf(
                        "Oyunu başlattıktan sonra oluşan çıktıyı buraya yapıştırın veya 'Son Crash Raporunu Yükle' butonunu kullanın."
                    )
                )
            )
        }

        val findings = mutableListOf<CrashDiagnosis>()
        val lower = rawLog.lowercase()

        // 1. Bellek Yetmezliği (OutOfMemoryError)
        if (lower.contains("outofmemoryerror") ||
            lower.contains("java heap space") ||
            lower.contains("gc overhead limit exceeded")
        ) {
            findings.add(
                CrashDiagnosis(
                    issueTitle = "JVM Bellek Yetersizliği (OutOfMemoryError)",
                    severity = CrashSeverity.CRITICAL,
                    explanation = "Minecraft için ayrılan -Xmx bellek sınırı aşıldı.",
                    recommendations = listOf(
                        "Java Ayarları veya Performans Motoru üzerinden -Xmx değerini cihaz RAM'ine göre artırın (ör. 3072 MB - 4096 MB).",
                        "Çok fazla yüksek çözünürlüklü kaynak paketi veya mod varsa Render Distance değerini düşürün."
                    ),
                    quickAction = CrashQuickAction.OPEN_PERFORMANCE
                )
            )
        }

        // 2. Java Sürümü Uyumsuzluğu
        if (lower.contains("unsupportedclassversionerror") ||
            lower.contains("class file version") ||
            lower.contains("compiled by a more recent version of the java runtime")
        ) {
            findings.add(
                CrashDiagnosis(
                    issueTitle = "Java Sürümü Uyumsuzluğu",
                    severity = CrashSeverity.CRITICAL,
                    explanation = "Çalıştırılan Minecraft veya mod loader sürümü daha yeni bir Java sürümü gerektiriyor.",
                    recommendations = listOf(
                        "MC 1.20.5+ sürümleri için Java 21, MC 1.17-1.20.4 için Java 17, MC 1.16.5 ve altı için Java 8 seçin.",
                        "Java Ayarları ekranından ilgili JRE'yi indirip 'Otomatik' seçeneğini kullanın."
                    ),
                    quickAction = CrashQuickAction.OPEN_JAVA_SETTINGS
                )
            )
        }

        // 3. Eksik Mod Bağımlılığı / Mixin / Mod Loader Hatası
        if (lower.contains("modresolutionexception") ||
            lower.contains("missing or unsupported mandatory dependencies") ||
            lower.contains("mixinapplyerror") ||
            lower.contains("critical injection failure") ||
            lower.contains("requires mod")
        ) {
            findings.add(
                CrashDiagnosis(
                    issueTitle = "Mod Bağımlılığı veya Mixin Çakışması",
                    severity = CrashSeverity.HIGH,
                    explanation = "Kurulu modlardan biri eksik bir kütüphane moduna (ör. Fabric API, Architectury) ihtiyaç duyuyor veya başka bir modla çakışıyor.",
                    recommendations = listOf(
                        "Mod Merkezi > Yüklü sekmesindeki çakışma uyarılarını inceleyin.",
                        "Hata mesajında adı geçen eksik mod veya uyumsuz sürümü güncelleyin/kaldırın."
                    ),
                    quickAction = CrashQuickAction.OPEN_MODS
                )
            )
        }

        // 4. OpenGL / GL4ES / Grafik Sürücüsü Çökmesi
        if (lower.contains("glfw error") ||
            lower.contains("egl_bad") ||
            lower.contains("gl4es") ||
            lower.contains("opengl") && lower.contains("error") ||
            lower.contains("shader") && lower.contains("compile")
        ) {
            findings.add(
                CrashDiagnosis(
                    issueTitle = "OpenGL / Pojav Renderer Uyumsuzluğu",
                    severity = CrashSeverity.HIGH,
                    explanation = "Seçilen GLES/OpenGL uyumluluk katmanı (GL4ES / ANGLE / Zink) bu shader veya grafik ayarıyla hata verdi.",
                    recommendations = listOf(
                        "Performans Motoru veya Oyun Penceresi içinden GL4ES ↔ Zink/ANGLE renderer geçişi yapın.",
                        "Fabulous grafik modu veya ağır shader paketlerini kapatarak 'Fast' moda geçin."
                    ),
                    quickAction = CrashQuickAction.OPEN_PERFORMANCE
                )
            )
        }

        // 5. Eksik native .so veya kütüphane
        if (lower.contains("unsatisfiedlinkerror") ||
            lower.contains("classnotfoundexception") ||
            lower.contains("no lwjgl in java.library.path")
        ) {
            findings.add(
                CrashDiagnosis(
                    issueTitle = "Eksik Kütüphane veya Native Modül",
                    severity = CrashSeverity.HIGH,
                    explanation = "Classpath kütüphaneleri veya PojavLauncher native `.so` dosyaları eksik ya da yanlış yolda.",
                    recommendations = listOf(
                        "Sürümler sekmesinden seçili Minecraft sürümünü yeniden doğrulayıp indirin.",
                        "Mod Loader kullanıyorsanız Fabric/Forge profilini Mod Merkezi > Loader kısmından tekrar kurun."
                    ),
                    quickAction = CrashQuickAction.OPEN_MODS
                )
            )
        }

        if (findings.isEmpty()) {
            val hasException = lower.contains("exception") || lower.contains("fatal") || lower.contains("crash")
            findings.add(
                CrashDiagnosis(
                    issueTitle = if (hasException) "Bilinmeyen JVM / Oyun Hatası" else "Belirgin Crash İmzası Bulunamadı",
                    severity = if (hasException) CrashSeverity.MEDIUM else CrashSeverity.INFO,
                    explanation = if (hasException) {
                        "Log içinde bir istisna tespit edildi ancak bilinen şablonlarla doğrudan eşleşmedi."
                    } else {
                        "İncelenen log metninde kritik bir crash imzası saptanmadı."
                    },
                    recommendations = listOf(
                        "Caused by: satırının altındaki ilk sınıf ve mod adını kontrol edin.",
                        "Gerekirse Dengeli performans profiline dönüp modları tek tek test edin."
                    )
                )
            )
        }

        return findings
    }
}
