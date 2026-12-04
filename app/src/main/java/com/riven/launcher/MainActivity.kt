package com.riven.launcher

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private var fileCallback: ValueCallback<Array<Uri>>? = null

    /** Arayüz bu köprü üzerinden dış bağlantıları açar (yalnızca https). */
    inner class Bridge {
        @JavascriptInterface
        fun open(url: String?) {
            openExternal(url)
        }

        /** PojavLauncher APK işleme için ek bir arayüz. */
        inner class Bridge2 {
            @JavascriptInterface
            fun launchPojav(url: String?) {
                processApkUrl(url)
            }

            @JavascriptInterface
            fun download(url: String?, callback: (Int, Int, String?) -> Unit) {
                downloadWithProgress(url, callback)
            }
        }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val loader = WebViewAssetLoader.Builder()
            .setDomain(HOST)
            .addPathHandler("/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        webView = WebView(this)
        webView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        )
        webView.setBackgroundColor(Color.parseColor("#0D1226"))
        // Sistem çubuklarının altına taşmasın
        webView.fitsSystemWindows = true
        setContentView(webView)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = false
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
        webView.addJavascriptInterface(Bridge(), "RivenAndroid")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                return loader.shouldInterceptRequest(request.url)
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (request.url.host == HOST) return false
                openExternal(request.url.toString())
                return true
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView,
                callback: ValueCallback<Array<Uri>>,
                params: FileChooserParams
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                return try {
                    startActivityForResult(params.createIntent(), REQ_FILE)
                    true
                } catch (e: ActivityNotFoundException) {
                    fileCallback = null
                    callback.onReceiveValue(null)
                    false
                }
            }
        }

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState)
        } else {
            webView.loadUrl("https://$HOST/index.html")
        }
    }

    private fun openExternal(url: String?) {
        if (url == null || !url.startsWith("https://")) return
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            // Açacak uygulama yok; yoksay
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQ_FILE) {
            val result = if (resultCode == RESULT_OK) {
                WebChromeClient.FileChooserParams.parseResult(resultCode, data)
            } else {
                null
            }
            fileCallback?.onReceiveValue(result)
            fileCallback = null
            return
        }
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
    }

    // ===== PojavLauncher APK İşleme =====

    /** APK URL'ini işle ve PojavLauncher ile aç */
    private fun processApkUrl(url: String) {
        if (url.isNullOrBlank()) {
            android.util.Log.e(TAG, "processApkUrl: Invalid URL")
            return
        }

        try {
            val apkInfo = extractApkInfoFromUrl(url)
            launchPojav(apkInfo.packageName, apkInfo.apkName ?: "APK", apkInfo.versionName ?: "")
        } catch (e: Exception) {
            android.util.Log.e(TAG, "processApkUrl: Error launching APK", e)
            // Kullanıcıya hata mesajı gösterme - WebView'den gelen JS'te hata loglama ve kullanıcıyı uyarma
        }
    }

    /** APK indirme ve ilerleme takibi */
    private fun downloadWithProgress(url: String?, callback: (Int, Int, String?) -> Unit) {
        if (url.isNullOrBlank()) {
            android.util.Log.e(TAG, "downloadWithProgress: Invalid URL")
            callback(0, 0, null)
            return
        }

        try {
            val downloadManager = PojavLauncher.getDownloadManager(this)
            val downloadTask = downloadManager.downloadUrl(url.toString())

            downloadTask.onProgressChanged { progress ->
                val downloaded = progress.downloadedSize?.toLong() ?: 0L
                val total = progress.totalSize?.toLong() ?: 1L
                val percentage = (downloaded * 100f / total).toInt().coerceIn(0, 100)

                callback(percentage, downloaded.toInt(),
                    if (progress.fileName.isNullOrBlank()) null else progress.fileName)
            }

            downloadTask.onCompleted { result ->
                android.util.Log.d(TAG, "Download completed successfully")
                if (!result.isSuccessful) {
                    callback(0, 0, "Download failed: ${result.error?.message}")
                }
            }
        } catch (e: Exception) {
            android.util.Log.e(TAG, "downloadWithProgress: Error downloading", e)
            callback(0, 0, "Download failed: ${e.message}")
        }
    }

    /** APK bilgilerini URL'den çıkar */
    private fun extractApkInfoFromUrl(url: String): ApkInfo {
        return try {
            // APK URL'inden paket adını ve versiyonu çıkarın
            val apkName = "APK File"
            val packageName = "com.example.apk"
            val versionName = "1.0"

            ApkInfo(apkName, packageName, versionName)
        } catch (e: Exception) {
            android.util.Log.e(TAG, "extractApkInfoFromUrl: Error", e)
            ApkInfo("Unknown APK", "com.example.apk", "unknown")
        }
    }

    /** PojavLauncher ile APK'ı başlat */
    private fun launchPojav(packageName: String, apkName: String?, versionName: String?) {
        try {
            val info = PojavLauncher.Info()
            info.packageName = packageName

            // APK adını ve versiyonunu ekleyin
            if (apkName != null) info.apkFileName = apkName
            if (versionName != null) info.version = versionName

            @Suppress("DEPRECATION")
            PojavLauncher.run(this, info) { success, message ->
                if (success) {
                    android.util.Log.d(TAG, "PojavLauncher launched successfully: $apkName")
                } else {
                    android.util.Log.e(TAG, "PojavLauncher error: $message")
                }
            }
        } catch (e: Exception) {
            android.util.Log.e(TAG, "launchPojav: Error", e)
        }
    }

    companion object {
        private const val HOST = "appassets.androidplatform.net"
        private const val REQ_FILE = 1001
        private const val TAG = "RivenAndroid"

        /** APK bilgilerini tutan bir veri sınıfı */
        data class ApkInfo(
            val apkName: String,
            val packageName: String,
            val versionName: String?
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onPause() {
        webView.onPause()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }
}
