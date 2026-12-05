package com.riven.amethyst

object Architecture {
    fun is32BitsDevice(): Boolean {
        return System.getProperty("os.arch").contains("32") || 
               System.getProperty("sun.arch.data.model") == "32"
    }

    fun getDeviceArchitecture(): Int {
        val arch = System.getProperty("os.arch").lowercase()
        return when {
            arch.contains("aarch64") || arch.contains("arm64") -> 2 // ARM64
            arch.contains("arm") -> 1 // ARM32
            arch.contains("x86_64") -> 4 // x64
            else -> 1
        }
    }

    fun archAsStringAndroid(): String {
        val arch = System.getProperty("os.arch").lowercase()
        return when {
            arch.contains("aarch64") || arch.contains("arm64") -> "arm64-v8a"
            arch.contains("arm") -> "armeabi-v7a"
            arch.contains("x86_64") -> "x86_64"
            arch.contains("x86") -> "x86"
            else -> "armeabi-v7a"
        }
    }
}