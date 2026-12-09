package com.example.ui.screens.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Account
import com.example.domain.repository.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val activeAccount: Account? = null,
    val allAccounts: List<Account> = emptyList(),
    val isRefreshingToken: Boolean = false,
    val statusMessage: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val accountRepository: AccountRepository
) : ViewModel() {

    private val isRefreshingToken = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ProfileUiState> = combine(
        accountRepository.observeActiveAccount(),
        accountRepository.observeAccounts(),
        isRefreshingToken,
        statusMessage
    ) { active, accounts, refreshing, message ->
        ProfileUiState(
            activeAccount = active,
            allAccounts = accounts,
            isRefreshingToken = refreshing,
            statusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProfileUiState()
    )

    fun switchAccount(accountId: String) {
        viewModelScope.launch {
            accountRepository.switchActiveAccount(accountId)
                .onSuccess { statusMessage.value = "Aktif hesap değiştirildi." }
                .onFailure { statusMessage.value = it.message }
        }
    }

    fun deleteAccount(accountId: String) {
        viewModelScope.launch {
            accountRepository.deleteAccount(accountId)
                .onSuccess { statusMessage.value = "Hesap kaldırıldı." }
                .onFailure { statusMessage.value = it.message }
        }
    }

    fun refreshActiveMicrosoftToken() {
        val active = uiState.value.activeAccount ?: return
        viewModelScope.launch {
            isRefreshingToken.value = true
            accountRepository.refreshMicrosoftAccountToken(active.id)
                .onSuccess {
                    statusMessage.value = "${it.username} oturum jetonu yenilendi."
                }
                .onFailure {
                    statusMessage.value = it.message ?: "Jeton yenilenemedi."
                }
            isRefreshingToken.value = false
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}
