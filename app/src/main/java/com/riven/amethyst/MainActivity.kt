package com.riven.amethyst

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.File

class MainActivity : AppCompatActivity() {
    private var webView: WebView? = null
    private var localServer: LocalHttpServer? = null
    private val jsInterface = RivenJsInterface(this)
    private var token = ""
    private var isServerReady = false
    private var pendingLaunch: PendingLaunch? = null

    data class PendingLaunch(val instanceId: String, val repair: Boolean = false, val server: String? = null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        token = generateToken()
        webView = findViewById(R.id.webView)
        setupWebView()
        startLocalServer()
        handleIntent(intent)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webView?.apply {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = true
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                setSupportZoom(false)
                builtInZoomControls = false
                displayZoomControls = false
                loadWithOverviewMode = true
                useWideViewPort = true
                cacheMode = WebSettings.LOAD_DEFAULT
            }
            webChromeClient = object : WebChromeClient() {
                override fun onPermissionRequest(request: android.webkit.PermissionRequest?) {
                    request?.grant(request.resources)
                }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url?.toString() ?: return false
                    return handleUrl(url)
                }
            }
            addJavascriptInterface(jsInterface, "RivenAndroid")
        }
    }

    private fun startLocalServer() {
        localServer = LocalHttpServer(this, token) { port ->
            runOnUiThread {
                isServerReady = true
                webView?.loadUrl("http://127.0.0.1:$port/")
                pendingLaunch?.let { l ->
                    launchInstance(l.instanceId, l.repair, l.server)
                    pendingLaunch = null
                }
            }
        }
        localServer?.start()
    }

    private fun handleUrl(url: String): Boolean = when {
        url.startsWith("riven://") -> { handleDeepLink(url); true }
        url.startsWith("http://127.0.0.1:") -> false
        url.startsWith("https://") || url.startsWith("http://") -> {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) { }
            true
        }
        else -> false
    }

    private fun handleDeepLink(url: String) {
        val uri = Uri.parse(url)
        when (uri.host) {
            "launch" -> uri.getQueryParameter("instance")?.let {
                launchInstance(it, uri.getQueryParameter("repair")?.toBoolean() ?: false, uri.getQueryParameter("server"))
            }
            "auth" -> {
                val json = JSONObject()
                uri.queryParameterNames.forEach { json.put(it, uri.getQueryParameter(it)) }
                webView?.evaluateJavascript("if(window.handleAuthCallback)window.handleAuthCallback($json);", null)
            }
            "folder" -> uri.getQueryParameter("path")?.let { openFolder(it) }
            "settings" -> startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    private fun openFolder(path: String) {
        try {
            val file = File(path)
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "resource/folder")
                flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            })
        } catch (e: Exception) {
            Toast.makeText(this, "Cannot open folder", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleIntent(intent: Intent?) {
        intent?.data?.let { if (it.scheme == "riven") handleDeepLink(it.toString()) }
        intent?.getStringExtra("launch_instance")?.let { instanceId ->
            val repair = intent.getBooleanExtra("repair", false)
            val server = intent.getStringExtra("server")
            if (isServerReady) launchInstance(instanceId, repair, server)
            else pendingLaunch = PendingLaunch(instanceId, repair, server)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    fun launchInstance(instanceId: String, repair: Boolean = false, server: String? = null) {
        // Room sorguları suspend; ana thread'i kilitlememek için arka planda çalıştır.
        Thread {
            val app = RivenApplication.getInstance()
            val instance = runBlocking { app.instanceRepository.getById(instanceId) }
            if (instance == null) {
                runOnUiThread { Toast.makeText(this, "Instance not found", Toast.LENGTH_SHORT).show() }
                return@Thread
            }
            val account = runBlocking { app.accountRepository.getPrimary() }
            if (account == null) {
                runOnUiThread { Toast.makeText(this, "No account selected", Toast.LENGTH_SHORT).show() }
                return@Thread
            }
            val i = Intent(this, GameActivity::class.java).apply {
                putExtra("instanceId", instanceId)
                putExtra("instanceName", instance.name)
                putExtra("mcVersion", instance.mcVersion)
                putExtra("loader", instance.loader)
                putExtra("loaderVersion", instance.loaderVersion)
                putExtra("ram", instance.ram)
                putExtra("javaArgs", instance.javaArgs)
                putExtra("gameDir", instance.gameDir)
                putExtra("repair", repair)
                server?.let { putExtra("server", it) }
                putExtra("accountType", account.type)
                putExtra("accountUsername", account.username)
                putExtra("accountUuid", account.uuid ?: "")
                putExtra("accountAccessToken", account.accessToken ?: "0")
                putExtra("accountXuid", account.xuid ?: "")
                putExtra("accountClientId", account.clientId ?: "")
            }
            runOnUiThread { startActivity(i) }
        }.start()
    }

    private fun generateToken(): String {
        val bytes = ByteArray(24)
        java.security.SecureRandom().nextBytes(bytes)
        return android.util.Base64.encodeToString(bytes, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        val w = webView
        if (w != null && w.canGoBack()) {
            w.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        localServer?.stop()
        webView?.destroy()
        super.onDestroy()
    }

    class RivenJsInterface(private val activity: MainActivity) {
        @JavascriptInterface
        fun showToast(message: String) {
            activity.runOnUiThread { Toast.makeText(activity, message, Toast.LENGTH_SHORT).show() }
        }

        @JavascriptInterface
        fun launchInstance(instanceId: String, repair: Boolean, server: String) {
            activity.runOnUiThread { activity.launchInstance(instanceId, repair, server.ifBlank { null }) }
        }

        @JavascriptInterface
        fun openFolder(path: String) {
            activity.runOnUiThread { activity.openFolder(path) }
        }

        @JavascriptInterface
        fun openUrl(url: String) {
            activity.runOnUiThread {
                try { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) { }
            }
        }

        @JavascriptInterface
        fun getAccountInfo(): String {
            val account = runBlocking { RivenApplication.getInstance().accountRepository.getPrimary() }
                ?: return "{}"
            return JSONObject().apply {
                put("type", account.type)
                put("username", account.username)
                put("displayName", account.displayName ?: account.username)
                put("uuid", account.uuid ?: "")
                put("xuid", account.xuid ?: "")
                put("skinUrl", account.skinUrl ?: "")
                put("skinVariant", account.skinVariant ?: "classic")
                put("capeUrl", account.capeUrl ?: "")
            }.toString()
        }

        @JavascriptInterface
        fun minimizeApp() { activity.runOnUiThread { activity.moveTaskToBack(true) } }

        @JavascriptInterface
        fun closeApp() { activity.runOnUiThread { activity.finishAffinity() } }

        @JavascriptInterface
        @Suppress("DEPRECATION")
        fun vibrate(pattern: String) {
            val v = activity.getSystemService(Activity.VIBRATOR_SERVICE) as? android.os.Vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                v.vibrate(android.os.VibrationEffect.createOneShot(50, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            else v.vibrate(50)
        }
    }
}
