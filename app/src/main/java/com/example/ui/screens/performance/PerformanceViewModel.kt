package com.example.ui.screens.performance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.performance.DeviceProfiler
import com.example.data.performance.PerformanceOptimizer
import com.example.domain.model.DeviceHardwareInfo
import com.example.domain.model.LauncherPreferences
import com.example.domain.model.PerformanceProfile
import com.example.domain.model.RecommendedPerformanceSettings
import com.example.domain.repository.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PerformanceUiState(
    val isAnalyzing: Boolean = true,
    val hardwareInfo: DeviceHardwareInfo? = null,
    val recommendedProfile: PerformanceProfile = PerformanceProfile.BALANCED,
    val selectedProfile: PerformanceProfile = PerformanceProfile.BALANCED,
    val previewSettings: RecommendedPerformanceSettings? = null,
    val applySuggestedXmx: Boolean = true,
    val isApplying: Boolean = false,
    val lastAppliedOptionsPath: String? = null,
    val preferences: LauncherPreferences = LauncherPreferences(),
    val statusMessage: String? = null
)

@HiltViewModel
class PerformanceViewModel @Inject constructor(
    private val deviceProfiler: DeviceProfiler,
    private val performanceOptimizer: PerformanceOptimizer,
    private val accountRepository: AccountRepository
) : ViewModel() {

    private val isAnalyzing = MutableStateFlow(true)
    private val hardwareInfo = MutableStateFlow<DeviceHardwareInfo?>(null)
    private val selectedProfile = MutableStateFlow(PerformanceProfile.BALANCED)
    private val applySuggestedXmx = MutableStateFlow(true)
    private val isApplying = MutableStateFlow(false)
    private val lastAppliedOptionsPath = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            val prefs = accountRepository.observePreferences().first()
            selectedProfile.value = PerformanceProfile.fromId(prefs.performanceProfile)
            refreshDeviceAnalysis()
        }
    }

    val uiState: StateFlow<PerformanceUiState> = combine(
        isAnalyzing,
        hardwareInfo,
        selectedProfile,
        applySuggestedXmx,
        isApplying,
        lastAppliedOptionsPath,
        accountRepository.observePreferences(),
        statusMessage
    ) { values ->
        val analyzing = values[0] as Boolean
        val hw = values[1] as DeviceHardwareInfo?
        val profile = values[2] as PerformanceProfile
        val applyXmx = values[3] as Boolean
        val applying = values[4] as Boolean
        val optionsPath = values[5] as String?
        val prefs = values[6] as LauncherPreferences
        val message = values[7] as String?

        val recommendedProf = hw?.let { performanceOptimizer.recommendDefaultProfile(it) }
            ?: PerformanceProfile.BALANCED
        val preview = hw?.let { performanceOptimizer.computeRecommendedSettings(it, profile) }

        PerformanceUiState(
            isAnalyzing = analyzing,
            hardwareInfo = hw,
            recommendedProfile = recommendedProf,
            selectedProfile = profile,
            previewSettings = preview,
            applySuggestedXmx = applyXmx,
            isApplying = applying,
            lastAppliedOptionsPath = optionsPath,
            preferences = prefs,
            statusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PerformanceUiState()
    )

    fun refreshDeviceAnalysis() {
        viewModelScope.launch {
            isAnalyzing.value = true
            val info = deviceProfiler.analyzeDevice()
            hardwareInfo.value = info
            val existingFile = performanceOptimizer.resolveActiveOptionsFile()
            if (existingFile.exists()) {
                lastAppliedOptionsPath.value = existingFile.absolutePath
            }
            isAnalyzing.value = false
        }
    }

    fun selectProfile(profile: PerformanceProfile) {
        selectedProfile.value = profile
    }

    fun setApplySuggestedXmx(enabled: Boolean) {
        applySuggestedXmx.value = enabled
    }

    fun setFpsOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            accountRepository.updateFpsOverlayEnabled(enabled)
        }
    }

    fun applyProfile(profile: PerformanceProfile = selectedProfile.value) {
        val hw = hardwareInfo.value ?: return
        selectedProfile.value = profile
        viewModelScope.launch {
            isApplying.value = true
            val computed = performanceOptimizer.computeRecommendedSettings(hw, profile)
            performanceOptimizer.applyPerformanceSettings(
                settings = computed,
                applySuggestedXmx = applySuggestedXmx.value
            ).onSuccess { file ->
                lastAppliedOptionsPath.value = file.absolutePath
                val xmxNote = if (applySuggestedXmx.value) " • Xmx ${computed.suggestedXmxMb} MB" else ""
                statusMessage.value = "${profile.displayName} profili options.txt dosyasına uygulandı$xmxNote."
            }.onFailure { err ->
                statusMessage.value = err.localizedMessage ?: "Performans ayarları yazılamadı."
            }
            isApplying.value = false
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}
