package com.example.data.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.local.datastore.LauncherPreferencesDataStore
import com.example.data.local.db.dao.DownloadHistoryDao
import com.example.data.local.db.dao.DownloadQueueDao
import com.example.data.local.db.entity.DownloadHistoryEntity
import com.example.data.local.db.entity.DownloadQueueEntity
import com.example.domain.model.DownloadFormatters
import com.example.domain.model.DownloadTaskItem
import com.example.domain.model.DownloadTaskStatus
import com.example.domain.model.NetworkStatusSummary
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.appendingSink
import okio.buffer
import okio.sink
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Genel çoklu paralel indirme yöneticisi motoru.
 * - Room tabanlı kalıcı indirme kuyruğu
 * - Maksimum 3 paralel indirme (Semaphore)
 * - HTTP Range ile duraklat / devam et / iptal / sil
 * - Anlık indirme hızı, % ilerleme, ETA, otomatik 3x retry ve SHA-1 doğrulama
 * - Wi-Fi only uyarısı ve ConnectivityManager ağ durumu denetimi
 */
@Singleton
class DownloadManagerEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadQueueDao: DownloadQueueDao,
    private val downloadHistoryDao: DownloadHistoryDao,
    private val preferencesDataStore: LauncherPreferencesDataStore,
    private val okHttpClient: OkHttpClient
) {
    private data class LiveMetrics(
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long,
        val etaSeconds: Long?
    )

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val parallelSemaphore = Semaphore(MAX_PARALLEL_DOWNLOADS)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val pausedFlags = ConcurrentHashMap<String, Boolean>()
    private val canceledFlags = ConcurrentHashMap<String, Boolean>()

    private val liveMetricsFlow = MutableStateFlow<Map<String, LiveMetrics>>(emptyMap())

    private val _wifiWarningBanner = MutableStateFlow<String?>(null)
    val wifiWarningBanner: StateFlow<String?> = _wifiWarningBanner.asStateFlow()

    val tasksFlow: Flow<List<DownloadTaskItem>> = combine(
        downloadQueueDao.observeAll(),
        liveMetricsFlow
    ) { entities, metricsMap ->
        entities.map { entity ->
            val live = metricsMap[entity.id]
            val base = entity.toDomain()
            if (live != null && base.status == DownloadTaskStatus.DOWNLOADING) {
                base.copy(
                    downloadedBytes = live.downloadedBytes,
                    totalBytes = live.totalBytes.coerceAtLeast(base.totalBytes),
                    speedBytesPerSec = live.speedBytesPerSec,
                    etaSeconds = live.etaSeconds
                )
            } else {
                base
            }
        }
    }

    fun getNetworkStatus(): NetworkStatusSummary {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkStatusSummary()
        val network = cm.activeNetwork ?: return NetworkStatusSummary(
            isConnected = false,
            isWifi = false,
            isMetered = true
        )
        val caps = cm.getNetworkCapabilities(network) ?: return NetworkStatusSummary(
            isConnected = false,
            isWifi = false,
            isMetered = true
        )
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        val isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        return NetworkStatusSummary(
            isConnected = hasInternet,
            isWifi = isWifi,
            isMetered = isMetered
        )
    }

    /**
     * Kuyruğa yeni indirme ekler ve ön plan servisini (Android 14+ dataSync) tetikler.
     */
    suspend fun enqueueDownload(
        title: String,
        category: String,
        url: String,
        targetPath: String,
        expectedSha1: String = "",
        bypassWifiCheck: Boolean = false
    ): Result<String> = runCatching {
        require(url.startsWith("https://") || url.startsWith("http://")) {
            "Geçerli bir HTTP/HTTPS indirme URL'si gerekli."
        }
        val prefs = preferencesDataStore.preferencesFlow.first()
        val net = getNetworkStatus()
        if (!net.isConnected) {
            throw IllegalStateException("Aktif internet bağlantısı yok.")
        }

        val id = UUID.randomUUID().toString().take(12)
        val shouldWaitForWifi = prefs.wifiOnlyDownloads && !net.isWifi && !bypassWifiCheck
        val initialStatus = if (shouldWaitForWifi) DownloadTaskStatus.PAUSED else DownloadTaskStatus.QUEUED
        val warnMsg = if (shouldWaitForWifi) {
            "Yalnızca Wi-Fi modu aktif: Mobil ağ tespit edildiği için \"$title\" duraklatıldı."
        } else {
            null
        }
        if (warnMsg != null) {
            _wifiWarningBanner.value = warnMsg
        }

        val entity = DownloadQueueEntity(
            id = id,
            title = title.ifBlank { File(targetPath).name },
            category = category,
            url = url,
            targetPath = targetPath,
            expectedSha1 = expectedSha1.trim(),
            status = initialStatus.name,
            downloadedBytes = 0L,
            totalBytes = 0L,
            retryCount = 0,
            errorMessage = warnMsg,
            createdAt = System.currentTimeMillis()
        )
        downloadQueueDao.upsert(entity)

        if (!shouldWaitForWifi) {
            RivenDownloadService.startQueue(context)
        }
        id
    }

    fun processQueue(ignoreWifiOnlyOnce: Boolean = false) {
        engineScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            val net = getNetworkStatus()
            if (prefs.wifiOnlyDownloads && !net.isWifi && !ignoreWifiOnlyOnce) {
                _wifiWarningBanner.value = "Yalnızca Wi-Fi modu açık. Mobil veri üzerinden indirme bekletiliyor."
                return@launch
            }
            _wifiWarningBanner.value = null

            val pending = downloadQueueDao.getPendingOrActive()
            for (entity in pending) {
                if (activeJobs[entity.id]?.isActive == true) continue
                pausedFlags[entity.id] = false
                canceledFlags[entity.id] = false
                launchWorker(entity.id)
            }
        }
    }

    fun pauseTask(taskId: String) {
        pausedFlags[taskId] = true
        activeJobs.remove(taskId)?.cancel()
        engineScope.launch {
            val live = liveMetricsFlow.value[taskId]
            if (live != null) {
                downloadQueueDao.updateProgress(taskId, live.downloadedBytes, live.totalBytes)
            }
            downloadQueueDao.updateStatus(taskId, DownloadTaskStatus.PAUSED.name, null)
            clearLiveMetrics(taskId)
        }
    }

    fun resumeTask(taskId: String, allowCellular: Boolean = false) {
        engineScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            val net = getNetworkStatus()
            if (prefs.wifiOnlyDownloads && !net.isWifi && !allowCellular) {
                _wifiWarningBanner.value = "Wi-Fi bağlantısı yok. İsterseniz mobil veriyle devam etmeyi onaylayın."
                downloadQueueDao.updateStatus(
                    taskId,
                    DownloadTaskStatus.PAUSED.name,
                    "Wi-Fi bekleniyor (mobil veri uyarısı)"
                )
                return@launch
            }
            _wifiWarningBanner.value = null
            pausedFlags[taskId] = false
            canceledFlags[taskId] = false
            downloadQueueDao.updateStatus(taskId, DownloadTaskStatus.QUEUED.name, null)
            RivenDownloadService.startQueue(context)
        }
    }

    fun pauseAllActive() {
        engineScope.launch {
            val pending = downloadQueueDao.getPendingOrActive()
            pending.forEach { pauseTask(it.id) }
        }
    }

    fun retryTask(taskId: String) {
        engineScope.launch {
            val existing = downloadQueueDao.getById(taskId) ?: return@launch
            pausedFlags[taskId] = false
            canceledFlags[taskId] = false
            downloadQueueDao.updateRetry(taskId, 0, DownloadTaskStatus.QUEUED.name, null)
            RivenDownloadService.startQueue(context)
        }
    }

    fun deleteTask(taskId: String) {
        canceledFlags[taskId] = true
        activeJobs.remove(taskId)?.cancel()
        engineScope.launch {
            val existing = downloadQueueDao.getById(taskId)
            if (existing != null) {
                val partFile = File("${existing.targetPath}.part")
                if (partFile.exists()) partFile.delete()
            }
            downloadQueueDao.deleteById(taskId)
            clearLiveMetrics(taskId)
        }
    }

    fun clearCompleted() {
        engineScope.launch {
            downloadQueueDao.clearFinished()
        }
    }

    fun dismissWifiWarning() {
        _wifiWarningBanner.value = null
    }

    fun hasRunningOrQueued(): Boolean = activeJobs.values.any { it.isActive }

    private fun launchWorker(taskId: String) {
        val job = engineScope.launch {
            parallelSemaphore.withPermit {
                var currentEntity = downloadQueueDao.getById(taskId) ?: return@withPermit
                if (pausedFlags[taskId] == true || canceledFlags[taskId] == true) return@withPermit

                var attempt = currentEntity.retryCount
                while (attempt <= MAX_RETRIES) {
                    if (pausedFlags[taskId] == true || canceledFlags[taskId] == true) return@withPermit
                    try {
                        downloadQueueDao.updateStatus(taskId, DownloadTaskStatus.DOWNLOADING.name, null)
                        executeRangeDownload(currentEntity)

                        // Başarıyla tamamlandı
                        downloadQueueDao.updateStatus(taskId, DownloadTaskStatus.COMPLETED.name, null)
                        clearLiveMetrics(taskId)
                        downloadHistoryDao.insertHistory(
                            DownloadHistoryEntity(
                                title = currentEntity.title,
                                category = currentEntity.category,
                                version = DownloadFormatters.formatBytes(
                                    File(currentEntity.targetPath).length()
                                ),
                                status = "COMPLETED"
                            )
                        )
                        return@withPermit
                    } catch (ce: CancellationException) {
                        clearLiveMetrics(taskId)
                        if (canceledFlags[taskId] == true) {
                            File("${currentEntity.targetPath}.part").delete()
                        }
                        return@withPermit
                    } catch (e: Exception) {
                        attempt++
                        val errMsg = e.localizedMessage ?: "İndirme hatası"
                        if (attempt <= MAX_RETRIES && pausedFlags[taskId] != true && canceledFlags[taskId] != true) {
                            downloadQueueDao.updateRetry(
                                taskId,
                                attempt,
                                DownloadTaskStatus.QUEUED.name,
                                "Yeniden deneniyor ($attempt/$MAX_RETRIES): $errMsg"
                            )
                            delay(1000L * (1 shl (attempt - 1)))
                            currentEntity = downloadQueueDao.getById(taskId) ?: return@withPermit
                        } else {
                            clearLiveMetrics(taskId)
                            downloadQueueDao.updateRetry(
                                taskId,
                                attempt,
                                DownloadTaskStatus.FAILED.name,
                                errMsg
                            )
                            return@withPermit
                        }
                    }
                }
            }
        }
        activeJobs[taskId] = job
        job.invokeOnCompletion {
            activeJobs.remove(taskId)
        }
    }

    private suspend fun executeRangeDownload(entity: DownloadQueueEntity) {
        val targetFile = File(entity.targetPath)
        targetFile.parentFile?.mkdirs()
        val partFile = File("${targetFile.absolutePath}.part")
        val existingBytes = if (partFile.exists()) partFile.length() else 0L

        val requestBuilder = Request.Builder().url(entity.url)
        if (existingBytes > 0L) {
            requestBuilder.header("Range", "bytes=$existingBytes-")
        }

        okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful && response.code != 416) {
                throw IllegalStateException("HTTP ${response.code}")
            }

            val isPartial = response.code == 206 && existingBytes > 0L
            val startOffset = if (isPartial) existingBytes else 0L
            if (!isPartial && partFile.exists()) {
                partFile.delete()
            }

            val body = response.body ?: throw IllegalStateException("Boş yanıt gövdesi")
            val bodyLen = body.contentLength()
            val totalBytes = if (bodyLen > 0L) startOffset + bodyLen else entity.totalBytes.coerceAtLeast(0L)

            var downloaded = startOffset
            var lastTickMs = System.currentTimeMillis()
            var lastDbPersistBytes = downloaded
            var bytesSinceTick = 0L

            val sink = if (isPartial) partFile.appendingSink().buffer() else partFile.sink().buffer()
            sink.use { bufferedSink ->
                body.source().use { source ->
                    val chunk = okio.Buffer()
                    while (true) {
                        if (pausedFlags[entity.id] == true || canceledFlags[entity.id] == true) {
                            throw CancellationException("Durduruldu")
                        }
                        val read = source.read(chunk, 32 * 1024L)
                        if (read == -1L) break
                        bufferedSink.write(chunk, read)
                        downloaded += read
                        bytesSinceTick += read

                        val now = System.currentTimeMillis()
                        val elapsed = now - lastTickMs
                        if (elapsed >= 350L) {
                            val speed = (bytesSinceTick * 1000L) / elapsed.coerceAtLeast(1L)
                            val eta = DownloadFormatters.computeEtaSeconds(downloaded, totalBytes, speed)
                            lastTickMs = now
                            bytesSinceTick = 0L

                            liveMetricsFlow.update { map ->
                                map + (entity.id to LiveMetrics(downloaded, totalBytes, speed, eta))
                            }
                            if (downloaded - lastDbPersistBytes >= 256 * 1024L) {
                                lastDbPersistBytes = downloaded
                                downloadQueueDao.updateProgress(entity.id, downloaded, totalBytes)
                            }
                        }
                    }
                    bufferedSink.flush()
                }
            }

            val finalTotal = if (totalBytes > 0L) totalBytes else downloaded
            downloadQueueDao.updateProgress(entity.id, downloaded, finalTotal)
        }

        // SHA-1 doğrulaması
        if (entity.expectedSha1.isNotBlank()) {
            val actualSha1 = computeSha1(partFile)
            if (!actualSha1.equals(entity.expectedSha1.trim(), ignoreCase = true)) {
                partFile.delete()
                throw IllegalStateException("SHA-1 doğrulaması başarısız (beklenen: ${entity.expectedSha1.take(8)}...)")
            }
        }

        if (targetFile.exists()) targetFile.delete()
        if (!partFile.renameTo(targetFile)) {
            partFile.copyTo(targetFile, overwrite = true)
            partFile.delete()
        }
    }

    private fun clearLiveMetrics(taskId: String) {
        liveMetricsFlow.update { it - taskId }
    }

    fun computeSha1(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(16 * 1024)
            var read = fis.read(buf)
            while (read != -1) {
                digest.update(buf, 0, read)
                read = fis.read(buf)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val MAX_PARALLEL_DOWNLOADS = 3
        const val MAX_RETRIES = 3
    }
}
