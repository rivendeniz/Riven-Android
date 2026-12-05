package com.riven.amethyst.utils

import android.content.Context
import java.io.File

object FileUtils {
    fun baseDir(context: Context): File =
        (context.getExternalFilesDir(null) ?: context.filesDir).also { it.mkdirs() }

    fun initializeDirectories(context: Context) {
        val base = baseDir(context)
        listOf("instances", "cache", "controlmap", "runtimes", "crash-reports").forEach {
            File(base, it).mkdirs()
        }
    }
}
