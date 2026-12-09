package com.example.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.local.security.SecureTokenStorage
import com.example.domain.model.Account
import com.example.domain.model.LauncherPreferences
import com.example.domain.repository.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val preferences: LauncherPreferences = LauncherPreferences(),
    val activeAccount: Account? = null,
    val curseForgeApiKey: String = "",
    val hasBuildConfigCurseForgeKey: Boolean = false,
    val isPinEnabled: Boolean = false,
    val statusMessage: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    private val secureTokenStorage: SecureTokenStorage
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)

    private val hasBuildKey: Boolean
        get() {
            val buildKey = BuildConfig.CURSEFORGE_API_KEY.trim()
            return buildKey.isNotEmpty() && buildKey != "MY_CURSEFORGE_API_KEY"
        }

    val uiState: StateFlow<SettingsUiState> = combine(
        accountRepository.observePreferences(),
        accountRepository.observeActiveAccount(),
        secureTokenStorage.observeCurseForgeApiKey(),
        secureTokenStorage.observePinEnabled(),
        statusMessage
    ) { prefs, active, cfKey, pinEnabled, msg ->
        SettingsUiState(
            preferences = prefs,
            activeAccount = active,
            curseForgeApiKey = cfKey,
            hasBuildConfigCurseForgeKey = hasBuildKey,
            isPinEnabled = pinEnabled,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState(
            curseForgeApiKey = secureTokenStorage.getCurseForgeApiKeySync(),
            hasBuildConfigCurseForgeKey = hasBuildKey,
            isPinEnabled = secureTokenStorage.isPinEnabledSync()
        )
    )

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            accountRepository.updateDynamicColor(enabled)
        }
    }

    fun setAllocatedRam(ramMb: Int) {
        viewModelScope.launch {
            accountRepository.updateAllocatedRam(ramMb)
        }
    }

    fun setCustomClientId(clientId: String) {
        viewModelScope.launch {
            accountRepository.updateCustomClientId(clientId)
        }
    }

    fun setAppLanguage(languageCode: String) {
        viewModelScope.launch {
            accountRepository.updateAppLanguage(languageCode)
            statusMessage.value = when (languageCode) {
                "tr" -> "Uygulama dili Türkçe olarak ayarlandı."
                "en" -> "App language set to English."
                else -> "Sistem dili etkinleştirildi."
            }
        }
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        viewModelScope.launch {
            accountRepository.updateWifiOnlyDownloads(enabled)
        }
    }

    fun setPinCode(pin: String) {
        val cleaned = pin.trim()
        if (cleaned.length !in 4..6 || !cleaned.all { it.isDigit() }) {
            statusMessage.value = "PIN kodu 4 ila 6 haneli rakamlardan oluşmalıdır."
            return
        }
        viewModelScope.launch {
            runCatching { secureTokenStorage.setPin(cleaned) }
                .onSuccess { statusMessage.value = "PIN kilidi şifreli olarak etkinleştirildi." }
                .onFailure { statusMessage.value = it.localizedMessage ?: "PIN kaydedilemedi." }
        }
    }

    fun clearPinCode() {
        viewModelScope.launch {
            secureTokenStorage.clearPin()
            statusMessage.value = "PIN kilidi kaldırıldı."
        }
    }

    fun saveCurseForgeApiKey(apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            statusMessage.value = "Lütfen geçerli bir CurseForge API anahtarı girin."
            return
        }
        viewModelScope.launch {
            secureTokenStorage.saveCurseForgeApiKey(trimmed)
            statusMessage.value = "CurseForge API anahtarı şifreli olarak kaydedildi."
        }
    }

    fun clearCurseForgeApiKey() {
        viewModelScope.launch {
            secureTokenStorage.clearCurseForgeApiKey()
            statusMessage.value = "CurseForge API anahtarı temizlendi."
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}
