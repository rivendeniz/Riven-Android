package com.riven.amethyst

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.riven.amethyst.services.GameService

/**
 * Oyun ekranı. Gerçek Minecraft çalışma zamanı (Pojav/Amethyst: LWJGL, JRE, MinecraftGLSurface...)
 * bu repoda henüz yok; bu sınıf şimdilik başlatma bilgilerini gösterir ve servise bağlanır.
 * Çalışma zamanı eklendiğinde startGame() içine bağlanacak.
 */
class GameActivity : AppCompatActivity() {

    private var gameService: GameService? = null
    private var serviceBound = false
    private var instanceName = "Instance"

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as? GameService.LocalBinder ?: return
            gameService = binder.getService().also { it.onGameStarted(instanceName) }
            serviceBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            serviceBound = false
            gameService = null
        }
    }

    @SuppressLint("SetTextI18n")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_game)

        val ex = intent.extras
        instanceName = ex?.getString("instanceName") ?: "Instance"
        val mcVersion = ex?.getString("mcVersion") ?: "?"
        val loader = ex?.getString("loader") ?: "vanilla"
        val ram = ex?.getInt("ram", 2048) ?: 2048
        val user = ex?.getString("accountUsername") ?: "Player"

        findViewById<TextView>(R.id.game_status).text =
            "$instanceName\nMinecraft $mcVersion · $loader · ${ram}MB\n$user\n\n" +
                "Native Minecraft runtime is not bundled yet."

        bindService(Intent(this, GameService::class.java), serviceConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            val c = WindowInsetsControllerCompat(window, window.decorView as View)
            c.hide(WindowInsetsCompat.Type.systemBars())
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onDestroy() {
        if (serviceBound) {
            gameService?.onGameStopped()
            unbindService(serviceConnection)
            serviceBound = false
        }
        super.onDestroy()
    }
}
