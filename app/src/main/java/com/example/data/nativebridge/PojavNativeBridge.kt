package com.example.data.nativebridge

import android.content.Context
import android.view.Surface
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * PojavLauncher OpenGL ES 3.x -> Masaüstü OpenGL uyumluluk shim seçenekleri.
 * Sıfırdan GL köprüsü yazılmaz; PojavLauncher'ın mevcut shim kütüphaneleri seçilir.
 */
enum class PojavRendererBackend(
    val id: String,
    val displayName: String,
    val libraryName: String,
    val envVars: Map<String, String>
) {
    GL4ES(
        id = "GL4ES",
        displayName = "GL4ES (OpenGL ES 3.x)",
        libraryName = "libgl4es_114.so",
        envVars = mapOf(
            "POJAV_RENDERER" to "opengles3",
            "LIBGL_ES" to "3",
            "LIBGL_MIPMAP" to "3",
            "LIBGL_NORMALIZE" to "1",
            "ORG_LWJGL_OPENGL_LIBNAME" to "libgl4es_114.so"
        )
    ),
    ZINK(
        id = "ZINK",
        displayName = "Mesa Zink (Vulkan -> GL)",
        libraryName = "libOSMesa.so",
        envVars = mapOf(
            "POJAV_RENDERER" to "vulkan_zink",
            "MESA_LOADER_DRIVER_OVERRIDE" to "zink",
            "ORG_LWJGL_OPENGL_LIBNAME" to "libOSMesa.so"
        )
    ),
    ANGLE(
        id = "ANGLE",
        displayName = "ANGLE (ES 3.x Shim)",
        libraryName = "libGLESv2_angle.so",
        envVars = mapOf(
            "POJAV_RENDERER" to "opengles3_desktopgl_angle",
            "LIBGL_ES" to "3",
            "ORG_LWJGL_OPENGL_LIBNAME" to "libGLESv2_angle.so"
        )
    );

    companion object {
        fun fromId(id: String): PojavRendererBackend =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GL4ES
    }
}

data class PojavNativeModuleStatus(
    val bridgeLoaded: Boolean = false,
    val nativeLibDir: String = "",
    val availableModules: List<String> = emptyList(),
    val missingPojavModules: List<String> = emptyList(),
    val diagnosticSummary: String = ""
) {
    val isFullPojavCorePresent: Boolean
        get() = missingPojavModules.isEmpty()
}

/**
 * Kotlin -> C/C++ (PojavLauncher GLFW Android portu + LWJGL3 + OpenAL + GL4ES shim) JNI köprüsü.
 *
 * Eşleşen native kaynaklar:
 * - app/src/main/cpp/pojav_jni_bridge.cpp
 * - app/src/main/cpp/pojav_glfw_android.cpp
 * - app/src/main/cpp/pojav_lwjgl3_openal_shim.cpp
 */
@Singleton
class PojavNativeBridge @Inject constructor(
    @ApplicationContext private val context: Context
) {
    @Volatile
    private var isLibraryLoaded: Boolean = false

    @Volatile
    private var lastDiagnostics: String = ""

    /**
     * `libriven_pojav_bridge.so` kütüphanesini yükler ve jniLibs altında yer alan
     * PojavLauncher GPL-3.0 modüllerini (pojavexec, glfw, lwjgl_opengl, openal, gl4es) tarar.
     */
    fun initializeRuntime(
        renderer: PojavRendererBackend,
        versionNativesDir: File? = null
    ): PojavNativeModuleStatus {
        val appNativeDir = context.applicationInfo?.nativeLibraryDir.orEmpty()
        val loaded = ensureBridgeLibraryLoaded()
        val foundModules = mutableListOf<String>()
        val missingModules = mutableListOf<String>()

        val expectedModules = listOf(
            "libpojavexec.so",
            "libglfw.so",
            "liblwjgl_opengl.so",
            "libopenal.so",
            renderer.libraryName
        )

        expectedModules.forEach { moduleName ->
            val inAppDir = appNativeDir.isNotEmpty() && File(appNativeDir, moduleName).exists()
            val inVersionDir = versionNativesDir != null && File(versionNativesDir, moduleName).exists()
            if (inAppDir || inVersionDir) {
                foundModules.add(moduleName)
            } else {
                missingModules.add(moduleName)
            }
        }

        val searchDir = when {
            versionNativesDir != null && versionNativesDir.exists() &&
                expectedModules.any { File(versionNativesDir, it).exists() } -> versionNativesDir.absolutePath
            else -> appNativeDir
        }

        val summary = if (loaded) {
            runCatching {
                nativeInitRuntime(searchDir, renderer.libraryName)
            }.getOrElse { "nativeInitRuntime hatası: ${it.message}" }
        } else {
            "libriven_pojav_bridge.so bu çalışma ortamında yüklü değil (JVM/Robolectric veya NDK derlemesi bekleniyor)."
        }

        lastDiagnostics = summary
        return PojavNativeModuleStatus(
            bridgeLoaded = loaded,
            nativeLibDir = appNativeDir,
            availableModules = foundModules,
            missingPojavModules = missingModules,
            diagnosticSummary = summary
        )
    }

    fun buildPojavEnvironment(
        renderer: PojavRendererBackend,
        versionNativesDir: File,
        javaHome: String,
        javaLdLibraryPath: String
    ): Map<String, String> {
        val appNativeDir = context.applicationInfo?.nativeLibraryDir.orEmpty()
        val ldPaths = listOf(
            appNativeDir,
            versionNativesDir.absolutePath,
            javaLdLibraryPath
        ).filter { it.isNotBlank() }.distinct().joinToString(File.pathSeparator)

        return buildMap {
            put("JAVA_HOME", javaHome)
            put("LD_LIBRARY_PATH", ldPaths)
            put("POJAV_NATIVEDIR", appNativeDir.ifEmpty { versionNativesDir.absolutePath })
            put("ALSOFT_DRIVERS", "opensl")
            put("MESA_GLSL_CACHE_DIR", context.cacheDir.absolutePath)
            putAll(renderer.envVars)
        }
    }

    fun attachSurface(surface: Surface, width: Int, height: Int): Boolean {
        if (!ensureBridgeLibraryLoaded()) return false
        return runCatching {
            nativeAttachSurface(surface, width, height)
        }.getOrDefault(false)
    }

    fun resizeSurface(width: Int, height: Int) {
        if (!isLibraryLoaded) return
        runCatching { nativeResizeSurface(width, height) }
    }

    fun detachSurface() {
        if (!isLibraryLoaded) return
        runCatching { nativeDetachSurface() }
    }

    fun stepRenderLoop() {
        if (!isLibraryLoaded) return
        runCatching { nativeStepRenderLoop() }
    }

    fun sendKeyEvent(keyCode: Int, isDown: Boolean, scanCode: Int = 0, modifiers: Int = 0) {
        if (!isLibraryLoaded) return
        runCatching { nativeSendKeyEvent(keyCode, scanCode, isDown, modifiers) }
    }

    fun sendCharEvent(codePoint: Int) {
        if (!isLibraryLoaded) return
        runCatching { nativeSendCharEvent(codePoint) }
    }

    fun sendCursorPos(x: Double, y: Double) {
        if (!isLibraryLoaded) return
        runCatching { nativeSendCursorPos(x, y) }
    }

    fun sendMouseButton(button: Int, isDown: Boolean, modifiers: Int = 0) {
        if (!isLibraryLoaded) return
        runCatching { nativeSendMouseButton(button, isDown, modifiers) }
    }

    fun sendScroll(xOffset: Double, yOffset: Double) {
        if (!isLibraryLoaded) return
        runCatching { nativeSendScroll(xOffset, yOffset) }
    }

    fun setCursorGrabbed(grabbed: Boolean) {
        if (!isLibraryLoaded) return
        runCatching { nativeSetCursorGrabbed(grabbed) }
    }

    fun shutdown() {
        if (!isLibraryLoaded) return
        runCatching { nativeShutdown() }
    }

    private fun ensureBridgeLibraryLoaded(): Boolean {
        if (isLibraryLoaded) return true
        return try {
            System.loadLibrary("riven_pojav_bridge")
            isLibraryLoaded = true
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    // --- JNI Metod İmzaları (app/src/main/cpp/pojav_jni_bridge.cpp ile birebir eşleşir) ---

    private external fun nativeInitRuntime(nativeLibDir: String, rendererLibName: String): String

    private external fun nativeAttachSurface(surface: Surface, width: Int, height: Int): Boolean

    private external fun nativeResizeSurface(width: Int, height: Int)

    private external fun nativeDetachSurface()

    private external fun nativeStepRenderLoop()

    private external fun nativeSendKeyEvent(keyCode: Int, scanCode: Int, isDown: Boolean, modifiers: Int)

    private external fun nativeSendCharEvent(codePoint: Int)

    private external fun nativeSendCursorPos(x: Double, y: Double)

    private external fun nativeSendMouseButton(button: Int, isDown: Boolean, modifiers: Int)

    private external fun nativeSendScroll(xOffset: Double, yOffset: Double)

    private external fun nativeSetCursorGrabbed(grabbed: Boolean)

    private external fun nativeShutdown()
}
