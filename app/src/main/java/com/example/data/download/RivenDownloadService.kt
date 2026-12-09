package com.example.data.download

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
import com.example.domain.model.DownloadFormatters
import com.example.domain.model.DownloadTaskStatus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Android 14+ `FOREGROUND_SERVICE_TYPE_DATA_SYNC` uyumlu genel indirme kuyruğu servisi.
 * Aktif tüm paralel indirmelerin toplam ilerlemesini ve hızını bildirim çubuğunda gösterir.
 */
@AndroidEntryPoint
class RivenDownloadService : Service() {

    @Inject lateinit var engine: DownloadManagerEngine

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var observerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE_ALL -> {
                engine.pauseAllActive()
                stopForeground(STOP_FOREGROUND_DETACH)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START_QUEUE -> {
                val allowCellular = intent.getBooleanExtra(EXTRA_ALLOW_CELLULAR, false)
                startForegroundCompat(
                    buildNotification(
                        title = "Riven İndirme Yöneticisi",
                        text = "İndirme kuyruğu hazırlanıyor...",
                        progress = 0,
                        indeterminate = true
                    )
                )
                engine.processQueue(ignoreWifiOnlyOnce = allowCellular)
                observeQueueUpdates()
            }
        }
        return START_NOT_STICKY
    }

    private fun observeQueueUpdates() {
        if (observerJob?.isActive == true) return
        observerJob = serviceScope.launch {
            engine.tasksFlow.collectLatest { tasks ->
                val active = tasks.filter {
                    it.status == DownloadTaskStatus.DOWNLOADING || it.status == DownloadTaskStatus.QUEUED
                }
                if (active.isEmpty() && !engine.hasRunningOrQueued()) {
                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(
                        NOTIFICATION_ID,
                        buildNotification(
                            title = "Riven İndirmeleri",
                            text = "Kuyruktaki tüm indirmeler tamamlandı.",
                            progress = 100,
                            indeterminate = false,
                            ongoing = false
                        )
                    )
                    stopForeground(STOP_FOREGROUND_DETACH)
                    stopSelf()
                    return@collectLatest
                }

                val totalSpeed = active.sumOf { it.speedBytesPerSec }
                val totalBytes = active.sumOf { it.totalBytes.coerceAtLeast(0L) }
                val downloadedBytes = active.sumOf { it.downloadedBytes.coerceAtLeast(0L) }
                val pct = if (totalBytes > 0L) ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(
                    NOTIFICATION_ID,
                    buildNotification(
                        title = "${active.size} aktif indirme (%$pct)",
                        text = "Toplam Hız: ${DownloadFormatters.formatSpeed(totalSpeed)}",
                        progress = pct,
                        indeterminate = totalBytes <= 0L,
                        ongoing = true
                    )
                )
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

    private fun ensureChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Genel İndirme Kuyruğu",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Paralel dosya indirmeleri, hız ve ETA bildirimi"
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(
        title: String,
        text: String,
        progress: Int,
        indeterminate: Boolean,
        ongoing: Boolean = true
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
            .setOngoing(ongoing)

        if (ongoing) {
            builder.setProgress(100, progress, indeterminate)
            val pauseAllIntent = PendingIntent.getService(
                this,
                77,
                Intent(this, RivenDownloadService::class.java).apply { action = ACTION_PAUSE_ALL },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(0, "Tümünü Duraklat", pauseAllIntent)
        }
        return builder.build()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "riven_general_downloads"
        const val NOTIFICATION_ID = 4208
        const val ACTION_START_QUEUE = "com.example.action.GENERAL_DOWNLOAD_START"
        const val ACTION_PAUSE_ALL = "com.example.action.GENERAL_DOWNLOAD_PAUSE_ALL"
        const val EXTRA_ALLOW_CELLULAR = "extra_allow_cellular"

        fun startQueue(context: Context, allowCellular: Boolean = false) {
            val intent = Intent(context, RivenDownloadService::class.java).apply {
                action = ACTION_START_QUEUE
                putExtra(EXTRA_ALLOW_CELLULAR, allowCellular)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
