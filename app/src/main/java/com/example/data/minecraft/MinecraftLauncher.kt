package com.example.data.minecraft

import android.content.Context
import com.example.data.local.security.SecureTokenStorage
import com.example.data.nativebridge.PojavNativeBridge
import com.example.data.nativebridge.PojavNativeModuleStatus
import com.example.data.nativebridge.PojavRendererBackend
import com.example.data.runtime.JavaRuntimeManager
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.LauncherPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class LogStream {
    INFO,
    STDOUT,
    STDERR,
    WARN
}

data class LaunchLogLine(
    val timestamp: String,
    val stream: LogStream,
    val message: String
)

sealed interface LaunchProcessState {
    data object Idle : LaunchProcessState
    data class Preparing(val versionId: String) : LaunchProcessState
    data class Running(val versionId: String, val pid: String) : LaunchProcessState
    data class Exited(val versionId: String, val exitCode: Int) : LaunchProcessState
    data class Failed(val versionId: String, val error: String) : LaunchProcessState
}

/**
 * ProcessBuilder kullanarak JVM sürecini başlatan, PojavLauncher (GPL-3.0) native `.so`
 * çekirdeğini (GLFW, LWJGL3, OpenAL, GL4ES) yükleyen ve stdout/stderr çıktılarını
 * canlı log akışına aktaran başlatıcı motoru.
 */
@Singleton
class MinecraftLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val versionDownloader: MinecraftVersionDownloader,
    private val versionJsonParser: VersionJsonParser,
    private val javaRuntimeManager: JavaRuntimeManager,
    private val secureTokenStorage: SecureTokenStorage,
    private val pojavNativeBridge: PojavNativeBridge
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _launchState = MutableStateFlow<LaunchProcessState>(LaunchProcessState.Idle)
    val launchState: StateFlow<LaunchProcessState> = _launchState.asStateFlow()

    private val _logs = MutableStateFlow<List<LaunchLogLine>>(emptyList())
    val logs: StateFlow<List<LaunchLogLine>> = _logs.asStateFlow()

    private val _nativeStatus = MutableStateFlow(PojavNativeModuleStatus())
    val nativeStatus: StateFlow<PojavNativeModuleStatus> = _nativeStatus.asStateFlow()

    private var activeProcess: Process? = null
    private var monitorJob: Job? = null

    fun launch(
        versionId: String,
        account: Account,
        preferences: LauncherPreferences,
        serverHost: String? = null,
        serverPort: Int = 25565
    ) {
        monitorJob?.cancel()
        activeProcess?.destroyForcibly()

        monitorJob = scope.launch {
            _logs.value = emptyList()
            _launchState.value = LaunchProcessState.Preparing(versionId)
            val quickJoinSuffix = serverHost?.takeIf { it.isNotBlank() }?.let { " → $it:$serverPort" }.orEmpty()
            appendLog(LogStream.INFO, "Riven Launcher Pojav + JVM başlatma hazırlanıyor: Minecraft $versionId$quickJoinSuffix")

            try {
                val versionDir = versionDownloader.getVersionDir(versionId)
                val jsonFile = File(versionDir, "$versionId.json")
                val clientJar = File(versionDir, "$versionId.jar")
                if (!jsonFile.exists() || !clientJar.exists()) {
                    throw IllegalStateException("Sürüm dosyaları eksik. Önce Sürümler sekmesinden $versionId sürümünü indirin.")
                }

                // 1. Pojav native yolunu ve GLFW/LWJGL3/GL4ES/OpenAL köprüsünü hazırla
                val nativesDir = versionDownloader.getNativesDir(versionId)
                nativesDir.mkdirs()
                val rendererBackend = PojavRendererBackend.fromId(preferences.pojavRenderer)
                val moduleStatus = pojavNativeBridge.initializeRuntime(
                    renderer = rendererBackend,
                    versionNativesDir = nativesDir
                )
                _nativeStatus.value = moduleStatus

                appendLog(
                    LogStream.INFO,
                    "Pojav Native Köprü: bridge=${moduleStatus.bridgeLoaded} | Renderer=${rendererBackend.displayName}"
                )
                appendLog(LogStream.INFO, "Native Tanı: ${moduleStatus.diagnosticSummary}")
                if (moduleStatus.missingPojavModules.isNotEmpty()) {
                    appendLog(
                        LogStream.WARN,
                        "Eksik Pojav prebuilt .so modülleri (jniLibs altına yerleştirilmeli): ${moduleStatus.missingPojavModules.joinToString(", ")}"
                    )
                }

                // 2. Hesap accessToken çözümü (loglara yazılmaz)
                val accessToken = if (account.type == AccountType.MICROSOFT) {
                    secureTokenStorage.getTokens(account.id)?.mcAccessToken ?: "0"
                } else {
                    "0"
                }

                // 3. Version JSON ayrıştır ve classpath + oyun/JVM argümanlarını oluştur
                val activeInstanceDir = preferences.activeInstanceDir
                    ?.takeIf { it.isNotBlank() }
                    ?.let { File(it).apply { mkdirs() } }
                val effectiveGameDir = activeInstanceDir ?: versionDownloader.minecraftBaseDir
                val versionJson = versionJsonParser.parseVersionJson(jsonFile.readText())
                val spec = versionJsonParser.buildLaunchSpec(
                    versionJson = versionJson,
                    minecraftBaseDir = versionDownloader.minecraftBaseDir,
                    nativesDir = nativesDir,
                    account = account,
                    accessToken = accessToken,
                    gameDirOverride = effectiveGameDir
                )
                appendLog(
                    LogStream.INFO,
                    "Classpath hazır: ${spec.libraryPaths.size} kütüphane + client.jar | Ana sınıf: ${spec.mainClass} | GameDir: ${effectiveGameDir.name}"
                )

                // 4. JavaRuntimeManager üzerinden JVM yapılandırmasını al
                val jvmConfig = javaRuntimeManager.buildJvmLaunchConfig(
                    mcVersion = versionId,
                    allocatedRamMb = preferences.allocatedRamMb,
                    autoGcOptimization = preferences.autoGcOptimization,
                    customJvmArgs = preferences.customJvmArgs,
                    classpathEntries = spec.libraryPaths + spec.clientJarPath,
                    mainClass = spec.mainClass,
                    overrideMajorVersion = preferences.selectedJavaOverride
                )

                val pojavEnv = pojavNativeBridge.buildPojavEnvironment(
                    renderer = rendererBackend,
                    versionNativesDir = nativesDir,
                    javaHome = jvmConfig.javaHome,
                    javaLdLibraryPath = jvmConfig.ldLibraryPath
                )

                appendLog(
                    LogStream.INFO,
                    "Seçilen JVM: ${jvmConfig.javaVersion.displayName} | -Xms${jvmConfig.xmsMb}M -Xmx${jvmConfig.xmxMb}M"
                )
                appendLog(
                    LogStream.INFO,
                    "POJAV_RENDERER=${pojavEnv["POJAV_RENDERER"]} | LIBGL_ES=${pojavEnv["LIBGL_ES"] ?: "auto"}"
                )

                // 5. ProcessBuilder komutunu hazırla
                val javaBinary = File(jvmConfig.javaBinaryPath)
                if (!javaBinary.exists()) {
                    appendLog(
                        LogStream.WARN,
                        "JVM ikili dosyası bulunamadı (${javaBinary.absolutePath}). Java Ayarları üzerinden ${jvmConfig.javaVersion.displayName} kurulumu yapılmalıdır."
                    )
                    appendLog(
                        LogStream.INFO,
                        "Hazırlanan Oyun Argümanları (${spec.gameArguments.size}): ${maskSensitiveArgs(spec.gameArguments).joinToString(" ")}"
                    )
                    _launchState.value = LaunchProcessState.Failed(
                        versionId = versionId,
                        error = "${jvmConfig.javaVersion.displayName} cihazda kurulu değil."
                    )
                    return@launch
                }

                val lwjglLibraryPath = listOf(
                    context.applicationInfo?.nativeLibraryDir.orEmpty(),
                    nativesDir.absolutePath
                ).filter { it.isNotBlank() }.joinToString(File.pathSeparator)

                val quickJoinArgs = buildQuickJoinArgs(versionId, serverHost, serverPort)
                val command = buildList {
                    add(javaBinary.absolutePath)
                    add("-Xms${jvmConfig.xmsMb}M")
                    add("-Xmx${jvmConfig.xmxMb}M")
                    add("-Dorg.lwjgl.librarypath=$lwjglLibraryPath")
                    add("-Dorg.lwjgl.opengl.libname=${rendererBackend.libraryName}")
                    add("-Dglfw.android.bridge=true")
                    addAll(jvmConfig.gcFlags)
                    addAll(jvmConfig.customArgs)
                    addAll(spec.jvmArguments)
                    add("-cp")
                    add(spec.classpath)
                    add(spec.mainClass)
                    addAll(spec.gameArguments)
                    addAll(quickJoinArgs)
                }

                val processBuilder = ProcessBuilder(command).apply {
                    directory(effectiveGameDir)
                    environment().putAll(pojavEnv)
                    environment()["HOME"] = context.filesDir.absolutePath
                    environment()["TMPDIR"] = context.cacheDir.absolutePath
                }

                appendLog(LogStream.INFO, "ProcessBuilder ile Pojav + JVM süreci başlatılıyor...")
                val process = processBuilder.start()
                activeProcess = process
                val pidText = Regex("""pid=(\d+)""").find(process.toString())
                    ?.groupValues?.getOrNull(1) ?: "aktif"
                _launchState.value = LaunchProcessState.Running(versionId, pidText)
                appendLog(LogStream.INFO, "Süreç başlatıldı (PID: $pidText)")

                // stdout ve stderr akışlarını eşzamanlı olarak canlı log listesine aktar
                val stdoutJob = launch {
                    BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                        var line = reader.readLine()
                        while (line != null) {
                            appendLog(LogStream.STDOUT, line)
                            line = reader.readLine()
                        }
                    }
                }

                val stderrJob = launch {
                    BufferedReader(InputStreamReader(process.errorStream)).use { reader ->
                        var line = reader.readLine()
                        while (line != null) {
                            appendLog(LogStream.STDERR, line)
                            line = reader.readLine()
                        }
                    }
                }

                val exitCode = process.waitFor()
                stdoutJob.join()
                stderrJob.join()
                activeProcess = null

                appendLog(LogStream.INFO, "JVM süreci sonlandı (çıkış kodu: $exitCode)")
                _launchState.value = LaunchProcessState.Exited(versionId, exitCode)
            } catch (e: Exception) {
                activeProcess = null
                val errorText = e.localizedMessage ?: "Başlatma hatası"
                appendLog(LogStream.STDERR, "Başlatma hatası: $errorText")
                _launchState.value = LaunchProcessState.Failed(versionId, errorText)
            }
        }
    }

    fun stop() {
        val current = activeProcess
        if (current != null) {
            appendLog(LogStream.WARN, "Oyun süreci kullanıcı tarafından durduruluyor...")
            current.destroyForcibly()
            activeProcess = null
        }
        monitorJob?.cancel()
        val versionId = when (val st = _launchState.value) {
            is LaunchProcessState.Running -> st.versionId
            is LaunchProcessState.Preparing -> st.versionId
            else -> ""
        }
        if (versionId.isNotEmpty()) {
            _launchState.value = LaunchProcessState.Exited(versionId, -1)
        }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    private fun appendLog(stream: LogStream, message: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        _logs.update { current ->
            val next = current + LaunchLogLine(ts, stream, message)
            if (next.size > MAX_LOG_LINES) next.takeLast(MAX_LOG_LINES) else next
        }
    }

    private fun maskSensitiveArgs(args: List<String>): List<String> {
        val masked = mutableListOf<String>()
        var hideNext = false
        for (arg in args) {
            if (hideNext) {
                masked.add("***")
                hideNext = false
            } else {
                masked.add(arg)
                if (arg == "--accessToken") {
                    hideNext = true
                }
            }
        }
        return masked
    }

    fun buildQuickJoinArgs(versionId: String, serverHost: String?, serverPort: Int): List<String> {
        val host = serverHost?.trim().orEmpty()
        if (host.isEmpty()) return emptyList()
        val match = Regex("""1\.(\d+)""").find(versionId)
        val minor = match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 21
        return if (minor >= 20) {
            listOf("--quickPlayMultiplayer", "$host:$serverPort")
        } else {
            listOf("--server", host, "--port", serverPort.toString())
        }
    }

    private companion object {
        const val MAX_LOG_LINES = 800
    }
}
