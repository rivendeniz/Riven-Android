package com.example.ui.screens.java

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.runtime.JavaDownloadService
import com.example.data.runtime.JavaDownloadStateHolder
import com.example.data.runtime.JavaRuntimeManager
import com.example.domain.model.JavaDownloadState
import com.example.domain.model.JavaMajorVersion
import com.example.domain.model.JavaRuntimeInfo
import com.example.domain.model.JvmLaunchConfig
import com.example.domain.model.LauncherPreferences
import com.example.domain.repository.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class JavaSettingsUiState(
    val runtimes: List<JavaRuntimeInfo> = emptyList(),
    val downloadStates: Map<JavaMajorVersion, JavaDownloadState> = emptyMap(),
    val preferences: LauncherPreferences = LauncherPreferences(),
    val testMinecraftVersion: String = "1.21.11",
    val detectedJavaForTestVersion: JavaMajorVersion = JavaMajorVersion.JAVA_21,
    val deviceTotalRamMb: Int = 4096,
    val previewLaunchConfig: JvmLaunchConfig? = null,
    val statusMessage: String? = null
)

@HiltViewModel
class JavaSettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val javaRuntimeManager: JavaRuntimeManager,
    private val downloadStateHolder: JavaDownloadStateHolder,
    private val accountRepository: AccountRepository
) : ViewModel() {

    private val testMcVersionFlow = MutableStateFlow("1.21.11")
    private val statusMessageFlow = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            javaRuntimeManager.refreshRuntimes()
        }
    }

    val uiState: StateFlow<JavaSettingsUiState> = combine(
        javaRuntimeManager.runtimes,
        downloadStateHolder.states,
        accountRepository.observePreferences(),
        testMcVersionFlow,
        statusMessageFlow
    ) { runtimes, downloads, prefs, testMc, msg ->
        val detected = javaRuntimeManager.detectRequiredJava(testMc)
        val deviceRam = javaRuntimeManager.getDeviceTotalRamMb()
        val launchConfig = javaRuntimeManager.buildJvmLaunchConfig(
            mcVersion = testMc,
            allocatedRamMb = prefs.allocatedRamMb,
            autoGcOptimization = prefs.autoGcOptimization,
            customJvmArgs = prefs.customJvmArgs,
            overrideMajorVersion = prefs.selectedJavaOverride
        )

        JavaSettingsUiState(
            runtimes = runtimes,
            downloadStates = downloads,
            preferences = prefs,
            testMinecraftVersion = testMc,
            detectedJavaForTestVersion = detected,
            deviceTotalRamMb = deviceRam,
            previewLaunchConfig = launchConfig,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = JavaSettingsUiState()
    )

    fun refreshRuntimes() {
        viewModelScope.launch {
            javaRuntimeManager.refreshRuntimes()
        }
    }

    fun onTestMinecraftVersionChanged(version: String) {
        testMcVersionFlow.value = version
    }

    fun selectJavaOverride(majorVersion: Int?) {
        viewModelScope.launch {
            accountRepository.updateSelectedJavaOverride(majorVersion)
        }
    }

    fun startOrResumeDownload(version: JavaMajorVersion) {
        JavaDownloadService.startOrResume(context, version)
    }

    fun pauseDownload(version: JavaMajorVersion) {
        JavaDownloadService.pause(context, version)
    }

    fun cancelDownload(version: JavaMajorVersion) {
        JavaDownloadService.cancel(context, version)
    }

    fun ensureRequiredJavaForSelectedMc() {
        val state = uiState.value
        val target = if (state.preferences.selectedJavaOverride != null) {
            JavaMajorVersion.fromMajor(state.preferences.selectedJavaOverride)
        } else {
            state.detectedJavaForTestVersion
        }

        if (javaRuntimeManager.isRuntimeInstalled(target)) {
            statusMessageFlow.value =
                "MC ${state.testMinecraftVersion} için ${target.displayName} zaten kurulu ve hazır."
        } else {
            statusMessageFlow.value =
                "MC ${state.testMinecraftVersion} için ${target.displayName} otomatik indiriliyor..."
            JavaDownloadService.startOrResume(context, target)
        }
    }

    fun deleteRuntime(version: JavaMajorVersion) {
        viewModelScope.launch {
            javaRuntimeManager.deleteRuntime(version)
            statusMessageFlow.value = "${version.displayName} cihazdan kaldırıldı."
        }
    }

    fun setAllocatedRam(ramMb: Int) {
        viewModelScope.launch {
            accountRepository.updateAllocatedRam(ramMb)
        }
    }

    fun setAutoGcOptimization(enabled: Boolean) {
        viewModelScope.launch {
            accountRepository.updateAutoGcOptimization(enabled)
        }
    }

    fun setCustomJvmArgs(args: String) {
        viewModelScope.launch {
            accountRepository.updateCustomJvmArgs(args)
        }
    }

    fun clearStatusMessage() {
        statusMessageFlow.value = null
    }
}
