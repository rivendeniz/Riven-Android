package com.riven.amethyst

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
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
import kotlinx.coroutines.withContext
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

    data class PendingLaunch(
        val instanceId: String,
        val repair: Boolean = false,
        val server: String? = null
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        // Generate auth token for local server
        token = generateToken()
        
        // Initialize WebView
        webView = findViewById(R.id.webView)
        setupWebView()
        
        // Start local HTTP server
        startLocalServer()
        
        // Handle intent for deep links (launch instance, auth callback, etc.)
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
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    // Update progress bar if needed
                }
                
                override fun onPermissionRequest(request: android.webkit.PermissionRequest?) {
                    request?.grant(request.resources)
                }
            }
            
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url.toString() ?: return false
                    return handleUrl(url)
                }
                
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (url?.startsWith("http://127.0.0.1:") == true) {
                        injectToken()
                    }
                }
                
                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
                    Log.e(TAG, "WebView error: ${error?.description}")
                }
            }
            
            // Add JavaScript interface for native communication
            addJavascriptInterface(jsInterface, "RivenAndroid")
            
            // Load local server URL
            loadUrl("http://127.0.0.1:0/") // Port will be replaced
        }
    }

    private fun startLocalServer() {
        localServer = LocalHttpServer(this, token) { port ->
            runOnUiThread {
                isServerReady = true
                webView?.loadUrl("http://127.0.0.1:$port/")
                
                // Execute pending launch if any
                pendingLaunch?.let { launch ->
                    launchInstance(launch.instanceId, launch.repair, launch.server)
                    pendingLaunch = null
                }
            }
        }
        localServer?.start()
    }

    private fun injectToken() {
        webView?.evaluateJavascript("""
            (function() {
                var meta = document.querySelector('meta[name="riven-token"]');
                if (meta) meta.content = "$token";
            })();
        """.trimIndent(), null)
    }

    private fun handleUrl(url: String): Boolean {
        when {
            url.startsWith("riven://") -> {
                handleDeepLink(url)
                true
            }
            url.startsWith("https://") || url.startsWith("http://") -> {
                if (!url.startsWith("http://127.0.0.1:") && !url.startsWith("https://127.0.0.1:")) {
                    // Open external links in browser
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    startActivity(intent)
                    true
                } else {
                    false
                }
            }
            url.startsWith("file://") -> {
                // Allow local file access
                false
            }
            else -> false
        }
    }

    private fun handleDeepLink(url: String) {
        val uri = Uri.parse(url)
        val action = uri.host
        val params = uri.queryParameterNames.associateWith { uri.getQueryParameter(it) }
        
        when (action) {
            "launch" -> {
                val instanceId = params["instance"] ?: return
                val repair = params["repair"]?.toBoolean() ?: false
                val server = params["server"]
                launchInstance(instanceId, repair, server)
            }
            "auth" -> {
                // Handle Microsoft auth callback
                handleAuthCallback(params)
            }
            "folder" -> {
                val path = params["path"] ?: return
                openFolder(path)
            }
            "settings" -> {
                startActivity(Intent(this, SettingsActivity::class.java))
            }
        }
    }

    private fun handleAuthCallback(params: Map<String, String>) {
        // Forward to WebView for processing
        webView?.evaluateJavascript("""
            if (window.handleAuthCallback) {
                window.handleAuthCallback(${JsonObject(params.mapValues { (k, v) -> k to JsonPrimitive(v) }.toJson())});
            }
        """.trimIndent(), null)
    }

    private fun openFolder(path: String) {
        val file = File(path)
        val uri = androidx.core.content.FileProvider.getUriForFile(
            this, "${packageName}.fileprovider", file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "resource/folder")
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Cannot open folder", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleIntent(intent: Intent?) {
        intent?.data?.let { uri ->
            if (uri.scheme == "riven") {
                handleDeepLink(uri.toString())
            }
        }
        
        // Check for launch from notification or widget
        intent?.getStringExtra("launch_instance")?.let { instanceId ->
            val repair = intent.getBooleanExtra("repair", false)
            val server = intent.getStringExtra("server")
            if (isServerReady) {
                launchInstance(instanceId, repair, server)
            } else {
                pendingLaunch = PendingLaunch(instanceId, repair, server)
            }
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    fun launchInstance(instanceId: String, repair: Boolean = false, server: String? = null) {
        // Check if instance exists
        val instance = RivenApplication.getInstance().instanceRepository.getById(instanceId)
        if (instance == null) {
            runOnUiThread { Toast.makeText(this, "Instance not found", Toast.LENGTH_SHORT).show() }
            return
        }
        
        // Get selected account
        val account = RivenApplication.getInstance().accountRepository.getPrimary()
            ?: runOnUiThread { 
                Toast.makeText(this, "No account selected", Toast.LENGTH_SHORT).show()
                return@launchInstance 
            }
        
        // Start GameActivity
        val intent = Intent(this, GameActivity::class.java).apply {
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
            
            // Account info
            putExtra("accountType", account.type)
            putExtra("accountUsername", account.username)
            putExtra("accountUuid", account.uuid ?: "")
            putExtra("accountAccessToken", account.accessToken ?: "0")
            putExtra("accountXuid", account.xuid ?: "")
            putExtra("accountClientId", account.clientId ?: "")
        }
        
        startActivity(intent)
    }

    private fun generateToken(): String {
        val bytes = ByteArray(24)
        java.security.SecureRandom().nextBytes(bytes)
        return android.util.Base64.encodeToString(bytes, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)
    }

    override fun onBackPressed() {
        webView?.let { wv ->
            if (wv.canGoBack()) {
                wv.goBack()
            } else {
                super.onBackPressed()
            }
        } ?: super.onBackPressed()
    }

    override fun onDestroy() {
        localServer?.stop()
        webView?.destroy()
        super.onDestroy()
    }

    companion object {
        const val REQUEST_PERMISSIONS = 1001
    }
}

// JavaScript Interface for WebView <-> Native communication
class RivenJsInterface(private val activity: MainActivity) {

    @JavascriptInterface
    @Suppress("UNUSED_PARAMETER")
    fun showToast(message: String) {
        activity.runOnUiThread { Toast.makeText(activity, message, Toast.LENGTH_SHORT).show() }
    }

    @JavascriptInterface
    @Suppress("UNUSED_PARAMETER")
    fun launchInstance(instanceId: String, repair: Boolean, server: String) {
        activity.runOnUiThread { activity.launchInstance(instanceId, repair, server) }
    }

    @JavascriptInterface
    @Suppress("UNUSED_PARAMETER")
    fun openFolder(path: String) {
        activity.runOnUiThread { activity.openFolder(path) }
    }

    @JavascriptInterface
    @Suppress("UNUSED_PARAMETER")
    fun openUrl(url: String) {
        activity.runOnUiThread {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            activity.startActivity(intent)
        }
    }

    @JavascriptInterface
    @Suppress("UNUSED_PARAMETER")
    fun getAccountInfo(): String {
        val account = RivenApplication.getInstance().accountRepository.getPrimary()
        return account?.let { accountToJson(it) } ?: "{}"
    }

    @JavascriptInterface
    @Suppress("UNUSED_PARAMETER")
    fun getInstances(): String {
        // This is synchronous - in practice we'd use a callback
        // For now return empty, WebView will fetch via API
        return "[]"
    }

    @JavascriptInterface
    @Suppress("UNUSED_PARAMETER")
    fun minimizeApp() {
        activity.moveTaskToBack(true)
    }

    @JavascriptInterface
    @Suppress("UNUSED_PARAMETER")
    fun closeApp() {
        activity.finishAffinity()
    }

    @JavascriptInterface
    @Suppress("UNUSED_PARAMETER")
    fun vibrate(pattern: String) {
        // Parse pattern and vibrate
        val vibrator = activity.getSystemService(Activity.VIBRATOR_SERVICE) as android.os.Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = android.os.VibrationEffect.createOneShot(50, android.os.VibrationEffect.DEFAULT_AMPLITUDE)
            vibrator.vibrate(effect)
        } else {
            vibrator.vibrate(50)
        }
    }

    private fun accountToJson(account: AccountEntity): String {
        return JsonObject(mapOf(
            "type" to JsonPrimitive(account.type),
            "username" to JsonPrimitive(account.username),
            "displayName" to JsonPrimitive(account.displayName ?: account.username),
            "uuid" to JsonPrimitive(account.uuid ?: ""),
            "xuid" to JsonPrimitive(account.xuid ?: ""),
            "skinUrl" to JsonPrimitive(account.skinUrl ?: ""),
            "skinVariant" to JsonPrimitive(account.skinVariant ?: "classic"),
            "capeUrl" to JsonPrimitive(account.capeUrl ?: "")
        )).toString()
    }
}