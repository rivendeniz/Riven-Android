package com.example.ui.screens.servers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.db.entity.SavedServerEntity
import com.example.data.tools.ServerManager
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

data class ServersUiState(
    val servers: List<SavedServerEntity> = emptyList(),
    val preferences: LauncherPreferences = LauncherPreferences(),
    val pingingServerId: String? = null,
    val statusMessage: String? = null
)

@HiltViewModel
class ServersViewModel @Inject constructor(
    private val serverManager: ServerManager,
    accountRepository: AccountRepository
) : ViewModel() {

    private val pingingServerId = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ServersUiState> = combine(
        serverManager.observeServers(),
        accountRepository.observePreferences(),
        pingingServerId,
        statusMessage
    ) { servers, prefs, pingingId, msg ->
        ServersUiState(
            servers = servers,
            preferences = prefs,
            pingingServerId = pingingId,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ServersUiState()
    )

    fun addServer(name: String, address: String, preferredVersion: String) {
        viewModelScope.launch {
            serverManager.addOrUpdateServer(name, address, preferredVersion)
                .onSuccess { server ->
                    statusMessage.value = "${server.name} sunucu listesine eklendi."
                    pingServer(server)
                }
                .onFailure { err ->
                    statusMessage.value = err.localizedMessage ?: "Sunucu eklenemedi."
                }
        }
    }

    fun pingServer(server: SavedServerEntity) {
        viewModelScope.launch {
            pingingServerId.value = server.id
            serverManager.pingServer(server)
                .onSuccess { ms ->
                    statusMessage.value = "${server.name}: ${ms} ms"
                }
                .onFailure {
                    statusMessage.value = "${server.name} erişilemedi."
                }
            pingingServerId.value = null
        }
    }

    fun deleteServer(server: SavedServerEntity) {
        viewModelScope.launch {
            serverManager.deleteServer(server.id)
            statusMessage.value = "${server.name} silindi."
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}
