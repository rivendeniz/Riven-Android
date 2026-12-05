package com.riven.amethyst.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.riven.amethyst.MainActivity
import com.riven.amethyst.R
import com.riven.amethyst.utils.FileUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

class GameService : Service() {

    private val TAG = "GameService"
    private var notificationManager: NotificationManager? = null
    private val binder = LocalBinder()
    private val scope = CoroutineScope(Dispatchers.IO)
    var isActive = false

    inner class LocalBinder : Binder() {
        fun getService(): GameService = this@GameService
    }

    companion object {
        const val NOTIFICATION_ID = 1001
        const val CHANNEL_ID = "game_service_channel"
        private var started = false

        fun startIfNeeded(context: Context) {
            if (!started) {
                val intent = Intent(context, GameService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                started = true
            }
        }

        fun stopIfNeeded(context: Context) {
            if (started) {
                context.stopService(Intent(context, GameService::class.java))
                started = false
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "GameService created")
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.i(TAG, "GameService started")
        
        // Start foreground with notification
        val notification = buildNotification()
        startForeground(NOTIFICATION_ID, notification)
        
        isActive = true
        
        // Initialize game directories
        scope.launch {
            FileUtils.initializeDirectories(this@GameService)
        }
        
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder {
        return binder
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.i(TAG, "GameService destroyed")
        isActive = false
        scope.cancel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Riven Game Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background service for Minecraft instance management"
                setShowBadge(false)
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Riven Launcher")
            .setContentText("Ready to launch Minecraft")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    // Called from GameActivity when game starts/stops
    fun onGameStarted(instanceId: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Riven Launcher")
            .setContentText("Playing: $instanceId")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        notificationManager?.notify(NOTIFICATION_ID, notification)
    }

    fun onGameStopped() {
        val notification = buildNotification()
        notificationManager?.notify(NOTIFICATION_ID, notification)
    }
}