package com.example.data.runtime

import okio.FileSystem
import okio.Path.Companion.toOkioPath
import okio.buffer
import okio.sink
import okio.source
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Okio ve Apache Commons Compress kullanarak `.tar.gz` JRE arşivlerini
 * güvenli biçimde `data/runtime/jre-{versiyon}/` altına açar.
 * Path traversal (Tar Slip) koruması ve çalıştırılabilir bit (`chmod +x`) desteği içerir.
 */
@Singleton
class TarGzExtractor @Inject constructor() {

    fun extract(
        archiveFile: File,
        targetDir: File,
        onEntryExtracted: (count: Int) -> Unit = {}
    ): Int {
        if (targetDir.exists()) {
            targetDir.deleteRecursively()
        }
        targetDir.mkdirs()

        val commonRootPrefix = detectSingleRootPrefix(archiveFile)
        val canonicalBase = targetDir.canonicalPath
        var extractedCount = 0

        archiveFile.source().buffer().inputStream().use { rawStream ->
            BufferedInputStream(rawStream, 64 * 1024).use { buffered ->
                GzipCompressorInputStream(buffered).use { gzipIn ->
                    TarArchiveInputStream(gzipIn).use { tarIn ->
                        var entry: TarArchiveEntry? = tarIn.nextEntry
                        while (entry != null) {
                            validateNoTraversal(entry.name)

                            val relativeName = stripPrefix(entry.name, commonRootPrefix)
                            if (relativeName.isNotEmpty() && relativeName != ".") {
                                val destFile = File(targetDir, relativeName).canonicalFile
                                // Tar Slip / Path Traversal doğrulaması
                                if (destFile.path != canonicalBase &&
                                    !destFile.path.startsWith(canonicalBase + File.separator)
                                ) {
                                    throw SecurityException("Güvensiz arşiv yolu engellendi: ${entry.name}")
                                }

                                if (entry.isDirectory) {
                                    destFile.mkdirs()
                                } else if (entry.isSymbolicLink) {
                                    // Yalnızca hedef dizin içinde kalan güvenli sembolik bağlantılara izin ver
                                    val linkTarget = File(destFile.parentFile, entry.linkName).canonicalFile
                                    if (linkTarget.path != canonicalBase &&
                                        !linkTarget.path.startsWith(canonicalBase + File.separator)
                                    ) {
                                        throw SecurityException("Güvensiz sembolik bağlantı engellendi: ${entry.linkName}")
                                    }
                                    destFile.parentFile?.mkdirs()
                                    runCatching {
                                        java.nio.file.Files.createSymbolicLink(
                                            destFile.toPath(),
                                            java.nio.file.Paths.get(entry.linkName)
                                        )
                                    }
                                } else {
                                    destFile.parentFile?.mkdirs()
                                    destFile.sink().buffer().use { outSink ->
                                        val buffer = ByteArray(32 * 1024)
                                        var bytesRead = tarIn.read(buffer)
                                        while (bytesRead != -1) {
                                            outSink.write(buffer, 0, bytesRead)
                                            bytesRead = tarIn.read(buffer)
                                        }
                                    }

                                    // Unix çalıştırılabilir izinlerini koru (bin/java vb.)
                                    val isExecutable = (entry.mode and 0x49) != 0 ||
                                        relativeName.startsWith("bin/")
                                    if (isExecutable) {
                                        destFile.setExecutable(true, false)
                                    }
                                }
                                extractedCount++
                                if (extractedCount % 25 == 0) {
                                    onEntryExtracted(extractedCount)
                                }
                            }
                            entry = tarIn.nextEntry
                        }
                    }
                }
            }
        }

        // Arşiv çıkarıldıktan sonra geçici dosyayı temizle
        FileSystem.SYSTEM.delete(archiveFile.toOkioPath(), mustExist = false)
        onEntryExtracted(extractedCount)
        return extractedCount
    }

    private fun validateNoTraversal(rawName: String) {
        val segments = rawName.split('/', '\\')
        if (segments.any { it == ".." }) {
            throw SecurityException("Güvensiz arşiv yolu engellendi: $rawName")
        }
    }

    /**
     * Arşivdeki tüm girişler tek bir kök klasör altında toplanmışsa (ör. `jre17-arm64/...`)
     * bu öneki algılar ve çıkarırken soyarak doğrudan `jre-{versiyon}/bin/` yapısını sağlar.
     */
    private fun detectSingleRootPrefix(archiveFile: File): String? {
        var commonRoot: String? = null
        var inspected = 0

        archiveFile.source().buffer().inputStream().use { raw ->
            BufferedInputStream(raw, 32 * 1024).use { buf ->
                GzipCompressorInputStream(buf).use { gz ->
                    TarArchiveInputStream(gz).use { tar ->
                        var entry: TarArchiveEntry? = tar.nextEntry
                        while (entry != null && inspected < 40) {
                            validateNoTraversal(entry.name)
                            val normalized = normalizeLeading(entry.name).trimEnd('/')
                            if (normalized.isNotEmpty() && normalized != ".") {
                                if (!normalized.contains('/') && !entry.isDirectory) {
                                    return null
                                }
                                val topSegment = normalized.substringBefore('/')
                                if (commonRoot == null) {
                                    commonRoot = topSegment
                                } else if (commonRoot != topSegment) {
                                    return null
                                }
                                inspected++
                            }
                            entry = tar.nextEntry
                        }
                    }
                }
            }
        }

        return commonRoot?.takeIf { it !in setOf("bin", "lib", "conf", "legal") }
    }

    private fun normalizeLeading(entryName: String): String {
        var current = entryName.trimStart('/')
        while (current.startsWith("./")) {
            current = current.removePrefix("./")
        }
        return current
    }

    private fun stripPrefix(entryName: String, rootPrefix: String?): String {
        val cleaned = normalizeLeading(entryName)
        if (rootPrefix == null) return cleaned
        return when {
            cleaned == rootPrefix || cleaned == "$rootPrefix/" -> ""
            cleaned.startsWith("$rootPrefix/") -> cleaned.removePrefix("$rootPrefix/")
            else -> cleaned
        }
    }
}
