package com.riven.amethyst.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "accounts")
@Serializable
data class AccountEntity(
    @PrimaryKey val id: String,
    val type: String,
    val username: String,
    val displayName: String? = null,
    val uuid: String? = null,
    val xuid: String? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val clientId: String? = null,
    val tokenExpiresAt: Long = 0,
    val offlineName: String? = null,
    val skinUrl: String? = null,
    val skinVariant: String? = null,
    val capeUrl: String? = null,
    val isPrimary: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val lastUsed: Long = System.currentTimeMillis(),
    val tenantId: String? = null,
    val scopes: String? = null
) {
    companion object {
        fun createOffline(username: String): AccountEntity {
            val id = "offline_${username.lowercase()}"
            return AccountEntity(id = id, type = "offline", username = username, displayName = username,
                uuid = generateOfflineUuid(username), offlineName = username)
        }
        fun generateOfflineUuid(username: String): String {
            val input = "OfflinePlayer:$username".toByteArray()
            val md = java.security.MessageDigest.getInstance("MD5")
            val digest = md.digest(input)
            digest[6] = ((digest[6].toInt() and 0x0F) or 0x30).toByte()
            digest[8] = ((digest[8].toInt() and 0x3F) or 0x80).toByte()
            val hex = digest.joinToString("") { "%02x".format(it) }
            return "${hex.substring(0,8)}-${hex.substring(8,12)}-${hex.substring(12,16)}-${hex.substring(16,20)}-${hex.substring(20)}"
        }
    }
    val isTokenExpired: Boolean get() = tokenExpiresAt > 0 && System.currentTimeMillis() > tokenExpiresAt
}