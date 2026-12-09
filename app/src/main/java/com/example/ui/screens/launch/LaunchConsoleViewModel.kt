package com.example.ui.screens.launch

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.data.minecraft.LaunchLogLine
import com.example.data.minecraft.LaunchProcessState
import com.example.data.minecraft.MinecraftLauncher
import com.example.data.runtime.JavaRuntimeManager
import com.example.data.tools.CrashDiagnosis
import com.example.data.tools.CrashLogAnalyzer
import com.example.domain.model.Account
import com.example.domain.model.JavaMajorVersion
import com.example.domain.model.LauncherPreferences
import com.example.domain.repository.AccountRepository
import com.example.ui.navigation.LaunchConsoleRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class LaunchConsoleUiState(
    val versionId: String = "",
    val serverHost: String? = null,
    val serverPort: Int = 25565,
    val activeAccount: Account? = null,
    val preferences: LauncherPreferences = LauncherPreferences(),
    val requiredJava: JavaMajorVersion = JavaMajorVersion.JAVA_21,
    val launchState: LaunchProcessState = LaunchProcessState.Idle,
    val logs: List<LaunchLogLine> = emptyList(),
    val crashDiagnoses: List<CrashDiagnosis> = emptyList()
)

@HiltViewModel
class LaunchConsoleViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val minecraftLauncher: MinecraftLauncher,
    private val javaRuntimeManager: JavaRuntimeManager,
    private val crashLogAnalyzer: CrashLogAnalyzer,
    accountRepository: AccountRepository
) : ViewModel() {

    private val route = savedStateHandle.toRoute<LaunchConsoleRoute>()
    private val versionId: String = route.versionId
    private val serverHost: String? = route.serverHost
    private val serverPort: Int = route.serverPort

    private val crashDiagnoses = MutableStateFlow<List<CrashDiagnosis>>(emptyList())

    val uiState: StateFlow<LaunchConsoleUiState> = combine(
        accountRepository.observeActiveAccount(),
        accountRepository.observePreferences(),
        minecraftLauncher.launchState,
        minecraftLauncher.logs,
        crashDiagnoses
    ) { account, prefs, state, logLines, diagnoses ->
        LaunchConsoleUiState(
            versionId = versionId,
            serverHost = serverHost,
            serverPort = serverPort,
            activeAccount = account,
            preferences = prefs,
            requiredJava = javaRuntimeManager.detectRequiredJava(versionId),
            launchState = state,
            logs = logLines,
            crashDiagnoses = diagnoses
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LaunchConsoleUiState(
            versionId = versionId,
            serverHost = serverHost,
            serverPort = serverPort
        )
    )

    fun startLaunch() {
        val state = uiState.value
        val account = state.activeAccount ?: return
        crashDiagnoses.value = emptyList()
        minecraftLauncher.launch(
            versionId = state.versionId,
            account = account,
            preferences = state.preferences,
            serverHost = state.serverHost,
            serverPort = state.serverPort
        )
    }

    fun stopLaunch() {
        minecraftLauncher.stop()
    }

    fun clearLogs() {
        minecraftLauncher.clearLogs()
        crashDiagnoses.value = emptyList()
    }

    fun analyzeCurrentLogs() {
        val raw = uiState.value.logs.joinToString("\n") {
            "[${it.timestamp}][${it.stream.name}] ${it.message}"
        }
        val effectiveText = raw.ifBlank {
            crashLogAnalyzer.loadLatestCrashReport(uiState.value.preferences.activeInstanceDir)?.second.orEmpty()
        }
        crashDiagnoses.value = crashLogAnalyzer.analyze(effectiveText)
    }

    fun dismissDiagnoses() {
        crashDiagnoses.value = emptyList()
    }
}
