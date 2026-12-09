package com.example.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.Account
import com.example.domain.model.AccountType

/**
 * Room veritabanında saklanan Minecraft hesap varlığı.
 * Hassas tokenlar burada tutulmaz; yalnızca EncryptedSharedPreferences üzerinde saklanır.
 */
@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val username: String,
    val uuid: String,
    val accountType: String,
    val skinUrl: String?,
    val playTimeMinutes: Long,
    val isActive: Boolean,
    val createdAt: Long,
    val lastUsedAt: Long,
    val tokenExpiresAt: Long?
) {
    fun toDomain(): Account = Account(
        id = id,
        username = username,
        uuid = uuid,
        type = AccountType.valueOf(accountType),
        skinUrl = skinUrl,
        playTimeMinutes = playTimeMinutes,
        isActive = isActive,
        createdAt = createdAt,
        lastUsedAt = lastUsedAt,
        tokenExpiresAt = tokenExpiresAt
    )

    companion object {
        fun fromDomain(account: Account): AccountEntity = AccountEntity(
            id = account.id,
            username = account.username,
            uuid = account.uuid,
            accountType = account.type.name,
            skinUrl = account.skinUrl,
            playTimeMinutes = account.playTimeMinutes,
            isActive = account.isActive,
            createdAt = account.createdAt,
            lastUsedAt = account.lastUsedAt,
            tokenExpiresAt = account.tokenExpiresAt
        )
    }
}
