package com.riven.amethyst

import android.content.Context
import android.util.Log

object NativeLoader {
    private var initialized = false

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            doInitialize(context)
            initialized = true
        }
    }

    private fun doInitialize(context: Context) {
        Log.i("NativeLoader", "Loading native libraries...")
        val nativeLibDir = context.applicationInfo.nativeLibraryDir
        val dataDir = context.filesDir.parent
        System.setProperty("java.library.path", "$nativeLibDir:$dataDir/lib")
        try {
            val field = Class.forName("java.lang.ClassLoader").getDeclaredField("sys_paths")
            field.isAccessible = true
            field.set(null, null)
        } catch (e: Exception) { Log.w("NativeLoader", "Could not reset sys_paths", e) }

        val libraries = listOf(
            "zstd-jni", "lwjgl", "lwjgl-glfw", "lwjgl-opengl", "lwjgl-openal", "lwjgl-vulkan",
            "lwjgl-stb", "lwjgl-nanovg", "lwjgl-sdl", "lwjgl-freetype", "lwjgl-spvc",
            "lwjgl-shaderc", "lwjgl-spng", "lwjgl-vma", "lwjgl-lwjglx", "lwjgl-tinyfd",
            "angle", "SDL3", "openal", "SimpleFPEWrapper", "MobileGlues", "spirv-cross",
            "kopper", "zink", "imgui"
        )
        libraries.forEach { lib ->
            try { System.loadLibrary(lib); Log.d("NativeLoader", "Loaded: $lib") }
            catch (e: UnsatisfiedLinkError) { Log.w("NativeLoader", "Optional lib failed: $lib") }
        }

        val arch = System.getProperty("os.arch").lowercase()
        val lwjglNatives = when {
            arch.contains("aarch64") || arch.contains("arm64") -> "lwjgl-natives-android-arm64"
            arch.contains("arm") -> "lwjgl-natives-android-arm32"
            else -> "lwjgl-natives-android-arm64"
        }
        try { System.loadLibrary(lwjglNatives); Log.i("NativeLoader", "Loaded LWJGL natives: $lwjglNatives") }
        catch (e: UnsatisfiedLinkError) { Log.w("NativeLoader", "LWJGL natives not found as library") }

        try { Class.forName("org.lwjgl.system.Configuration"); Log.i("NativeLoader", "LWJGL classes loaded") }
        catch (e: ClassNotFoundException) { Log.w("NativeLoader", "LWJGL classes not found") }
        try { Class.forName("org.libsdl.app.SDL"); Log.i("NativeLoader", "SDL class loaded") }
        catch (e: ClassNotFoundException) { Log.w("NativeLoader", "SDL class not found") }

        Log.i("NativeLoader", "Native initialization complete")
    }
}