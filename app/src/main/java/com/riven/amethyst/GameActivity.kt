package com.riven.amethyst

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.annotation.Keep
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.riven.amethyst.customcontrols.ControlLayout
import com.riven.amethyst.customcontrols.ControlButtonMenuListener
import com.riven.amethyst.customcontrols.EditorExitable
import com.riven.amethyst.customcontrols.keyboard.TouchCharInput
import com.riven.amethyst.customcontrols.mouse.GyroControl
import com.riven.amethyst.customcontrols.mouse.HotbarView
import com.riven.amethyst.customcontrols.mouse.Touchpad
import com.riven.amethyst.lifecycle.ContextExecutor
import com.riven.amethyst.prefs.LauncherPreferences
import com.riven.amethyst.services.GameService
import com.riven.amethyst.utils.FileUtils
import com.riven.amethyst.utils.JREUtils
import com.riven.amethyst.utils.MCOptionUtils
import com.riven.amethyst.utils.TouchControllerInputView
import com.riven.amethyst.utils.TouchControllerUtils
import com.riven.amethyst.value.MinecraftAccount
import com.riven.amethyst.value.launcherprofiles.LauncherProfiles
import com.riven.amethyst.value.launcherprofiles.MinecraftProfile
import org.libsdl.app.SDL
import org.lwjgl.glfw.CallbackBridge
import java.io.File
import java.io.IOException

@SuppressLint("SetJavaScriptEnabled")
class GameActivity : AppCompatActivity(), ControlButtonMenuListener, EditorExitable, TouchControllerInputView.InputAreaRectListener {

    private val TAG = "GameActivity"
    private lateinit var minecraftGLView: MinecraftGLSurface
    private lateinit var touchpad: Touchpad
    private lateinit var controlLayout: ControlLayout
    private lateinit var touchCharInput: TouchCharInput
    private lateinit var touchControllerInputView: TouchControllerInputView
    private lateinit var hotbarView: HotbarView
    private lateinit var contentFrame: FrameLayout
    private var gyroControl: GyroControl? = null
    private var minecraftProfile: MinecraftProfile? = null
    private var instanceId: String = ""
    private var instanceName: String = ""
    private var mcVersion: String = ""
    private var loader: String = ""
    private var loaderVersion: String? = null
    private var ram: Int = 2048
    private var javaArgs: String = ""
    private var gameDirPath: String = ""
    private var repair: Boolean = false
    private var serverAddress: String? = null
    private var accountType: String = "offline"
    private var accountUsername: String = "Player"
    private var accountUuid: String = ""
    private var accountAccessToken: String = "0"
    private var accountXuid: String = ""
    private var accountClientId: String = ""
    private var gameService: GameService? = null
    private var serviceConnected = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        intent.extras?.let { extras ->
            instanceId = extras.getString("instanceId") ?: ""
            instanceName = extras.getString("instanceName") ?: "Instance"
            mcVersion = extras.getString("mcVersion") ?: "1.21.11"
            loader = extras.getString("loader") ?: "fabric"
            loaderVersion = extras.getString("loaderVersion")
            ram = extras.getInt("ram", 2048)
            javaArgs = extras.getString("javaArgs") ?: ""
            gameDirPath = extras.getString("gameDir") ?: ""
            repair = extras.getBoolean("repair", false)
            serverAddress = extras.getString("server")
            accountType = extras.getString("accountType") ?: "offline"
            accountUsername = extras.getString("accountUsername") ?: "Player"
            accountUuid = extras.getString("accountUuid") ?: ""
            accountAccessToken = extras.getString("accountAccessToken") ?: "0"
            accountXuid = extras.getString("accountXuid") ?: ""
            accountClientId = extras.getString("accountClientId") ?: ""
        }
        NativeLoader.initialize(this)
        setupMinecraftProfile()
        setContentView(R.layout.activity_game)
        bindViews()
        ContextExecutor.setActivity(this)
        val serviceIntent = Intent(this, GameService::class.java)
        bindService(serviceIntent, serviceConnection, Context.BIND_AUTO_CREATE)
        MCOptionUtils.load(gameDirPath)
        if (TouchControllerUtils.hasTouchController(File(gameDirPath)) || LauncherPreferences.PREF_FORCE_ENABLE_TOUCHCONTROLLER) {
            TouchControllerUtils.initialize(this, touchControllerInputView)
        }
        gyroControl = GyroControl(this)
        if (LauncherPreferences.PREF_USE_ALTERNATE_SURFACE) window.setBackgroundDrawable(null) else window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.BLACK))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) window.setSustainedPerformanceMode(LauncherPreferences.PREF_SUSTAINED_PERFORMANCE)
        setupControlLayout()
        minecraftGLView.setSurfaceReadyListener { runOnUiThread { startGame() } }
    }

    private fun setupMinecraftProfile() {
        val profiles = LauncherProfiles.getAllProfiles()
        minecraftProfile = profiles.find { it.lastVersionId == mcVersion } ?: MinecraftProfile().apply {
            lastVersionId = mcVersion
            javaArgs = javaArgs
            if (gameDirPath.isNotEmpty()) gameDir = gameDirPath
        }
    }

    private fun bindViews() {
        minecraftGLView = findViewById(R.id.main_game_render_view)
        touchpad = findViewById(R.id.main_touchpad)
        controlLayout = findViewById(R.id.main_control_layout)
        touchCharInput = findViewById(R.id.mainTouchCharInput)
        touchControllerInputView = findViewById(R.id.touch_controller_input)
        hotbarView = findViewById(R.id.hotbar_view)
        contentFrame = findViewById(R.id.content_frame)
        touchControllerInputView.setInputAreaRectListener(this)
    }

    private fun setupControlLayout() {
        controlLayout.setMenuListener(this)
        controlLayout.setModifiable(false)
        loadControls()
        touchCharInput.setCharacterSender(com.riven.amethyst.customcontrols.keyboard.LwjglCharSender())
    }

    private fun loadControls() {
        try {
            val controlFile = FileUtils.getControlMapFile(instanceId)
            if (controlFile.exists()) controlLayout.loadLayout(controlFile.absolutePath) else controlLayout.loadLayout(FileUtils.getControlMapFile().absolutePath)
        } catch (e: IOException) {
            Log.w(TAG, "Failed to load controls", e)
            try { controlLayout.loadLayout(FileUtils.getControlMapFile().absolutePath) } catch (e2: IOException) { Log.e(TAG, "Failed to load default controls", e2) }
        }
        controlLayout.toggleControlVisible()
    }

    private fun startGame() {
        if (LauncherPreferences.PREF_VIRTUAL_MOUSE_START) touchpad.post { touchpad.switchState() }
        touchControllerInputView.setSize(minecraftGLView.width, minecraftGLView.height)
        val minecraftAccount = createMinecraftAccount()
        val versionInfo = com.riven.amethyst.Tools.getVersionInfo(mcVersion)
        val requiredJavaVersion = versionInfo?.javaVersion?.majorVersion ?: 8
        try { com.riven.amethyst.Tools.launchMinecraft(this, minecraftAccount, minecraftProfile!!, mcVersion, requiredJavaVersion) }
        catch (e: Throwable) { Log.e(TAG, "Failed to launch Minecraft", e); showError(e) }
    }

    private fun createMinecraftAccount(): MinecraftAccount = MinecraftAccount().apply {
        username = accountUsername; accessToken = accountAccessToken
        profileId = if (accountUuid.isNotEmpty()) accountUuid else "00000000-0000-0000-0000-000000000000"
        xuid = accountXuid; clientToken = accountClientId
        isMicrosoft = (accountType == "microsoft"); selectedVersion = mcVersion
    }

    private fun showError(throwable: Throwable) {
        val msg = throwable.message ?: "Unknown error"
        runOnUiThread { AlertDialog.Builder(this@GameActivity).setTitle("Launch Error").setMessage(msg).setPositiveButton("OK") { _, _ -> finish() }.setCancelable(false).show() }
    }

    private val serviceConnection = object : android.content.ServiceConnection {
        override fun onServiceConnected(name: android.content.ComponentName?, service: android.os.IBinder?) {
            val binder = service as GameService.LocalBinder
            gameService = binder.getService()
            gameService?.isActive = true
            serviceConnected = true
            minecraftGLView.start(gameService!!.isActive, touchpad)
            gameService?.onGameStarted(instanceName)
        }
        override fun onServiceDisconnected(name: android.content.ComponentName?) { serviceConnected = false }
    }

    override fun onResume() { super.onResume(); gyroControl?.enable(); CallbackBridge.nativeSetWindowAttrib(org.lwjgl.glfw.LwjglGlfwKeycode.GLFW_FOCUSED, 1); CallbackBridge.nativeSetWindowAttrib(org.lwjgl.glfw.LwjglGlfwKeycode.GLFW_HOVERED, 1) }
    override fun onPause() { gyroControl?.disable(); if (CallbackBridge.isGrabbing()) org.lwjgl.glfw.CallbackBridge.sendKeyPress(org.lwjgl.glfw.LwjglGlfwKeycode.GLFW_KEY_ESCAPE); CallbackBridge.nativeSetWindowAttrib(org.lwjgl.glfw.LwjglGlfwKeycode.GLFW_FOCUSED, 0); CallbackBridge.nativeSetWindowAttrib(org.lwjgl.glfw.LwjglGlfwKeycode.GLFW_HOVERED, 0); super.onPause() }
    override fun onStart() { super.onStart(); CallbackBridge.nativeSetWindowAttrib(org.lwjgl.glfw.LwjglGlfwKeycode.GLFW_VISIBLE, 1) }
    override fun onStop() { CallbackBridge.nativeSetWindowAttrib(org.lwjgl.glfw.LwjglGlfwKeycode.GLFW_VISIBLE, 0); super.onStop() }
    override fun onDestroy() { super.onDestroy(); if (serviceConnected) { gameService?.onGameStopped(); unbindService(serviceConnection); serviceConnected = false }; CallbackBridge.removeGrabListener(touchpad); CallbackBridge.removeGrabListener(minecraftGLView); ContextExecutor.clearActivity() }
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) { super.onConfigurationChanged(newConfig); gyroControl?.updateOrientation(); controlLayout.requestLayout(); controlLayout.post { minecraftGLView.refreshSize(); controlLayout.refreshControlButtonPositions(); touchControllerInputView.setSize(minecraftGLView.width, minecraftGLView.height) } }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); if (hasFocus) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY; CallbackBridge.nativeSetWindowAttrib(org.lwjgl.glfw.LwjglGlfwKeycode.GLFW_FOCUSED, if (hasFocus) 1 else 0) }
    override fun dispatchKeyEvent(event: KeyEvent): Boolean { if (controlLayout.isModifiable) { if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_DOWN) { controlLayout.askToExit(this); return true } return super.dispatchKeyEvent(event) } if (!minecraftGLView.processKeyEvent(event)) { if (event.keyCode == KeyEvent.KEYCODE_BACK && !touchCharInput.isEnabled()) { if (event.action != KeyEvent.ACTION_UP) return true; org.lwjgl.glfw.CallbackBridge.sendKeyPress(org.lwjgl.glfw.LwjglGlfwKeycode.GLFW_KEY_ESCAPE); return true } } return true }
    override fun onBackPressed() { if (controlLayout.isModifiable) controlLayout.askToExit(this) else if (CallbackBridge.isGrabbing()) org.lwjgl.glfw.CallbackBridge.sendKeyPress(org.lwjgl.glfw.LwjglGlfwKeycode.GLFW_KEY_ESCAPE) else super.onBackPressed() }
    override fun onClickedMenu() { controlLayout.toggleControlVisible() }
    override fun exitEditor() { try { controlLayout.loadLayout(null as com.riven.amethyst.customcontrols.CustomControls?); controlLayout.setModifiable(false); System.gc(); loadControls() } catch (e: IOException) { Log.e(TAG, "Failed to exit editor", e) } }
    override fun updateInputAreaRect(rect: android.graphics.RectF?) { }
    companion object { @Keep @JvmStatic fun openLink(link: String) { } }
}