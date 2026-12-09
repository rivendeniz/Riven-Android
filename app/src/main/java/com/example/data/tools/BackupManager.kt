package com.example.data.tools

import android.content.Context
import android.net.Uri
import com.example.data.local.datastore.LauncherPreferencesDataStore
import com.example.data.minecraft.MinecraftVersionDownloader
import com.example.data.minecraft.VersionJsonParser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class BackupSummary(
    val fileCount: Int,
    val totalBytes: Long,
    val includedSections: List<String>
)

@Serializable
data class BackupPreferencesSnapshot(
    val allocatedRamMb: Int = 2048,
    val autoGcOptimization: Boolean = true,
    val customJvmArgs: String = "",
    val pojavRenderer: String = "GL4ES",
    val performanceProfile: String = "BALANCED",
    val fpsOverlayEnabled: Boolean = true,
    val appLanguage: String = "system",
    val wifiOnlyDownloads: Boolean = false
)

/**
 * SAF (Storage Access Framework) üzerinden dünyaları (`saves/`), modları (`mods/`)
 * ve ayarları (`options.txt` + başlatıcı tercihleri) `.zip` olarak yedekleyen ve geri yükleyen yönetici.
 * ZIP Slip yol aşımı (path traversal) korumasına sahiptir.
 */
@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val versionDownloader: MinecraftVersionDownloader,
    private val versionJsonParser: VersionJsonParser,
    private val preferencesDataStore: LauncherPreferencesDataStore,
    private val json: Json
) {

    suspend fun exportBackupZip(
        targetUri: Uri,
        includeWorlds: Boolean,
        includeMods: Boolean,
        includeSettings: Boolean
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = preferencesDataStore.preferencesFlow.first()
            val gameDir = prefs.activeInstanceDir
                ?.takeIf { it.isNotBlank() }
                ?.let { File(it) }
                ?: versionDownloader.minecraftBaseDir
            gameDir.mkdirs()

            var filesWritten = 0
            var bytesWritten = 0L
            val sections = mutableListOf<String>()

            context.contentResolver.openOutputStream(targetUri)?.use { rawOut ->
                ZipOutputStream(BufferedOutputStream(rawOut)).use { zos ->
                    if (includeWorlds) {
                        val savesDir = File(gameDir, "saves")
                        if (savesDir.exists()) {
                            val countBefore = filesWritten
                            val added = writeDirectoryToZip(savesDir, "saves", zos)
                            filesWritten += added.first
                            bytesWritten += added.second
                            if (filesWritten > countBefore) sections.add("Dünyalar")
                        }
                    }

                    if (includeMods) {
                        val modsDir = File(gameDir, "mods")
                        if (modsDir.exists()) {
                            val countBefore = filesWritten
                            val added = writeDirectoryToZip(modsDir, "mods", zos)
                            filesWritten += added.first
                            bytesWritten += added.second
                            if (filesWritten > countBefore) sections.add("Modlar")
                        }
                    }

                    if (includeSettings) {
                        val optionsFile = File(gameDir, "options.txt")
                        if (optionsFile.exists() && optionsFile.isFile) {
                            bytesWritten += writeFileToZip(optionsFile, "settings/options.txt", zos)
                            filesWritten++
                        }

                        val snapshot = BackupPreferencesSnapshot(
                            allocatedRamMb = prefs.allocatedRamMb,
                            autoGcOptimization = prefs.autoGcOptimization,
                            customJvmArgs = prefs.customJvmArgs,
                            pojavRenderer = prefs.pojavRenderer,
                            performanceProfile = prefs.performanceProfile,
                            fpsOverlayEnabled = prefs.fpsOverlayEnabled,
                            appLanguage = prefs.appLanguage,
                            wifiOnlyDownloads = prefs.wifiOnlyDownloads
                        )
                        val encoded = json.encodeToString(BackupPreferencesSnapshot.serializer(), snapshot)
                            .toByteArray(Charsets.UTF_8)
                        zos.putNextEntry(ZipEntry("settings/riven_preferences.json"))
                        zos.write(encoded)
                        zos.closeEntry()
                        filesWritten++
                        bytesWritten += encoded.size
                        sections.add("Ayarlar")
                    }
                }
            } ?: throw IllegalStateException("Yedek dosyası yazılmak üzere açılamadı.")

            BackupSummary(
                fileCount = filesWritten,
                totalBytes = bytesWritten,
                includedSections = sections
            )
        }
    }

    suspend fun importBackupZip(sourceUri: Uri): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = preferencesDataStore.preferencesFlow.first()
            val gameDir = prefs.activeInstanceDir
                ?.takeIf { it.isNotBlank() }
                ?.let { File(it) }
                ?: versionDownloader.minecraftBaseDir
            gameDir.mkdirs()

            var restoredFiles = 0
            var restoredBytes = 0L
            val sections = linkedSetOf<String>()

            context.contentResolver.openInputStream(sourceUri)?.use { rawIn ->
                ZipInputStream(BufferedInputStream(rawIn)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val cleanName = entry.name.replace('\\', '/').trimStart('/')
                            validateZipEntrySafety(cleanName)

                            when {
                                cleanName.startsWith("saves/") -> {
                                    val dest = versionJsonParser.resolveSafely(gameDir, cleanName)
                                    restoredBytes += copyStreamToFile(zis, dest)
                                    restoredFiles++
                                    sections.add("Dünyalar")
                                }
                                cleanName.startsWith("mods/") -> {
                                    val dest = versionJsonParser.resolveSafely(gameDir, cleanName)
                                    restoredBytes += copyStreamToFile(zis, dest)
                                    restoredFiles++
                                    sections.add("Modlar")
                                }
                                cleanName == "settings/options.txt" -> {
                                    val dest = versionJsonParser.resolveSafely(gameDir, "options.txt")
                                    restoredBytes += copyStreamToFile(zis, dest)
                                    restoredFiles++
                                    sections.add("Ayarlar")
                                }
                                cleanName == "settings/riven_preferences.json" -> {
                                    val text = zis.readBytes().toString(Charsets.UTF_8)
                                    val snapshot = json.decodeFromString(
                                        BackupPreferencesSnapshot.serializer(),
                                        text
                                    )
                                    preferencesDataStore.setAllocatedRamMb(snapshot.allocatedRamMb)
                                    preferencesDataStore.setAutoGcOptimization(snapshot.autoGcOptimization)
                                    preferencesDataStore.setCustomJvmArgs(snapshot.customJvmArgs)
                                    preferencesDataStore.setPojavRenderer(snapshot.pojavRenderer)
                                    preferencesDataStore.setPerformanceProfile(snapshot.performanceProfile)
                                    preferencesDataStore.setFpsOverlayEnabled(snapshot.fpsOverlayEnabled)
                                    preferencesDataStore.setAppLanguage(snapshot.appLanguage)
                                    preferencesDataStore.setWifiOnlyDownloads(snapshot.wifiOnlyDownloads)
                                    restoredFiles++
                                    restoredBytes += text.length
                                    sections.add("Ayarlar")
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: throw IllegalStateException("Yedek arşivi okunamadı.")

            BackupSummary(
                fileCount = restoredFiles,
                totalBytes = restoredBytes,
                includedSections = sections.toList()
            )
        }
    }

    fun validateZipEntrySafety(entryName: String) {
        val normalized = entryName.replace('\\', '/')
        if (normalized.isBlank() ||
            normalized.startsWith("/") ||
            normalized.contains("..")
        ) {
            throw SecurityException("Güvensiz ZIP arşiv yolu engellendi: $entryName")
        }
    }

    private fun writeDirectoryToZip(dir: File, zipPrefix: String, zos: ZipOutputStream): Pair<Int, Long> {
        var count = 0
        var bytes = 0L
        dir.walkTopDown().forEach { file ->
            if (file.isFile) {
                val rel = file.relativeTo(dir).path.replace(File.separatorChar, '/')
                bytes += writeFileToZip(file, "$zipPrefix/$rel", zos)
                count++
            }
        }
        return count to bytes
    }

    private fun writeFileToZip(file: File, entryPath: String, zos: ZipOutputStream): Long {
        zos.putNextEntry(ZipEntry(entryPath))
        var total = 0L
        FileInputStream(file).use { fis ->
            val buf = ByteArray(16 * 1024)
            var read = fis.read(buf)
            while (read != -1) {
                zos.write(buf, 0, read)
                total += read
                read = fis.read(buf)
            }
        }
        zos.closeEntry()
        return total
    }

    private fun copyStreamToFile(zis: ZipInputStream, dest: File): Long {
        dest.parentFile?.mkdirs()
        var total = 0L
        FileOutputStream(dest).use { fos ->
            val buf = ByteArray(16 * 1024)
            var read = zis.read(buf)
            while (read != -1) {
                fos.write(buf, 0, read)
                total += read
                read = zis.read(buf)
            }
        }
        return total
    }
}
