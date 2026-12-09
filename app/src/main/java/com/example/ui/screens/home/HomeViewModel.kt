package com.example.ui.screens.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.minecraft.MinecraftVersionDownloader
import com.example.data.runtime.JavaDownloadService
import com.example.data.runtime.JavaRuntimeManager
import com.example.domain.model.Account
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

data class HomeUiState(
    val activeAccount: Account? = null,
    val totalAccounts: Int = 0,
    val preferences: LauncherPreferences = LauncherPreferences(),
    val statusMessage: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val accountRepository: AccountRepository,
    private val javaRuntimeManager: JavaRuntimeManager,
    private val versionDownloader: MinecraftVersionDownloader
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        accountRepository.observeActiveAccount(),
        accountRepository.observeAccounts(),
        accountRepository.observePreferences(),
        statusMessage
    ) { active, accounts, prefs, message ->
        HomeUiState(
            activeAccount = active,
            totalAccounts = accounts.size,
            preferences = prefs,
            statusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    fun onPlayClicked(
        onRequireAccount: () -> Unit,
        onRequireVersionDownload: () -> Unit,
        onReadyToLaunch: (String) -> Unit
    ) {
        val active = uiState.value.activeAccount
        if (active == null) {
            onRequireAccount()
            return
        }
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            val versionId = prefs.lastPlayedVersion
            if (!versionDownloader.isVersionInstalled(versionId)) {
                statusMessage.value = "Minecraft $versionId henüz kurulu değil. Sürümler ekranından indirin."
                onRequireVersionDownload()
                return@launch
            }
            val missingJava = javaRuntimeManager.findMissingJavaForMinecraft(
                mcVersion = versionId,
                overrideMajorVersion = prefs.selectedJavaOverride
            )
            if (missingJava != null) {
                JavaDownloadService.startOrResume(context, missingJava)
                statusMessage.value =
                    "$versionId için gerekli ${missingJava.displayName} otomatik indiriliyor..."
            } else {
                onReadyToLaunch(versionId)
            }
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}
