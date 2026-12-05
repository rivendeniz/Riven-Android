package com.riven.amethyst.services

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import android.util.Log

/** Oyun oturumu boyunca GameActivity'ye bağlanan basit servis. */
class GameService : Service() {
    inner class LocalBinder : Binder() {
        fun getService(): GameService = this@GameService
    }

    private val binder = LocalBinder()
    @Volatile var isActive: Boolean = false
    @Volatile var currentInstance: String? = null

    override fun onBind(intent: Intent?): IBinder = binder

    fun onGameStarted(instanceName: String) {
        currentInstance = instanceName
        isActive = true
        Log.i("GameService", "Game started: $instanceName")
    }

    fun onGameStopped() {
        Log.i("GameService", "Game stopped: $currentInstance")
        currentInstance = null
        isActive = false
    }
}
