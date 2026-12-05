package com.riven.amethyst

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Log
import android.widget.Toast
import com.riven.amethyst.utils.FileUtils
import com.riven.amethyst.value.MinecraftAccount
import com.riven.amethyst.value.launcherprofiles.MinecraftProfile
import com.riven.amethyst.value.launcherprofiles.LauncherProfiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

object Tools {
    const val APP_NAME = "RivenAmethyst"
    const val DIR_GAME_HOME = "games/RivenAmethyst"
    const val DIR_GAME_NEW = ".minecraft"
    const val DIR_HOME_VERSION = "versions"
    const val DIR_HOME_LIBRARY = "libraries"
    const val DIR_HOME_CRASH = "crash-reports"
    const val DIR_CACHE = "cache"
    const val CTRLMAP_PATH = "controlmap"
    const val CTRLDEF_FILE = "controlmap/default.json"
    const val LAUNCHERPROFILES_RTPREFIX = "riven://"

    @Suppress("UNUSED_PARAMETER")
    fun initEarlyConstants(context: Context) {
        // Initialize early constants
    }

    fun initStorageConstants(context: Context) {
        initEarlyConstants(context)
        FileUtils.initializeDirectories(context)
    }

    fun checkStorageRoot(context: Context): Boolean {
        val externalFilesDir = context.getExternalFilesDir(null)
        return externalFilesDir != null && Environment.getExternalStorageState(externalFilesDir).equals(Environment.MEDIA_MOUNTED)
    }

    fun checkStorageInteractive(activity: Activity): Boolean {
        if (!checkStorageRoot(activity)) {
            activity.startActivity(Intent(activity, MissingStorageActivity::class.java))
            activity.finish()
            return false
        }
        return true
    }

    fun getGameDirPath(profile: MinecraftProfile): File {
        return if (profile.gameDir != null && profile.gameDir!!.isNotBlank()) {
            File(FileUtils.getBaseDir(), profile.gameDir!!)
        } else {
            File(FileUtils.getBaseDir(), "${DIR_GAME_NEW}_${profile.lastVersionId}")
        }
    }

    fun hasMods(vararg filenames: String): Boolean {
        return !getMods(*filenames).isEmpty()
    }

    fun getMods(vararg filenames: String): List<File> {
        // Implementation would search mods directory
        return emptyList()
    }

    fun getVersionInfo(versionId: String): JMinecraftVersionList.Version? {
        // Load version info from JSON
        return null
    }

    fun getVersionInfo(versionName: String, useCache: Boolean): JMinecraftVersionList.Version? {
        return getVersionInfo(versionName)
    }

    fun launchMinecraft(
        activity: Activity,
        minecraftAccount: MinecraftAccount,
        minecraftProfile: MinecraftProfile,
        versionId: String,
        versionJavaRequirement: Int
    ) {
        // This would launch Minecraft using the native engine
        Log.i(APP_NAME, "Launching Minecraft $versionId with ${minecraftAccount.username}")
        
        val intent = Intent(activity, GameActivity::class.java).apply {
            putExtra("instanceId", minecraftProfile.lastVersionId)
            putExtra("mcVersion", versionId)
            putExtra("loader", minecraftProfile.loaderType ?: "fabric")
            putExtra("ram", minecraftProfile.ram ?: 2048)
            putExtra("javaArgs", minecraftProfile.javaArgs ?: "")
            putExtra("accountType", if (minecraftAccount.isMicrosoft) "microsoft" else "offline")
            putExtra("accountUsername", minecraftAccount.username)
            putExtra("accountUuid", minecraftAccount.profileId)
            putExtra("accountAccessToken", minecraftAccount.accessToken)
            putExtra("accountXuid", minecraftAccount.xuid ?: "")
            putExtra("accountClientId", minecraftAccount.clientToken)
        }
        activity.startActivity(intent)
    }

    fun runOnUiThread(action: Runnable) {
        if (RivenApplication.getInstance() != null) {
            RivenApplication.getInstance().runOnUiThread { action.run() }
        }
    }

    fun showError(context: Context, throwable: Throwable) {
        showError(context, throwable, false)
    }

    fun showError(context: Context, throwable: Throwable, exitIfOk: Boolean) {
        showError(context, R.string.global_error, null, throwable, exitIfOk, false)
    }

    fun showError(context: Context, titleRes: Int, messageRes: Int?, throwable: Throwable, exitIfOk: Boolean, showStackTrace: Boolean) {
        val message = throwable.message ?: throwable.toString()
        Log.e(APP_NAME, "Error: $message", throwable)
        
        val builder = AlertDialog.Builder(context)
            .setTitle(titleRes)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok) { dialog, _ ->
                dialog.dismiss()
                if (exitIfOk && context is Activity) {
                    context.finish()
                }
            }
        
        if (showStackTrace) {
            builder.setNeutralButton("Stack Trace") { _, _ ->
                Toast.makeText(context, printToString(throwable), Toast.LENGTH_LONG).show()
            }
        }
        
        builder.show()
    }

    fun showErrorRemote(throwable: Throwable) {
        showErrorRemote(R.string.global_error, throwable)
    }

    fun showErrorRemote(titleRes: Int, throwable: Throwable) {
        val context = RivenApplication.getInstance()
        if (context != null) {
            showError(context, titleRes, null, throwable, false, true)
        }
    }

    fun showErrorRemote(context: Context, titleRes: Int, messageRes: Int, throwable: Throwable) {
        showError(context, titleRes, messageRes, throwable, false, true)
    }

    fun dialog(activity: Activity, title: String, message: String) {
        AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    fun dialogOnUiThread(context: Context, titleRes: Int, messageRes: Int) {
        runOnUiThread {
            AlertDialog.Builder(context)
                .setTitle(titleRes)
                .setMessage(messageRes)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    fun printToString(throwable: Throwable): String {
        return Logger.printToString(throwable)
    }

    fun isValidString(str: String?): Boolean {
        return str != null && str.isNotBlank()
    }

    fun openPath(context: Context, file: File, asDirectory: Boolean) {
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, if (asDirectory) "resource/folder" else "*/*")
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(APP_NAME, "Failed to open path", e)
        }
    }

    fun copyAssetFile(context: Context, fileName: String, output: String, overwrite: Boolean) {
        // Copy asset file
    }

    companion object {
        const val INTENT_MINECRAFT_VERSION = "intent_version"
    }
}

class MissingStorageActivity : Activity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        AlertDialog.Builder(this)
            .setTitle("Depolama Erişimi Gerekli")
            .setMessage("Riven Launcher dosyaları depolama alanına yazmak için izin gerektirir. Lütfen izin verin.")
            .setPositiveButton("Ayarları Aç") { _, _ ->
                val intent = Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
                    .setData(Uri.parse("package:$packageName"))
                startActivity(intent)
            }
            .setNegativeButton("Çıkış") { _, _ -> finish() }
            .setCancelable(false)
            .show()
    }
}

// Version list classes
object JMinecraftVersionList {
    data class Version(
        val id: String,
        val type: String,
        val assets: String? = null,
        val assetIndex: AssetIndex? = null,
        val libraries: List<Library> = emptyList(),
        val mainClass: String? = null,
        val arguments: Arguments? = null,
        val minecraftArguments: String? = null,
        val inheritsFrom: String? = null,
        val javaVersion: JavaVersion? = null,
        val logging: Logging? = null,
        val downloads: Downloads? = null
    )

    data class AssetIndex(val id: String, val url: String, val sha1: String, val size: Long, val totalSize: Long)
    data class Library(val name: String, val url: String? = null, val downloads: Downloads? = null, val natives: Map<String, String>? = null, val rules: List<Rule>? = null, val extract: Extract? = null)
    data class Downloads(val artifact: Artifact? = null, val classifiers: Map<String, Artifact>? = null)
    data class Artifact(val url: String, val sha1: String, val size: Long, val path: String? = null)
    data class Rule(val action: String, val os: Os? = null, val features: Map<String, Boolean>? = null)
    data class Os(val name: String? = null, val arch: String? = null, val version: String? = null)
    data class Extract(val exclude: List<String>? = null)
    data class Arguments(val game: List<Any>? = null, val jvm: List<Any>? = null)
    data class JavaVersion(val component: String, val majorVersion: Int)
    data class Logging(val client: LoggingClient? = null)
    data class LoggingClient(val file: LoggingFile? = null, val argument: String? = null)
    data class LoggingFile(val id: String, val sha1: String, val size: Long, val url: String)
}