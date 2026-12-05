package com.riven.amethyst.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.riven.amethyst.MainActivity
import com.riven.amethyst.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class DownloadService : Service() {

    private val TAG = "DownloadService"
    private var notificationManager: NotificationManager? = null
    private val scope = CoroutineScope(Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "DownloadService created")
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.let {
            val url = it.getStringExtra("url") ?: return START_NOT_STICKY
            val fileName = it.getStringExtra("fileName") ?: "download"
            val destination = it.getStringExtra("destination") ?: getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.absolutePath ?: filesDir.absolutePath
            val title = it.getStringExtra("title") ?: "Downloading..."
            val notificationId = it.getIntExtra("notificationId", 2000)
            
            scope.launch {
                downloadFile(url, fileName, destination, title, notificationId)
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        client.dispatcher().executorService.shutdown()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                "download_channel",
                "Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "File downloads for Minecraft instances"
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private suspend fun downloadFile(
        url: String,
        fileName: String,
        destination: String,
        title: String,
        notificationId: Int
    ) {
        val request = Request.Builder().url(url).build()
        
        try {
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                showError(notificationId, "Download failed: HTTP ${response.code}")
                return
            }

            val totalBytes = response.body?.contentLength() ?: -1
            val file = File(destination, fileName).apply {
                parentFile?.mkdirs()
            }
            
            val body = response.body?.byteStream() ?: return
            val output = FileOutputStream(file)
            val buffer = ByteArray(8192)
            var downloaded = 0L
            var lastUpdate = 0L
            
            body.use { input ->
                output.use { out ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        downloaded += read
                        
                        // Update notification every 500ms
                        val now = System.currentTimeMillis()
                        if (now - lastUpdate > 500 || downloaded == totalBytes) {
                            lastUpdate = now
                            updateProgress(notificationId, title, fileName, downloaded, totalBytes)
                        }
                    }
                }
            }
            
            // Verify download
            if (totalBytes > 0 && file.length() != totalBytes) {
                showError(notificationId, "Download incomplete: ${file.length()}/$totalBytes")
                file.delete()
                return
            }
            
            showComplete(notificationId, title, fileName, file.absolutePath)
            
            // Broadcast completion
            val intent = Intent("com.riven.amethyst.DOWNLOAD_COMPLETE").apply {
                putExtra("filePath", file.absolutePath)
                putExtra("url", url)
            }
            sendBroadcast(intent)
            
        } catch (e: Exception) {
            Log.e(TAG, "Download error", e)
            showError(notificationId, "Download failed: ${e.message}")
        }
    }

    private fun updateProgress(id: Int, title: String, fileName: String, downloaded: Long, total: Long) {
        val progress = if (total > 0) (downloaded * 100 / total).toInt() else 0
        val downloadedMb = downloaded / 1024 / 1024
        val totalMb = total / 1024 / 1024
        
        val notification = NotificationCompat.Builder(this, "download_channel")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText("$fileName: ${downloadedMb}MB / ${if (total > 0) totalMb.toString() else "?"}MB")
            .setProgress(if (total > 0) 100 else 0, progress, total <= 0)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        
        notificationManager?.notify(id, notification)
    }

    private fun showComplete(id: Int, title: String, fileName: String, path: String) {
        val notification = NotificationCompat.Builder(this, "download_channel")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText("$fileName - Completed")
            .setProgress(0, 0, false)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        
        notificationManager?.notify(id, notification)
    }

    private fun showError(id: Int, title: String, message: String) {
        val notification = NotificationCompat.Builder(this, "download_channel")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setProgress(0, 0, false)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        
        notificationManager?.notify(id, notification)
    }

    companion object {
        fun startDownload(
            context: Context,
            url: String,
            fileName: String,
            destination: String? = null,
            title: String? = null,
            notificationId: Int = 2000
        ) {
            val intent = Intent(context, DownloadService::class.java).apply {
                putExtra("url", url)
                putExtra("fileName", fileName)
                destination?.let { putExtra("destination", it) }
                title?.let { putExtra("title", it) }
                putExtra("notificationId", notificationId)
            }
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}