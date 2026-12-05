package com.riven.amethyst.utils

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

object DownloadUtils {
    private const val TAG = "DownloadUtils"
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    data class DownloadResult(
        val success: Boolean,
        val file: File? = null,
        val error: String? = null
    )

    interface ProgressListener {
        fun onProgress(downloaded: Long, total: Long)
        fun onComplete(file: File)
        fun onError(error: String)
    }

    suspend fun downloadFile(
        context: Context,
        url: String,
        destination: File,
        listener: ProgressListener? = null
    ): DownloadResult = withContext(Dispatchers.IO) {
        try {
            destination.parentFile?.mkdirs()
            
            val request = Request.Builder().url(url).build()
            val response = client.newCall(request).execute()
            
            if (!response.isSuccessful) {
                return DownloadResult(false, error = "HTTP ${response.code}")
            }
            
            val body = response.body ?: return DownloadResult(false, error = "Empty response")
            val totalBytes = body.contentLength()
            var downloaded = 0L
            
            val inputStream = body.byteStream()
            val outputStream = FileOutputStream(destination)
            val buffer = ByteArray(8192)
            
            var read: Int
            while (inputStream.read(buffer).also { read = it } != -1) {
                outputStream.write(buffer, 0, read)
                downloaded += read
                listener?.onProgress(downloaded, totalBytes)
            }
            
            outputStream.close()
            inputStream.close()
            
            listener?.onComplete(destination)
            DownloadResult(true, destination)
            
        } catch (e: Exception) {
            Log.e(TAG, "Download failed", e)
            listener?.onError(e.message ?: "Unknown error")
            DownloadResult(false, error = e.message)
        }
    }

    suspend fun downloadToCache(context: Context, url: String, fileName: String): File? = withContext(Dispatchers.IO) {
        val cacheDir = context.cacheDir
        val file = File(cacheDir, fileName)
        val result = downloadFile(context, url, file)
        if (result.success) file else null
    }

    fun downloadAsync(context: Context, url: String, destination: File, listener: ProgressListener) {
        CoroutineScope(Dispatchers.IO).launch {
            downloadFile(context, url, destination, listener)
        }
    }
}