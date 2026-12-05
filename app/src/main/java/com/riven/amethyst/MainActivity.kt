package com.riven.amethyst

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.riven.amethyst.data.entity.AccountEntity
import com.riven.amethyst.data.entity.InstanceEntity
import com.riven.amethyst.services.GameService
import com.riven.amethyst.utils.FileUtils
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private var webView: WebView? = null
    private var localServer: LocalHttpServer? = null
    private val TAG = "MainActivity"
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

    private fun setupWebView() {
        webView?.apply {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = true
                allowContentAccess = true
                allowFileAccessFromFileURLs = true
                allowUniversalAccessFromFileURLs = true
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                loadWithOverviewMode = true
                useWideViewPort = true
                cacheMode = WebSettings.LOAD_DEFAULT
                setAppCacheEnabled(true)
                appCachePath = cacheDir.absolutePath
            }
            webChromeClient = object : WebChromeClient() {
                override fun onPermissionRequest(request: android.webkit.PermissionRequest?) { request?.grant(request.resources) }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url.toString() ?: return false
                    return handleUrl(url)
                }
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (url?.startsWith("http://127.0.0.1:") == true) injectToken()
                }
            }
            addJavascriptInterface(jsInterface, "RivenAndroid")
            loadUrl("http://127.0.0.1:0/")
        }
    }

    private fun startLocalServer() {
        localServer = LocalHttpServer(this, token) { port ->
            runOnUiThread {
                isServerReady = true
                webView?.loadUrl("http://127.0.0.1:$port/")
                pendingLaunch?.let { launch -> launchInstance(launch.instanceId, launch.repair, launch.server); pendingLaunch = null }
            }
        }
        localServer?.start()
    }

    private fun injectToken() {
        webView?.evaluateJavascript("""(function(){var m=document.querySelector('meta[name="riven-token"]');if(m)m.content="$token";})()""".trimIndent(), null)
    }

    private fun handleUrl(url: String): Boolean = when {
        url.startsWith("riven://") -> { handleDeepLink(url); true }
        url.startsWith("https://") || url.startsWith("http://") -> {
            if (!url.startsWith("http://127.0.0.1:") && !url.startsWith("https://127.0.0.1:")) {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))); true
            } else false
        }
        url.startsWith("file://") -> false
        else -> false
    }

    private fun handleDeepLink(url: String) {
        val uri = Uri.parse(url)
        val action = uri.host
        val params = uri.queryParameterNames.associateWith { uri.getQueryParameter(it) }
        when (action) {
            "launch" -> params["instance"]?.let { launchInstance(it, params["repair"]?.toBoolean() ?: false, params["server"]) }
            "auth" -> webView?.evaluateJavascript("""if(window.handleAuthCallback)window.handleAuthCallback(${JsonObject(params.mapValues { (k, v) -> k to JsonPrimitive(v) }.toJson())});""".trimIndent(), null)
            "folder" -> params["path"]?.let { openFolder(it) }
            "settings" -> startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    private fun openFolder(path: String) {
        val file = java.io.File(path)
        val uri = androidx.core.content.FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
        try { startActivity(Intent(Intent.ACTION_VIEW).apply { setDataAndType(uri, "resource/folder"); flags = Intent.FLAG_GRANT_READ_URI_PERMISSION }) }
        catch (e: Exception) { Toast.makeText(this, "Cannot open folder", Toast.LENGTH_SHORT).show() }
    }

    private fun handleIntent(intent: Intent?) {
        intent?.data?.let { if (it.scheme == "riven") handleDeepLink(it.toString()) }
        intent?.getStringExtra("launch_instance")?.let { instanceId ->
            val repair = intent.getBooleanExtra("repair", false)
            val server = intent.getStringExtra("server")
            if (isServerReady) launchInstance(instanceId, repair, server) else pendingLaunch = PendingLaunch(instanceId, repair, server)
        }
    }

    override fun onNewIntent(intent: Intent?) { super.onNewIntent(intent); setIntent(intent); handleIntent(intent) }

    fun launchInstance(instanceId: String, repair: Boolean = false, server: String? = null) {
        val instance = RivenApplication.getInstance().instanceRepository.getById(instanceId)
            ?: run { runOnUiThread { Toast.makeText(this, "Instance not found", Toast.LENGTH_SHORT).show() }; return }
        val account = RivenApplication.getInstance().accountRepository.getPrimary()
            ?: run { runOnUiThread { Toast.makeText(this, "No account selected", Toast.LENGTH_SHORT).show() }; return }
        val intent = Intent(this, GameActivity::class.java).apply {
            putExtra("instanceId", instanceId); putExtra("instanceName", instance.name)
            putExtra("mcVersion", instance.mcVersion); putExtra("loader", instance.loader)
            putExtra("loaderVersion", instance.loaderVersion); putExtra("ram", instance.ram)
            putExtra("javaArgs", instance.javaArgs); putExtra("gameDir", instance.gameDir)
            putExtra("repair", repair); server?.let { putExtra("server", it) }
            putExtra("accountType", account.type); putExtra("accountUsername", account.username)
            putExtra("accountUuid", account.uuid ?: ""); putExtra("accountAccessToken", account.accessToken ?: "0")
            putExtra("accountXuid", account.xuid ?: ""); putExtra("accountClientId", account.clientId ?: "")
        }
        startActivity(intent)
    }

    private fun generateToken(): String {
        val bytes = ByteArray(24); java.security.SecureRandom().nextBytes(bytes)
        return android.util.Base64.encodeToString(bytes, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)
    }

    override fun onBackPressed() { webView?.let { if (it.canGoBack()) it.goBack() else super.onBackPressed() } ?: super.onBackPressed() }
    override fun onDestroy() { localServer?.stop(); webView?.destroy(); super.onDestroy() }

    class RivenJsInterface(private val activity: MainActivity) {
        @JavascriptInterface @Suppress("UNUSED_PARAMETER") fun showToast(message: String) { activity.runOnUiThread { Toast.makeText(activity, message, Toast.LENGTH_SHORT).show() } }
        @JavascriptInterface @Suppress("UNUSED_PARAMETER") fun launchInstance(instanceId: String, repair: Boolean, server: String) { activity.runOnUiThread { activity.launchInstance(instanceId, repair, server) } }
        @JavascriptInterface @Suppress("UNUSED_PARAMETER") fun openFolder(path: String) { activity.runOnUiThread { activity.openFolder(path) } }
        @JavascriptInterface @Suppress("UNUSED_PARAMETER") fun openUrl(url: String) { activity.runOnUiThread { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
        @JavascriptInterface @Suppress("UNUSED_PARAMETER") fun getAccountInfo(): String {
            val account = RivenApplication.getInstance().accountRepository.getPrimary()
            return account?.let { JsonObject(mapOf("type" to JsonPrimitive(it.type), "username" to JsonPrimitive(it.username), "displayName" to JsonPrimitive(it.displayName ?: it.username), "uuid" to JsonPrimitive(it.uuid ?: ""), "xuid" to JsonPrimitive(it.xuid ?: ""), "skinUrl" to JsonPrimitive(it.skinUrl ?: ""), "skinVariant" to JsonPrimitive(it.skinVariant ?: "classic"), "capeUrl" to JsonPrimitive(it.capeUrl ?: ""))).toString() } ?: "{}"
        }
        @JavascriptInterface @Suppress("UNUSED_PARAMETER") fun minimizeApp() { activity.moveTaskToBack(true) }
        @JavascriptInterface @Suppress("UNUSED_PARAMETER") fun closeApp() { activity.finishAffinity() }
        @JavascriptInterface @Suppress("UNUSED_PARAMETER") fun vibrate(pattern: String) {
            val v = activity.getSystemService(Activity.VIBRATOR_SERVICE) as android.os.Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) v.vibrate(android.os.VibrationEffect.createOneShot(50, android.os.VibrationEffect.DEFAULT_AMPLITUDE)) else v.vibrate(50)
        }
    }
}