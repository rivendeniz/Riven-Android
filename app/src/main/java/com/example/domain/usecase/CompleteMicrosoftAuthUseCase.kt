package com.example.domain.usecase

import com.example.domain.model.DeviceCodeSession
import com.example.domain.model.MicrosoftAuthProgress
import com.example.domain.repository.AccountRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Device Code onayını bekler ve XBL -> XSTS -> Minecraft Services zincirini tamamlar.
 */
class CompleteMicrosoftAuthUseCase @Inject constructor(
    private val accountRepository: AccountRepository
) {
    operator fun invoke(
        session: DeviceCodeSession,
        clientIdOverride: String? = null
    ): Flow<MicrosoftAuthProgress> {
        return accountRepository.pollAndCompleteMicrosoftAuth(session, clientIdOverride)
    }
}
