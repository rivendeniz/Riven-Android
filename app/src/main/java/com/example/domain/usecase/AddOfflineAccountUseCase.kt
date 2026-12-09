package com.example.domain.usecase

import com.example.domain.model.Account
import com.example.domain.repository.AccountRepository
import javax.inject.Inject

/**
 * Çevrimdışı hesap ekleme kullanım senaryosu.
 */
class AddOfflineAccountUseCase @Inject constructor(
    private val accountRepository: AccountRepository
) {
    suspend operator fun invoke(username: String): Result<Account> {
        return accountRepository.addOfflineAccount(username)
    }
}
