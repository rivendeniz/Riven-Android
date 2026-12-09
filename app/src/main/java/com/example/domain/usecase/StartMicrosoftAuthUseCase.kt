package com.example.domain.usecase

import com.example.domain.model.DeviceCodeSession
import com.example.domain.repository.AccountRepository
import javax.inject.Inject

/**
 * Microsoft OAuth2 Device Code oturumunu başlatır.
 */
class StartMicrosoftAuthUseCase @Inject constructor(
    private val accountRepository: AccountRepository
) {
    suspend operator fun invoke(clientIdOverride: String? = null): Result<DeviceCodeSession> {
        return accountRepository.startMicrosoftDeviceCodeFlow(clientIdOverride)
    }
}
