package com.example.data.performance

import android.app.ActivityManager
import android.content.Context
import android.opengl.GLES20
import android.os.Build
import android.view.WindowManager
import com.example.domain.model.DeviceHardwareInfo
import com.example.domain.model.HardwareTier
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay
import kotlin.math.roundToInt

/**
 * Cihaz donanım ve grafik kapasitesini okur:
 * - CPU çekirdek sayısı, ABI / ARM64 mimari ve SoC adı
 * - Toplam / kullanılabilir RAM (`ActivityManager.MemoryInfo`)
 * - GPU GLES sürümü ve EGL10/GLES20 offscreen pbuffer üzerinden `GL_RENDERER` / `GL_VENDOR`
 * - Android sürümü, ekran çözünürlüğü ve yenileme hızı
 */
@Singleton
class DeviceProfiler @Inject constructor(
    @ApplicationContext private val context: Context
) {

    suspend fun analyzeDevice(): DeviceHardwareInfo = withContext(Dispatchers.IO) {
        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        val primaryAbi = supportedAbis.firstOrNull().orEmpty().ifBlank { "arm64-v8a" }
        val isArm64 = supportedAbis.any { it.contains("64") }

        val socOrHardware = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN } ?: Build.HARDWARE
        } else {
            Build.HARDWARE
        }
        val deviceModel = listOf(Build.MANUFACTURER, Build.MODEL)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memoryInfo)
        val totalRamMb = (memoryInfo.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(1024)
        val availableRamMb = (memoryInfo.availMem / (1024L * 1024L)).toInt().coerceAtLeast(256)

        val glesVersion = activityManager?.deviceConfigurationInfo?.glEsVersion ?: "3.0"
        val (gpuRenderer, gpuVendor) = queryGpuRendererSafe()

        val (widthPx, heightPx, refreshHz) = queryDisplayMetrics()

        val tier = classifyHardwareTier(
            totalRamMb = totalRamMb,
            cpuCores = cpuCores,
            isArm64 = isArm64,
            gpuRenderer = gpuRenderer
        )

        DeviceHardwareInfo(
            cpuCores = cpuCores,
            primaryAbi = primaryAbi,
            supportedAbis = supportedAbis,
            isArm64 = isArm64,
            socOrHardware = socOrHardware.ifBlank { "Bilinmiyor" },
            deviceModel = deviceModel.ifBlank { "Android Cihaz" },
            totalRamMb = totalRamMb,
            availableRamMb = availableRamMb,
            glesVersion = "OpenGL ES $glesVersion",
            gpuRenderer = gpuRenderer,
            gpuVendor = gpuVendor,
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            sdkInt = Build.VERSION.SDK_INT,
            screenWidthPx = widthPx,
            screenHeightPx = heightPx,
            refreshRateHz = refreshHz,
            hardwareTier = tier
        )
    }

    fun classifyHardwareTier(
        totalRamMb: Int,
        cpuCores: Int,
        isArm64: Boolean,
        gpuRenderer: String
    ): HardwareTier {
        val highEndGpu = gpuRenderer.contains("Adreno (TM) 7", ignoreCase = true) ||
            gpuRenderer.contains("Adreno (TM) 8", ignoreCase = true) ||
            gpuRenderer.contains("Immortalis", ignoreCase = true) ||
            gpuRenderer.contains("Xclipse", ignoreCase = true)

        return when {
            !isArm64 || totalRamMb < 3600 || cpuCores <= 4 -> HardwareTier.LOW
            totalRamMb >= 10000 && cpuCores >= 8 && highEndGpu -> HardwareTier.FLAGSHIP
            totalRamMb >= 7500 && cpuCores >= 8 -> HardwareTier.HIGH
            totalRamMb >= 5500 -> HardwareTier.MID
            else -> HardwareTier.LOW
        }
    }

    private fun queryDisplayMetrics(): Triple<Int, Int, Int> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        val displayMetrics = context.resources.displayMetrics
        val (w, h) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width().coerceAtLeast(displayMetrics.widthPixels) to
                bounds.height().coerceAtLeast(displayMetrics.heightPixels)
        } else {
            displayMetrics.widthPixels to displayMetrics.heightPixels
        }

        val refresh = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                @Suppress("DEPRECATION")
                wm?.defaultDisplay?.refreshRate?.roundToInt() ?: 60
            } else {
                @Suppress("DEPRECATION")
                wm?.defaultDisplay?.refreshRate?.roundToInt() ?: 60
            }
        }.getOrDefault(60).coerceAtLeast(30)

        return Triple(w, h, refresh)
    }

    /**
     * EGL10 1x1 Pbuffer bağlamı açıp gerçek GPU `GL_RENDERER` / `GL_VENDOR` bilgisini okur.
     * Robolectric veya EGL desteklemeyen ortamlarda güvenli varsayılana düşer.
     */
    private fun queryGpuRendererSafe(): Pair<String, String> {
        return runCatching {
            val egl = EGLContext.getEGL() as? EGL10 ?: return "OpenGL ES GPU" to "Android"
            val display: EGLDisplay = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
            if (display == EGL10.EGL_NO_DISPLAY) return "OpenGL ES GPU" to "Android"
            val version = IntArray(2)
            if (!egl.eglInitialize(display, version)) return "OpenGL ES GPU" to "Android"

            val configSpec = intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, 4, // EGL_OPENGL_ES2_BIT
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_PBUFFER_BIT,
                EGL10.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfig = IntArray(1)
            if (!egl.eglChooseConfig(display, configSpec, configs, 1, numConfig) || numConfig[0] == 0) {
                egl.eglTerminate(display)
                return "OpenGL ES GPU" to "Android"
            }
            val config = configs[0]!!
            val ctxAttrs = intArrayOf(0x3098, 2, EGL10.EGL_NONE) // EGL_CONTEXT_CLIENT_VERSION = 2
            val eglContext = egl.eglCreateContext(display, config, EGL10.EGL_NO_CONTEXT, ctxAttrs)
            val surfaceAttrs = intArrayOf(EGL10.EGL_WIDTH, 1, EGL10.EGL_HEIGHT, 1, EGL10.EGL_NONE)
            val surface = egl.eglCreatePbufferSurface(display, config, surfaceAttrs)

            var renderer = "OpenGL ES GPU"
            var vendor = "Android"
            if (eglContext != EGL10.EGL_NO_CONTEXT && surface != EGL10.EGL_NO_SURFACE) {
                if (egl.eglMakeCurrent(display, surface, surface, eglContext)) {
                    renderer = GLES20.glGetString(GLES20.GL_RENDERER)?.takeIf { it.isNotBlank() } ?: renderer
                    vendor = GLES20.glGetString(GLES20.GL_VENDOR)?.takeIf { it.isNotBlank() } ?: vendor
                    egl.eglMakeCurrent(display, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT)
                }
            }
            if (surface != EGL10.EGL_NO_SURFACE) egl.eglDestroySurface(display, surface)
            if (eglContext != EGL10.EGL_NO_CONTEXT) egl.eglDestroyContext(display, eglContext)
            egl.eglTerminate(display)
            renderer to vendor
        }.getOrElse { "OpenGL ES GPU" to "Android" }
    }
}
