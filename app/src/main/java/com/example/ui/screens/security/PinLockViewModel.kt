package com.example.ui.screens.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.security.SecureTokenStorage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PinLockUiState(
    val enteredDigits: String = "",
    val isError: Boolean = false,
    val errorMessage: String? = null,
    val isUnlocked: Boolean = false
)

@HiltViewModel
class PinLockViewModel @Inject constructor(
    private val secureTokenStorage: SecureTokenStorage
) : ViewModel() {

    private val _uiState = MutableStateFlow(PinLockUiState())
    val uiState: StateFlow<PinLockUiState> = _uiState.asStateFlow()

    fun isPinEnabled(): Boolean = secureTokenStorage.isPinEnabledSync()

    fun appendDigit(digit: Char) {
        if (!digit.isDigit()) return
        val current = _uiState.value.enteredDigits
        if (current.length >= 6) return
        val next = current + digit
        _uiState.value = _uiState.value.copy(
            enteredDigits = next,
            isError = false,
            errorMessage = null
        )
        if (next.length >= 4) {
            // 4-6 haneli PIN girişlerinde kullanıcı Onayla basabilir veya 6 hanede otomatik dener
            if (next.length == 6) {
                submitPin()
            }
        }
    }

    fun backspace() {
        val current = _uiState.value.enteredDigits
        if (current.isNotEmpty()) {
            _uiState.value = _uiState.value.copy(
                enteredDigits = current.dropLast(1),
                isError = false,
                errorMessage = null
            )
        }
    }

    fun submitPin() {
        val candidate = _uiState.value.enteredDigits
        if (candidate.length < 4) {
            _uiState.value = _uiState.value.copy(
                isError = true,
                errorMessage = "En az 4 haneli PIN girin."
            )
            return
        }
        viewModelScope.launch {
            val matched = secureTokenStorage.verifyPin(candidate)
            if (matched) {
                _uiState.value = _uiState.value.copy(
                    isUnlocked = true,
                    isError = false,
                    errorMessage = null
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    enteredDigits = "",
                    isError = true,
                    errorMessage = "Hatalı PIN kodu, tekrar deneyin."
                )
            }
        }
    }
}
