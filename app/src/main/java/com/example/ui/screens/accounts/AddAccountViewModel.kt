package com.example.ui.screens.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.MicrosoftAuthProgress
import com.example.domain.model.OfflineUuidGenerator
import com.example.domain.repository.AccountRepository
import com.example.domain.usecase.AddOfflineAccountUseCase
import com.example.domain.usecase.CompleteMicrosoftAuthUseCase
import com.example.domain.usecase.StartMicrosoftAuthUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddAccountUiState(
    val selectedMode: AccountType = AccountType.MICROSOFT,
    val clientIdInput: String = "",
    val hasConfiguredClientId: Boolean = false,
    val offlineUsername: String = "",
    val offlineUuidPreview: String = "",
    val isOfflineUsernameValid: Boolean = false,
    val showOfflineLegalDialog: Boolean = false,
    val msAuthProgress: MicrosoftAuthProgress? = null,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val createdAccount: Account? = null
)

@HiltViewModel
class AddAccountViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    private val addOfflineAccountUseCase: AddOfflineAccountUseCase,
    private val startMicrosoftAuthUseCase: StartMicrosoftAuthUseCase,
    private val completeMicrosoftAuthUseCase: CompleteMicrosoftAuthUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddAccountUiState())
    val uiState: StateFlow<AddAccountUiState> = _uiState.asStateFlow()

    private var authJob: Job? = null

    init {
        viewModelScope.launch {
            val prefs = accountRepository.observePreferences().first()
            val effectiveClientId = prefs.customMicrosoftClientId.ifBlank { BuildConfig.MS_CLIENT_ID }
            _uiState.update {
                it.copy(
                    clientIdInput = prefs.customMicrosoftClientId,
                    hasConfiguredClientId = effectiveClientId.isNotBlank()
                )
            }
        }
    }

    fun selectMode(mode: AccountType) {
        _uiState.update {
            it.copy(
                selectedMode = mode,
                errorMessage = null
            )
        }
    }

    fun onClientIdChanged(value: String) {
        _uiState.update {
            it.copy(
                clientIdInput = value,
                hasConfiguredClientId = value.isNotBlank() || BuildConfig.MS_CLIENT_ID.isNotBlank()
            )
        }
    }

    fun onOfflineUsernameChanged(username: String) {
        val valid = OfflineUuidGenerator.isValidUsername(username)
        val preview = if (valid) OfflineUuidGenerator.generate(username) else ""
        _uiState.update {
            it.copy(
                offlineUsername = username,
                isOfflineUsernameValid = valid,
                offlineUuidPreview = preview,
                errorMessage = null
            )
        }
    }

    fun requestOfflineLegalConfirmation() {
        val username = _uiState.value.offlineUsername.trim()
        if (!OfflineUuidGenerator.isValidUsername(username)) {
            _uiState.update {
                it.copy(errorMessage = "Kullanıcı adı 3-16 karakter olmalı (A-Z, 0-9, _).")
            }
            return
        }
        _uiState.update { it.copy(showOfflineLegalDialog = true, errorMessage = null) }
    }

    fun dismissOfflineLegalDialog() {
        _uiState.update { it.copy(showOfflineLegalDialog = false) }
    }

    fun confirmAddOfflineAccount() {
        val username = _uiState.value.offlineUsername.trim()
        _uiState.update { it.copy(showOfflineLegalDialog = false, isBusy = true, errorMessage = null) }

        viewModelScope.launch {
            addOfflineAccountUseCase(username)
                .onSuccess { account ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            createdAccount = account
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = err.message ?: "Çevrimdışı hesap oluşturulamadı."
                        )
                    }
                }
        }
    }

    fun startMicrosoftLogin() {
        authJob?.cancel()
        val clientIdOverride = _uiState.value.clientIdInput.trim()

        authJob = viewModelScope.launch {
            if (clientIdOverride.isNotEmpty()) {
                accountRepository.updateCustomClientId(clientIdOverride)
            }

            _uiState.update {
                it.copy(
                    isBusy = true,
                    errorMessage = null,
                    msAuthProgress = MicrosoftAuthProgress.RequestingCode
                )
            }

            val startResult = startMicrosoftAuthUseCase(
                clientIdOverride = clientIdOverride.ifEmpty { null }
            )

            startResult.fold(
                onSuccess = { session ->
                    completeMicrosoftAuthUseCase(
                        session = session,
                        clientIdOverride = clientIdOverride.ifEmpty { null }
                    ).collect { progress ->
                        when (progress) {
                            is MicrosoftAuthProgress.Completed -> {
                                _uiState.update {
                                    it.copy(
                                        isBusy = false,
                                        msAuthProgress = progress,
                                        createdAccount = progress.account
                                    )
                                }
                            }
                            is MicrosoftAuthProgress.Error -> {
                                _uiState.update {
                                    it.copy(
                                        isBusy = false,
                                        msAuthProgress = progress,
                                        errorMessage = progress.message
                                    )
                                }
                            }
                            else -> {
                                _uiState.update {
                                    it.copy(
                                        isBusy = true,
                                        msAuthProgress = progress
                                    )
                                }
                            }
                        }
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            msAuthProgress = null,
                            errorMessage = err.message ?: "Microsoft Device Code başlatılamadı."
                        )
                    }
                }
            )
        }
    }

    fun cancelMicrosoftLogin() {
        authJob?.cancel()
        _uiState.update {
            it.copy(
                isBusy = false,
                msAuthProgress = null,
                errorMessage = null
            )
        }
    }

    override fun onCleared() {
        authJob?.cancel()
        super.onCleared()
    }
}
