package com.example.ui.screens.tools

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.minecraft.MinecraftLauncher
import com.example.data.tools.AppUpdateChecker
import com.example.data.tools.AppUpdateStatus
import com.example.data.tools.BackupManager
import com.example.data.tools.BackupSummary
import com.example.data.tools.CrashDiagnosis
import com.example.data.tools.CrashLogAnalyzer
import com.example.domain.repository.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ToolsUiState(
    val includeWorldsInBackup: Boolean = true,
    val includeModsInBackup: Boolean = true,
    val includeSettingsInBackup: Boolean = true,
    val isBackupBusy: Boolean = false,
    val lastBackupSummary: BackupSummary? = null,
    val crashInputText: String = "",
    val crashSourceLabel: String = "",
    val diagnoses: List<CrashDiagnosis> = emptyList(),
    val updateStatus: AppUpdateStatus = AppUpdateStatus.Idle,
    val statusMessage: String? = null
)

@HiltViewModel
class ToolsViewModel @Inject constructor(
    private val backupManager: BackupManager,
    private val crashLogAnalyzer: CrashLogAnalyzer,
    private val appUpdateChecker: AppUpdateChecker,
    private val minecraftLauncher: MinecraftLauncher,
    private val accountRepository: AccountRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ToolsUiState())
    val uiState: StateFlow<ToolsUiState> = _uiState.asStateFlow()

    init {
        loadFromLauncherLogsOrDisk()
    }

    fun setIncludeWorlds(include: Boolean) {
        _uiState.value = _uiState.value.copy(includeWorldsInBackup = include)
    }

    fun setIncludeMods(include: Boolean) {
        _uiState.value = _uiState.value.copy(includeModsInBackup = include)
    }

    fun setIncludeSettings(include: Boolean) {
        _uiState.value = _uiState.value.copy(includeSettingsInBackup = include)
    }

    fun exportBackup(uri: Uri) {
        val st = _uiState.value
        if (!st.includeWorldsInBackup && !st.includeModsInBackup && !st.includeSettingsInBackup) {
            _uiState.value = st.copy(statusMessage = "Yedeklenecek en az bir kategori seçin.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBackupBusy = true)
            backupManager.exportBackupZip(
                targetUri = uri,
                includeWorlds = st.includeWorldsInBackup,
                includeMods = st.includeModsInBackup,
                includeSettings = st.includeSettingsInBackup
            ).onSuccess { summary ->
                _uiState.value = _uiState.value.copy(
                    isBackupBusy = false,
                    lastBackupSummary = summary,
                    statusMessage = "Yedek oluşturuldu: ${summary.fileCount} dosya (${summary.includedSections.joinToString(", ")})."
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isBackupBusy = false,
                    statusMessage = err.localizedMessage ?: "Yedekleme başarısız."
                )
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBackupBusy = true)
            backupManager.importBackupZip(uri)
                .onSuccess { summary ->
                    _uiState.value = _uiState.value.copy(
                        isBackupBusy = false,
                        lastBackupSummary = summary,
                        statusMessage = "Geri yüklendi: ${summary.fileCount} dosya."
                    )
                }.onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isBackupBusy = false,
                        statusMessage = err.localizedMessage ?: "Geri yükleme başarısız."
                    )
                }
        }
    }

    fun onCrashTextChanged(text: String) {
        _uiState.value = _uiState.value.copy(crashInputText = text)
    }

    fun analyzeCurrentText() {
        val text = _uiState.value.crashInputText
        _uiState.value = _uiState.value.copy(diagnoses = crashLogAnalyzer.analyze(text))
    }

    fun loadFromLauncherLogsOrDisk() {
        viewModelScope.launch {
            val prefs = accountRepository.observePreferences().first()
            val liveLogs = minecraftLauncher.logs.value
            if (liveLogs.isNotEmpty()) {
                val raw = liveLogs.joinToString("\n") { "[${it.stream.name}] ${it.message}" }
                _uiState.value = _uiState.value.copy(
                    crashInputText = raw,
                    crashSourceLabel = "Son JVM Konsol Çıktısı",
                    diagnoses = crashLogAnalyzer.analyze(raw)
                )
                return@launch
            }
            val diskReport = crashLogAnalyzer.loadLatestCrashReport(prefs.activeInstanceDir)
            if (diskReport != null) {
                _uiState.value = _uiState.value.copy(
                    crashInputText = diskReport.second,
                    crashSourceLabel = diskReport.first,
                    diagnoses = crashLogAnalyzer.analyze(diskReport.second)
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    crashSourceLabel = "Rapor bulunamadı",
                    diagnoses = crashLogAnalyzer.analyze("")
                )
            }
        }
    }

    fun checkAppUpdate() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(updateStatus = AppUpdateStatus.Checking)
            val result = appUpdateChecker.checkForUpdate()
            _uiState.value = _uiState.value.copy(updateStatus = result)
        }
    }

    fun clearStatusMessage() {
        _uiState.value = _uiState.value.copy(statusMessage = null)
    }
}
