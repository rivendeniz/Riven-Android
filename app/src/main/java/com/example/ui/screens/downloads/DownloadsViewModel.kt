package com.example.ui.screens.downloads

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.download.DownloadManagerEngine
import com.example.data.download.RivenDownloadService
import com.example.data.local.db.dao.DownloadHistoryDao
import com.example.domain.model.DownloadHistoryItem
import com.example.domain.model.DownloadTaskItem
import com.example.domain.model.LauncherPreferences
import com.example.domain.model.NetworkStatusSummary
import com.example.domain.repository.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class DownloadsUiState(
    val tasks: List<DownloadTaskItem> = emptyList(),
    val history: List<DownloadHistoryItem> = emptyList(),
    val preferences: LauncherPreferences = LauncherPreferences(),
    val networkStatus: NetworkStatusSummary = NetworkStatusSummary(),
    val wifiWarningBanner: String? = null,
    val statusMessage: String? = null
)

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val engine: DownloadManagerEngine,
    private val accountRepository: AccountRepository,
    private val downloadHistoryDao: DownloadHistoryDao
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<DownloadsUiState> = combine(
        engine.tasksFlow,
        downloadHistoryDao.observeDownloadHistory().map { list -> list.take(20).map { it.toDomain() } },
        accountRepository.observePreferences(),
        engine.wifiWarningBanner,
        statusMessage
    ) { tasks, history, prefs, wifiWarn, msg ->
        DownloadsUiState(
            tasks = tasks,
            history = history,
            preferences = prefs,
            networkStatus = engine.getNetworkStatus(),
            wifiWarningBanner = wifiWarn,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DownloadsUiState()
    )

    fun setWifiOnlyDownloads(enabled: Boolean) {
        viewModelScope.launch {
            accountRepository.updateWifiOnlyDownloads(enabled)
            statusMessage.value = if (enabled) {
                "Yalnızca Wi-Fi modu açıldı."
            } else {
                "Tüm ağlarda indirme aktif."
            }
        }
    }

    fun enqueueCustomUrl(title: String, url: String, expectedSha1: String) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            statusMessage.value = "Geçerli bir http:// veya https:// bağlantısı girin."
            return
        }
        val fileName = cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { "riven_download.bin" }
        val targetDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "downloads")
        val targetPath = File(targetDir, fileName).absolutePath

        viewModelScope.launch {
            engine.enqueueDownload(
                title = title.ifBlank { fileName },
                category = "DOSYA",
                url = cleanUrl,
                targetPath = targetPath,
                expectedSha1 = expectedSha1.trim()
            ).onSuccess {
                statusMessage.value = "İndirme kuyruğuna eklendi."
            }.onFailure { err ->
                statusMessage.value = err.localizedMessage ?: "Kuyruğa eklenemedi."
            }
        }
    }

    fun pauseTask(taskId: String) = engine.pauseTask(taskId)

    fun resumeTask(taskId: String, allowCellular: Boolean = false) = engine.resumeTask(taskId, allowCellular)

    fun retryTask(taskId: String) = engine.retryTask(taskId)

    fun deleteTask(taskId: String) = engine.deleteTask(taskId)

    fun pauseAll() = engine.pauseAllActive()

    fun resumeQueueWithCellular() {
        engine.dismissWifiWarning()
        RivenDownloadService.startQueue(context, allowCellular = true)
    }

    fun clearCompleted() {
        engine.clearCompleted()
        statusMessage.value = "Tamamlanan ve iptal edilen görevler temizlendi."
    }

    fun clearHistory() {
        viewModelScope.launch {
            downloadHistoryDao.clearHistory()
            statusMessage.value = "İndirme geçmişi temizlendi."
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}
