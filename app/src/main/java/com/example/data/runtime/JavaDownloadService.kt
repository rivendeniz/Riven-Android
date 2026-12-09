package com.example.data.runtime

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.db.dao.DownloadHistoryDao
import com.example.data.local.db.entity.DownloadHistoryEntity
import com.example.domain.model.JavaDownloadState
import com.example.domain.model.JavaMajorVersion
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.appendingSink
import okio.buffer
import okio.sink
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Arka planda Android ARM64 uyumlu JRE tar.gz paketlerini indiren,
 * duraklat/devam (HTTP Range) ve çıkarma işlemlerini yöneten Foreground Service.
 */
@AndroidEntryPoint
class JavaDownloadService : Service() {

    @Inject lateinit var okHttpClient: OkHttpClient
    @Inject lateinit var javaDownloadSources: JavaDownloadSources
    @Inject lateinit var javaRuntimeManager: JavaRuntimeManager
    @Inject lateinit var tarGzExtractor: TarGzExtractor
    @Inject lateinit var stateHolder: JavaDownloadStateHolder
    @Inject lateinit var downloadHistoryDao: DownloadHistoryDao

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<JavaMajorVersion, Job>()
    private val pausedByUser = ConcurrentHashMap<JavaMajorVersion, Boolean>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val major = intent?.getIntExtra(EXTRA_JAVA_MAJOR, -1) ?: -1
        if (major <= 0) {
            stopSelfIfIdle()
            return START_NOT_STICKY
        }
        val version = JavaMajorVersion.fromMajor(major)

        when (intent?.action) {
            ACTION_START_OR_RESUME -> {
                pausedByUser[version] = false
                startForegroundCompat(
                    buildNotification(
                        version = version,
                        title = "${version.displayName} indiriliyor",
                        text = "PojavLauncher ARM64 kaynağı hazırlanıyor...",
                        progress = 0,
                        indeterminate = true,
                        isPaused = false
                    )
                )
                launchDownload(version)
            }

            ACTION_PAUSE -> {
                pausedByUser[version] = true
                activeJobs.remove(version)?.cancel()
                val partial = javaRuntimeManager.getPartialArchiveFile(version)
                val current = stateHolder.getState(version)
                val downloaded = when (current) {
                    is JavaDownloadState.Downloading -> current.downloadedBytes
                    is JavaDownloadState.Paused -> current.downloadedBytes
                    else -> if (partial.exists()) partial.length() else 0L
                }
                val total = when (current) {
                    is JavaDownloadState.Downloading -> current.totalBytes
                    is JavaDownloadState.Paused -> current.totalBytes
                    else -> 0L
                }
                val pausedState = JavaDownloadState.Paused(version, downloaded, total)
                stateHolder.updateState(version, pausedState)
                notifyUpdate(
                    buildNotification(
                        version = version,
                        title = "${version.displayName} duraklatıldı",
                        text = formatBytesPair(downloaded, total),
                        progress = (pausedState.progress * 100).toInt(),
                        indeterminate = false,
                        isPaused = true
                    )
                )
            }

            ACTION_CANCEL -> {
                pausedByUser[version] = false
                activeJobs.remove(version)?.cancel()
                val partial = javaRuntimeManager.getPartialArchiveFile(version)
                if (partial.exists()) partial.delete()
                stateHolder.updateState(version, JavaDownloadState.Idle)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelfIfIdle()
            }
        }

        return START_NOT_STICKY
    }

    private fun launchDownload(version: JavaMajorVersion) {
        if (activeJobs[version]?.isActive == true) return

        val job = serviceScope.launch {
            try {
                javaRuntimeManager.downloadCacheDir.mkdirs()
                val partialFile = javaRuntimeManager.getPartialArchiveFile(version)
                val urls = javaDownloadSources.resolveCandidateUrls(version)

                var downloadedSuccess = false
                var lastError: String? = null

                for (url in urls) {
                    if (pausedByUser[version] == true) return@launch
                    try {
                        downloadFileWithResume(version, url, partialFile)
                        downloadedSuccess = true
                        break
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        lastError = e.localizedMessage ?: "İndirme hatası"
                    }
                }

                if (!downloadedSuccess) {
                    throw IllegalStateException(
                        lastError ?: "${version.displayName} için uygun ARM64 kaynağına ulaşılamadı."
                    )
                }

                // Çıkarma aşaması: Okio + Apache Commons Compress
                stateHolder.updateState(version, JavaDownloadState.Extracting(version, 0))
                notifyUpdate(
                    buildNotification(
                        version = version,
                        title = "${version.displayName} çıkarılıyor",
                        text = "data/runtime/${version.folderName}/ kuruluyor...",
                        progress = 0,
                        indeterminate = true,
                        isPaused = false
                    )
                )

                val targetDir = javaRuntimeManager.getRuntimeDir(version)
                tarGzExtractor.extract(partialFile, targetDir) { count ->
                    stateHolder.updateState(version, JavaDownloadState.Extracting(version, count))
                }

                javaRuntimeManager.refreshRuntimes()
                downloadHistoryDao.insertHistory(
                    DownloadHistoryEntity(
                        title = version.displayName,
                        category = "JAVA_RUNTIME",
                        version = "arm64-${version.major}",
                        status = "COMPLETED"
                    )
                )

                stateHolder.updateState(version, JavaDownloadState.Completed(version))
                notifyUpdate(
                    buildNotification(
                        version = version,
                        title = "${version.displayName} hazır",
                        text = "Çalışma zamanı başarıyla kuruldu.",
                        progress = 100,
                        indeterminate = false,
                        isPaused = false,
                        isFinished = true
                    )
                )
            } catch (ce: CancellationException) {
                if (pausedByUser[version] != true) {
                    stateHolder.updateState(version, JavaDownloadState.Idle)
                }
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Bilinmeyen kurulum hatası"
                stateHolder.updateState(version, JavaDownloadState.Error(version, msg))
                notifyUpdate(
                    buildNotification(
                        version = version,
                        title = "${version.displayName} hatası",
                        text = msg,
                        progress = 0,
                        indeterminate = false,
                        isPaused = false,
                        isFinished = true
                    )
                )
            } finally {
                activeJobs.remove(version)
                if (activeJobs.isEmpty() && pausedByUser.values.none { it }) {
                    stopForeground(STOP_FOREGROUND_DETACH)
                    stopSelf()
                }
            }
        }

        activeJobs[version] = job
    }

    private fun downloadFileWithResume(
        version: JavaMajorVersion,
        url: String,
        partialFile: File
    ) {
        val existingBytes = if (partialFile.exists()) partialFile.length() else 0L
        val requestBuilder = Request.Builder().url(url)
        if (existingBytes > 0L) {
            requestBuilder.header("Range", "bytes=$existingBytes-")
        }

        okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful && response.code != 416) {
                throw IllegalStateException("Sunucu HTTP ${response.code} döndürdü")
            }

            // Sunucu 416 dönerse veya 200 (Range desteklemiyor) dönerse baştan yaz
            val isPartialContent = response.code == 206 && existingBytes > 0L
            val startOffset = if (isPartialContent) existingBytes else 0L
            if (!isPartialContent && partialFile.exists()) {
                partialFile.delete()
            }

            val body = response.body ?: throw IllegalStateException("Boş yanıt gövdesi")
            val contentLength = body.contentLength()
            val totalBytes = if (contentLength > 0L) startOffset + contentLength else -1L

            var downloaded = startOffset
            var lastTickMs = System.currentTimeMillis()
            var bytesSinceTick = 0L
            var currentSpeed = 0L

            val sink = if (isPartialContent) {
                partialFile.appendingSink().buffer()
            } else {
                partialFile.sink().buffer()
            }

            sink.use { bufferedSink ->
                body.source().use { source ->
                    val chunk = okio.Buffer()
                    while (true) {
                        if (pausedByUser[version] == true) {
                            throw CancellationException("Kullanıcı tarafından duraklatıldı")
                        }
                        val read = source.read(chunk, 32 * 1024L)
                        if (read == -1L) break
                        bufferedSink.write(chunk, read)
                        downloaded += read
                        bytesSinceTick += read

                        val now = System.currentTimeMillis()
                        val elapsed = now - lastTickMs
                        if (elapsed >= 350L) {
                            currentSpeed = (bytesSinceTick * 1000L) / elapsed.coerceAtLeast(1L)
                            lastTickMs = now
                            bytesSinceTick = 0L

                            val downloadingState = JavaDownloadState.Downloading(
                                version = version,
                                downloadedBytes = downloaded,
                                totalBytes = totalBytes,
                                speedBytesPerSec = currentSpeed
                            )
                            stateHolder.updateState(version, downloadingState)
                            val pct = (downloadingState.progress * 100).toInt()
                            notifyUpdate(
                                buildNotification(
                                    version = version,
                                    title = "${version.displayName} indiriliyor",
                                    text = "${formatBytesPair(downloaded, totalBytes)} • ${formatSpeed(currentSpeed)}",
                                    progress = pct,
                                    indeterminate = totalBytes <= 0L,
                                    isPaused = false
                                )
                            )
                        }
                    }
                    bufferedSink.flush()
                }
            }
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun notifyUpdate(notification: Notification) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, notification)
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Java Runtime İndirmeleri",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Android ARM64 JRE indirme ve kurulum ilerlemesi"
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(
        version: JavaMajorVersion,
        title: String,
        text: String,
        progress: Int,
        indeterminate: Boolean,
        isPaused: Boolean,
        isFinished: Boolean = false
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(!isFinished && !isPaused)

        if (!isFinished) {
            builder.setProgress(100, progress.coerceIn(0, 100), indeterminate)

            val toggleIntent = PendingIntent.getService(
                this,
                version.major * 10 + 1,
                Intent(this, JavaDownloadService::class.java).apply {
                    action = if (isPaused) ACTION_START_OR_RESUME else ACTION_PAUSE
                    putExtra(EXTRA_JAVA_MAJOR, version.major)
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(
                0,
                if (isPaused) "Devam Et" else "Duraklat",
                toggleIntent
            )

            val cancelIntent = PendingIntent.getService(
                this,
                version.major * 10 + 2,
                Intent(this, JavaDownloadService::class.java).apply {
                    action = ACTION_CANCEL
                    putExtra(EXTRA_JAVA_MAJOR, version.major)
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(0, "İptal", cancelIntent)
        }

        return builder.build()
    }

    private fun stopSelfIfIdle() {
        if (activeJobs.isEmpty()) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun formatBytesPair(downloaded: Long, total: Long): String {
        val dlMb = downloaded / (1024f * 1024f)
        return if (total > 0L) {
            val totMb = total / (1024f * 1024f)
            String.format("%.1f / %.1f MB", dlMb, totMb)
        } else {
            String.format("%.1f MB", dlMb)
        }
    }

    private fun formatSpeed(bytesPerSec: Long): String {
        val mb = bytesPerSec / (1024f * 1024f)
        return if (mb >= 1f) {
            String.format("%.1f MB/s", mb)
        } else {
            "${(bytesPerSec / 1024L).coerceAtLeast(1L)} KB/s"
        }
    }

    companion object {
        const val CHANNEL_ID = "riven_java_downloads"
        const val NOTIFICATION_ID = 4102
        const val EXTRA_JAVA_MAJOR = "extra_java_major"

        const val ACTION_START_OR_RESUME = "com.example.action.JAVA_DOWNLOAD_START"
        const val ACTION_PAUSE = "com.example.action.JAVA_DOWNLOAD_PAUSE"
        const val ACTION_CANCEL = "com.example.action.JAVA_DOWNLOAD_CANCEL"

        fun startOrResume(context: Context, version: JavaMajorVersion) {
            val intent = Intent(context, JavaDownloadService::class.java).apply {
                action = ACTION_START_OR_RESUME
                putExtra(EXTRA_JAVA_MAJOR, version.major)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun pause(context: Context, version: JavaMajorVersion) {
            val intent = Intent(context, JavaDownloadService::class.java).apply {
                action = ACTION_PAUSE
                putExtra(EXTRA_JAVA_MAJOR, version.major)
            }
            context.startService(intent)
        }

        fun cancel(context: Context, version: JavaMajorVersion) {
            val intent = Intent(context, JavaDownloadService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_JAVA_MAJOR, version.major)
            }
            context.startService(intent)
        }
    }
}
