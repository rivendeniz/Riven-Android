package com.riven.amethyst.services

import android.app.Service
import android.content.Intent
import android.os.IBinder

/** İndirme işleri için yer tutucu servis (manifest'te tanımlı). */
class DownloadService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        stopSelf(startId)
        return START_NOT_STICKY
    }
}
