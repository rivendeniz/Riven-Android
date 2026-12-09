package com.example.data.minecraft

import android.content.Context
import com.example.data.local.db.dao.DownloadHistoryDao
import com.example.data.local.db.entity.DownloadHistoryEntity
import com.example.data.remote.api.MojangMetaApi
import com.example.domain.model.MinecraftVersionSummary
import com.example.domain.model.VersionDownloadProgress
import com.example.domain.model.VersionManifestResult
import com.example.domain.model.VersionReleaseType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.buffer
import okio.sink
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mojang sürüm manifestini çeken ve seçilen sürümün:
 * - `versions/{sürüm}/{sürüm}.json`
 * - `client.jar`
 * - tüm platformlar için `libraries`
 * - `assets` (index + objects)
 * dosyalarını SHA-1 doğrulaması, paralel indirme ve yeniden deneme (retry) ile kuran yönetici.
 */
@Singleton
class MinecraftVersionDownloader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mojangMetaApi: MojangMetaApi,
    private val okHttpClient: OkHttpClient,
    private val versionJsonParser: VersionJsonParser,
    private val downloadHistoryDao: DownloadHistoryDao
) {

    val minecraftBaseDir: File
        get() = File(context.filesDir, "data/minecraft")

    fun getVersionDir(versionId: String): File =
        versionJsonParser.resolveSafely(File(minecraftBaseDir, "versions"), versionId)

    fun getNativesDir(versionId: String): File =
        versionJsonParser.resolveSafely(File(minecraftBaseDir, "natives"), versionId)

    fun isVersionInstalled(versionId: String): Boolean {
        val dir = getVersionDir(versionId)
        val jsonFile = File(dir, "$versionId.json")
        val jarFile = File(dir, "$versionId.jar")
        return jsonFile.exists() && jarFile.exists() && jarFile.length() > 0L
    }

    /**
     * Mojang piston-meta `version_manifest_v2.json` listesini çeker ve
     * cihazda kurulu olan sürümleri işaretler.
     */
    suspend fun fetchVersionManifest(): Result<VersionManifestResult> = withContext(Dispatchers.IO) {
        runCatching {
            val response = mojangMetaApi.getVersionManifestRaw()
            if (!response.isSuccessful) {
                throw IllegalStateException("Sürüm manifesti alınamadı (HTTP ${response.code()}).")
            }
            val raw = response.body()?.string()
                ?: throw IllegalStateException("Sürüm manifesti boş döndü.")
            val dto = versionJsonParser.parseManifest(raw)

            VersionManifestResult(
                latestRelease = dto.latest.release,
                latestSnapshot = dto.latest.snapshot,
                versions = dto.versions.map { item ->
                    MinecraftVersionSummary(
                        id = item.id,
                        type = VersionReleaseType.fromApi(item.type),
                        url = item.url,
                        sha1 = item.sha1,
                        releaseTime = item.releaseTime,
                        isInstalled = isVersionInstalled(item.id)
                    )
                }
            )
        }
    }

    /**
     * Seçilen sürümün JSON, client.jar, tüm platform kütüphaneleri ve asset nesnelerini indirir.
     */
    fun downloadVersion(summary: MinecraftVersionSummary): Flow<VersionDownloadProgress> = flow {
        val versionId = summary.id
        emit(VersionDownloadProgress.FetchingManifest(versionId))

        try {
            val versionDir = getVersionDir(versionId)
            val librariesDir = File(minecraftBaseDir, "libraries")
            val assetsDir = File(minecraftBaseDir, "assets")
            val indexesDir = File(assetsDir, "indexes")
            val objectsDir = File(assetsDir, "objects")
            val nativesDir = getNativesDir(versionId)

            versionDir.mkdirs()
            librariesDir.mkdirs()
            indexesDir.mkdirs()
            objectsDir.mkdirs()
            nativesDir.mkdirs()

            // 1. versions/{sürüm}/{sürüm}.json indir ve doğrula
            val versionJsonFile = File(versionDir, "$versionId.json")
            downloadWithSha1AndRetry(
                url = summary.url,
                targetFile = versionJsonFile,
                expectedSha1 = summary.sha1
            )
            val versionJson = versionJsonParser.parseVersionJson(versionJsonFile.readText())

            // 2. İndirilecek tüm görevleri topla (client.jar + tüm platform kütüphaneleri)
            val tasks = mutableListOf<DownloadFileTask>()

            versionJson.downloads?.client?.let { client ->
                tasks.add(
                    DownloadFileTask(
                        url = client.url,
                        targetFile = File(versionDir, "$versionId.jar"),
                        sha1 = client.sha1,
                        size = client.size
                    )
                )
            } ?: throw IllegalStateException("Sürüm JSON içinde client.jar bağlantısı bulunamadı.")

            versionJson.libraries.forEach { lib ->
                lib.downloads?.artifact?.let { artifact ->
                    val relPath = artifact.path ?: versionJsonParser.mavenCoordinateToPath(lib.name)
                    if (relPath.isNotBlank()) {
                        tasks.add(
                            DownloadFileTask(
                                url = artifact.url,
                                targetFile = versionJsonParser.resolveSafely(librariesDir, relPath),
                                sha1 = artifact.sha1,
                                size = artifact.size
                            )
                        )
                    }
                }
                // Tüm platform sınıflandırıcıları (classifiers) dahil edilir
                lib.downloads?.classifiers?.values?.forEach { classifierArtifact ->
                    val relPath = classifierArtifact.path
                    if (!relPath.isNullOrBlank() && classifierArtifact.url.isNotBlank()) {
                        tasks.add(
                            DownloadFileTask(
                                url = classifierArtifact.url,
                                targetFile = versionJsonParser.resolveSafely(librariesDir, relPath),
                                sha1 = classifierArtifact.sha1,
                                size = classifierArtifact.size
                            )
                        )
                    }
                }
            }

            // 3. Asset Index indir ve içindeki tüm asset objects görevlerini ekle
            versionJson.assetIndex?.let { assetIdx ->
                val indexFile = versionJsonParser.resolveSafely(indexesDir, "${assetIdx.id}.json")
                downloadWithSha1AndRetry(
                    url = assetIdx.url,
                    targetFile = indexFile,
                    expectedSha1 = assetIdx.sha1
                )
                val assetIndexJson = versionJsonParser.parseAssetIndex(indexFile.readText())
                assetIndexJson.objects.values.distinctBy { it.hash }.forEach { assetObj ->
                    if (assetObj.hash.length >= 2) {
                        val prefix = assetObj.hash.substring(0, 2)
                        val relObjPath = "$prefix/${assetObj.hash}"
                        tasks.add(
                            DownloadFileTask(
                                url = "https://resources.download.minecraft.net/$relObjPath",
                                targetFile = versionJsonParser.resolveSafely(objectsDir, relObjPath),
                                sha1 = assetObj.hash,
                                size = assetObj.size
                            )
                        )
                    }
                }
            }

            val uniqueTasks = tasks.distinctBy { it.targetFile.absolutePath }
            val totalFiles = uniqueTasks.size
            val totalBytes = uniqueTasks.sumOf { it.size.coerceAtLeast(0L) }
            val completedFiles = AtomicInteger(0)
            val downloadedBytes = AtomicLong(0L)

            emit(
                VersionDownloadProgress.Downloading(
                    versionId = versionId,
                    stage = "Client, kütüphaneler ve asset'ler indiriliyor...",
                    completedFiles = 0,
                    totalFiles = totalFiles,
                    downloadedBytes = 0L,
                    totalBytes = totalBytes
                )
            )

            // 4. Paralel indirme (6 eşzamanlı bağlantı) + SHA-1 doğrulama + Retry
            val semaphore = Semaphore(permits = 6)
            coroutineScope {
                val jobs = uniqueTasks.map { task ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            downloadWithSha1AndRetry(
                                url = task.url,
                                targetFile = task.targetFile,
                                expectedSha1 = task.sha1
                            )
                            val done = completedFiles.incrementAndGet()
                            val bytes = downloadedBytes.addAndGet(
                                task.size.takeIf { it > 0L } ?: task.targetFile.length()
                            )
                            done to bytes
                        }
                    }
                }

                // İlerlemeyi düzenli aralıklarla yayınla
                for (job in jobs) {
                    val (done, bytes) = job.await()
                    if (done % 15 == 0 || done == totalFiles) {
                        emit(
                            VersionDownloadProgress.Downloading(
                                versionId = versionId,
                                stage = "Dosyalar doğrulanıyor ($done / $totalFiles)",
                                completedFiles = done,
                                totalFiles = totalFiles,
                                downloadedBytes = bytes,
                                totalBytes = totalBytes
                            )
                        )
                    }
                }
            }

            downloadHistoryDao.insertHistory(
                DownloadHistoryEntity(
                    title = "Minecraft $versionId",
                    category = "MINECRAFT_VERSION",
                    version = versionId,
                    status = "COMPLETED"
                )
            )

            emit(VersionDownloadProgress.Completed(versionId))
        } catch (e: Exception) {
            downloadHistoryDao.insertHistory(
                DownloadHistoryEntity(
                    title = "Minecraft $versionId",
                    category = "MINECRAFT_VERSION",
                    version = versionId,
                    status = "FAILED"
                )
            )
            emit(
                VersionDownloadProgress.Error(
                    versionId = versionId,
                    message = e.localizedMessage ?: "Sürüm indirilirken hata oluştu."
                )
            )
        }
    }.flowOn(Dispatchers.IO)

    suspend fun deleteVersion(versionId: String): Boolean = withContext(Dispatchers.IO) {
        val versionDeleted = getVersionDir(versionId).deleteRecursively()
        val nativesDeleted = getNativesDir(versionId).deleteRecursively()
        versionDeleted || nativesDeleted
    }

    private suspend fun downloadWithSha1AndRetry(
        url: String,
        targetFile: File,
        expectedSha1: String,
        maxRetries: Int = 3
    ) {
        // Dosya zaten varsa ve SHA-1 tutuyorsa indirmeyi atla
        if (targetFile.exists() && targetFile.length() > 0L) {
            if (expectedSha1.isBlank() || verifySha1(targetFile, expectedSha1)) {
                return
            }
        }

        targetFile.parentFile?.mkdirs()
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        var lastError: Throwable? = null

        for (attempt in 1..maxRetries) {
            try {
                val request = Request.Builder().url(url).build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("HTTP ${response.code} ($url)")
                    }
                    val body = response.body ?: throw IllegalStateException("Boş gövde ($url)")
                    tempFile.sink().buffer().use { sink ->
                        sink.writeAll(body.source())
                        sink.flush()
                    }
                }

                if (expectedSha1.isNotBlank() && !verifySha1(tempFile, expectedSha1)) {
                    throw IllegalStateException("SHA-1 doğrulaması başarısız: ${targetFile.name}")
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                return
            } catch (e: Exception) {
                lastError = e
                if (tempFile.exists()) tempFile.delete()
                if (attempt < maxRetries) {
                    delay(400L * attempt)
                }
            }
        }

        throw lastError ?: IllegalStateException("İndirme başarısız: $url")
    }

    fun verifySha1(file: File, expectedSha1: String): Boolean {
        if (!file.exists()) return false
        val digest = MessageDigest.getInstance("SHA-1")
        FileInputStream(file).use { fis ->
            val buffer = ByteArray(16 * 1024)
            var read = fis.read(buffer)
            while (read != -1) {
                digest.update(buffer, 0, read)
                read = fis.read(buffer)
            }
        }
        val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
        return actualHex.equals(expectedSha1.trim(), ignoreCase = true)
    }

    private data class DownloadFileTask(
        val url: String,
        val targetFile: File,
        val sha1: String,
        val size: Long
    )
}
