package com.riven.amethyst.utils

import android.content.Context
import android.os.Environment
import com.riven.amethyst.RivenApplication
import java.io.File

object FileUtils {
    const val DIR_GAME_HOME = "games/RivenAmethyst"
    const val DIR_INSTANCES = "instances"
    const val DIR_VERSIONS = "versions"
    const val DIR_LIBRARIES = "libraries"
    const val DIR_ASSETS = "assets"
    const val DIR_CACHE = "cache"
    const val DIR_CRASH_REPORTS = "crash-reports"
    const val DIR_CONTROLS = "controlmap"
    const val DIR_RUNTIMES = "runtimes"
    const val DIR_ACCOUNTS = "accounts"
    const val DIR_SKINS = "skins"

    private var baseDir: File? = null

    fun initializeDirectories(context: Context) {
        baseDir = getBaseDir(context)
        
        val dirs = listOf(
            baseDir,
            File(baseDir!!, DIR_INSTANCES),
            File(baseDir!!, DIR_VERSIONS),
            File(baseDir!!, DIR_LIBRARIES),
            File(baseDir!!, DIR_ASSETS),
            File(baseDir!!, DIR_CACHE),
            File(baseDir!!, DIR_CRASH_REPORTS),
            File(baseDir!!, DIR_CONTROLS),
            File(baseDir!!, DIR_RUNTIMES),
            File(baseDir!!, DIR_ACCOUNTS),
            File(baseDir!!, DIR_SKINS)
        )
        
        dirs.forEach { it.mkdirs() }
        
        // Create default control map if not exists
        val defaultControl = File(baseDir!!, "$DIR_CONTROLS/default.json")
        if (!defaultControl.exists()) {
            createDefaultControlMap(defaultControl)
        }
    }

    private fun getBaseDir(context: Context): File {
        return if (Build.VERSION.SDK_INT >= 29) {
            context.getExternalFilesDir(null)?.let { File(it, DIR_GAME_HOME) } 
                ?: File(context.filesDir, DIR_GAME_HOME)
        } else {
            File(Environment.getExternalStorageDirectory(), DIR_GAME_HOME)
        }
    }

    fun getBaseDir(): File = baseDir ?: RivenApplication.getInstance().let { getBaseDir(it) }.also { baseDir = it }

    fun getInstanceDir(instanceId: String): File {
        return File(getBaseDir(), "$DIR_INSTANCES/$instanceId")
    }

    fun getInstanceGameDir(instanceId: String): File {
        return File(getInstanceDir(instanceId), ".minecraft")
    }

    fun getVersionDir(version: String): File {
        return File(getBaseDir(), "$DIR_VERSIONS/$version")
    }

    fun getLibrariesDir(): File {
        return File(getBaseDir(), DIR_LIBRARIES)
    }

    fun getAssetsDir(): File {
        return File(getBaseDir(), DIR_ASSETS)
    }

    fun getCacheDir(): File {
        return File(getBaseDir(), DIR_CACHE)
    }

    fun getCrashReportsDir(): File {
        return File(getBaseDir(), DIR_CRASH_REPORTS)
    }

    fun getControlsDir(): File {
        return File(getBaseDir(), DIR_CONTROLS)
    }

    fun getRuntimesDir(): File {
        return File(getBaseDir(), DIR_RUNTIMES)
    }

    fun getAccountsDir(): File {
        return File(getBaseDir(), DIR_ACCOUNTS)
    }

    fun getSkinsDir(): File {
        return File(getBaseDir(), DIR_SKINS)
    }

    fun getControlMapFile(instanceId: String? = null): File {
        return if (instanceId != null) {
            File(getInstanceDir(instanceId), "controlmap.json")
        } else {
            File(getControlsDir(), "default.json")
        }
    }

    fun getSkinsDir(instanceId: String): File {
        return File(getInstanceDir(instanceId), "skins")
    }

    private fun createDefaultControlMap(file: File) {
        val defaultJson = """
            {
                "controls": [
                    {"name": "forward", "key": "KEY_W", "type": "keyboard"},
                    {"name": "back", "key": "KEY_S", "type": "keyboard"},
                    {"name": "left", "key": "KEY_A", "type": "keyboard"},
                    {"name": "right", "key": "KEY_D", "type": "keyboard"},
                    {"name": "jump", "key": "KEY_SPACE", "type": "keyboard"},
                    {"name": "sprint", "key": "KEY_LSHIFT", "type": "keyboard"},
                    {"name": "sneak", "key": "KEY_LCTRL", "type": "keyboard"},
                    {"name": "inventory", "key": "KEY_E", "type": "keyboard"},
                    {"name": "drop", "key": "KEY_Q", "type": "keyboard"},
                    {"name": "chat", "key": "KEY_T", "type": "keyboard"},
                    {"name": "command", "key": "KEY_SLASH", "type": "keyboard"},
                    {"name": "attack", "button": "MOUSE_LEFT", "type": "mouse"},
                    {"name": "use", "button": "MOUSE_RIGHT", "type": "mouse"},
                    {"name": "pick_block", "button": "MOUSE_MIDDLE", "type": "mouse"}
                ],
                "touch": {
                    "joystick": {"x": 0.15, "y": 0.75, "size": 0.2},
                    "buttons": [
                        {"name": "jump", "x": 0.85, "y": 0.75, "size": 0.12},
                        {"name": "attack", "x": 0.7, "y": 0.75, "size": 0.12},
                        {"name": "sneak", "x": 0.55, "y": 0.75, "size": 0.1}
                    ]
                }
            }
        """.trimIndent()
        
        file.writeText(defaultJson)
    }

    fun copyFile(source: File, dest: File, progress: ((Long, Long) -> Unit)? = null): Boolean {
        return try {
            dest.parentFile?.mkdirs()
            val input = source.inputStream()
            val output = dest.outputStream()
            val buffer = ByteArray(8192)
            var total = 0L
            val length = source.length()
            
            input.use { `in` ->
                output.use { out ->
                    while (true) {
                        val read = `in`.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        total += read
                        progress?.invoke(total, length)
                    }
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun deleteRecursively(file: File): Boolean {
        return try {
            if (file.isDirectory) {
                file.listFiles()?.forEach { deleteRecursively(it) }
            }
            file.delete()
        } catch (e: Exception) {
            false
        }
    }

    fun getDirectorySize(file: File): Long {
        if (!file.exists()) return 0
        if (file.isFile) return file.length()
        return file.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    fun formatSize(bytes: Long): String {
        return when {
            bytes >= 1024L * 1024 * 1024 -> String.format("%.2f GB", bytes / (1024.0 * 1024 * 1024))
            bytes >= 1024L * 1024 -> String.format("%.2f MB", bytes / (1024.0 * 1024))
            bytes >= 1024L -> String.format("%.2f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}