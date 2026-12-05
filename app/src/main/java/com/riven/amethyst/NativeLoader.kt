package com.riven.amethyst

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File

/**
 * Loads native libraries from Amethyst/PoJavLauncher
 * Handles LWJGL, SDL, OpenAL, Vulkan, Zink, ANGLE, etc.
 */
object NativeLoader {

    private const val TAG = "NativeLoader"
    private var initialized = false

    @Volatile
    private var lwjglVersion = "3.3.3" // or "3.4.1"

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            doInitialize(context)
            initialized = true
        }
    }

    private fun doInitialize(context: Context) {
        Log.i(TAG, "Loading native libraries...")

        // Set up library search paths
        val nativeLibDir = context.applicationInfo.nativeLibraryDir
        val dataDir = context.filesDir.parent

        // Set java.library.path to include our native libs
        System.setProperty("java.library.path", "$nativeLibDir:$dataDir/lib")
        
        // Force re-linker to recognize new path
        try {
            val fieldSysPaths = Class.forName("java.lang.ClassLoader").getDeclaredField("sys_paths")
            fieldSysPaths.isAccessible = true
            fieldSysPaths.set(null, null)
        } catch (e: Exception) {
            Log.w(TAG, "Could not reset sys_paths", e)
        }

        // Load libraries in dependency order
        val libraries = listOf(
            // Core libraries
            "zstd-jni",
            "lwjgl",
            "lwjgl-glfw",
            "lwjgl-opengl",
            "lwjgl-openal",
            "lwjgl-vulkan",
            "lwjgl-stb",
            "lwjgl-nanovg",
            "lwjgl-sdl",
            "lwjgl-freetype",
            "lwjgl-spvc",
            "lwjgl-shaderc",
            "lwjgl-spng",
            "lwjgl-vma",
            "lwjgl-lwjglx",
            "lwjgl-tinyfd",
            "angle",
            "SDL3",
            "openal",
            "SimpleFPEWrapper",
            "MobileGlues",
            "spirv-cross",
            "kopper",
            "zink",
            "imgui"
        )

        for (lib in libraries) {
            try {
                System.loadLibrary(lib)
                Log.d(TAG, "Loaded: $lib")
            } catch (e: UnsatisfiedLinkError) {
                Log.w(TAG, "Failed to load $lib (may be optional): ${e.message}")
            }
        }

        // Load LWJGL natives based on architecture
        val arch = System.getProperty("os.arch").lowercase()
        val lwjglNatives = when {
            arch.contains("aarch64") || arch.contains("arm64") -> "lwjgl-natives-android-arm64"
            arch.contains("arm") -> "lwjgl-natives-android-arm32"
            arch.contains("x86_64") -> "lwjgl-natives-android-x64"
            else -> "lwjgl-natives-android-arm64"
        }

        try {
            System.loadLibrary(lwjglNatives)
            Log.i(TAG, "Loaded LWJGL natives: $lwjglNatives")
        } catch (e: UnsatisfiedLinkError) {
            Log.w(TAG, "LWJGL natives not found as library, trying direct load...")
            // Try loading from JNI libs directory
            val nativesDir = File(nativeLibDir)
            val nativeFile = nativesDir.listFiles()?.find { it.name.contains("lwjgl") && it.name.endsWith(".so") }
            nativeFile?.let {
                System.load(it.absolutePath)
                Log.i(TAG, "Loaded LWJGL from file: ${it.name}")
            }
        }

        // Initialize LWJGL
        try {
            Class.forName("org.lwjgl.system.Configuration")
            Log.i(TAG, "LWJGL Configuration class loaded")
        } catch (e: ClassNotFoundException) {
            Log.w(TAG, "LWJGL classes not found")
        }

        // Initialize SDL
        try {
            Class.forName("org.libsdl.app.SDL")
            Log.i(TAG, "SDL class loaded")
        } catch (e: ClassNotFoundException) {
            Log.w(TAG, "SDL class not found")
        }

        Log.i(TAG, "Native library initialization complete")
    }

    fun getLwjglVersion(): String = lwjglVersion

    fun setLwjglVersion(version: String) {
        lwjglVersion = version
    }
}