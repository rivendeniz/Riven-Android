package com.riven.amethyst.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "accounts")
@Serializable
data class AccountEntity(
    @PrimaryKey
    val id: String, // UUID or "offline_<username>"

    val type: String, // "microsoft", "offline"

    // Display info
    val username: String,
    val displayName: String? = null,
    val uuid: String? = null, // Xbox profile UUID
    val xuid: String? = null, // Xbox User ID

    // Microsoft auth tokens (encrypted in repository)
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val clientId: String? = null,
    val tokenExpiresAt: Long = 0,

    // Offline account
    val offlineName: String? = null,

    // Skin
    val skinUrl: String? = null,
    val skinVariant: String? = null, // "classic", "slim"
    val capeUrl: String? = null,

    // Metadata
    val isPrimary: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val lastUsed: Long = System.currentTimeMillis(),

    // Microsoft specific
    val tenantId: String? = null,
    val scopes: String? = null
) {
    companion object {
        fun createOffline(username: String): AccountEntity {
            val id = "offline_${username.toLowerCase()}"
            return AccountEntity(
                id = id,
                type = "offline",
                username = username,
                displayName = username,
                uuid = generateOfflineUuid(username),
                offlineName = username,
                isPrimary = false
            )
        }

        fun generateOfflineUuid(username: String): String {
            // Minecraft offline UUID generation (MD5 of "OfflinePlayer:<username>")
            val input = "OfflinePlayer:$username".toByteArray()
            val md = java.security.MessageDigest.getInstance("MD5")
            val digest = md.digest(input)
            // Set version (4) and variant (10) bits
            digest[6] = (digest[6] and 0x0F or 0x30).toByte()
            digest[8] = (digest[8] and 0x3F or 0x80).toByte()
            val hex = digest.joinToString("") { "%02x".format(it) }
            return "${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20)}"
        }
    }

    // Check if access token is expired
    val isTokenExpired: Boolean
        get() = tokenExpiresAt > 0 && System.currentTimeMillis() > tokenExpiresAt

    // Create a copy for Microsoft account
    fun copyWithMicrosoft(
        accessToken: String? = null,
        refreshToken: String? = null,
        tokenExpiresAt: Long? = null,
        displayName: String? = null,
        uuid: String? = null,
        xuid: String? = null,
        skinUrl: String? = null,
        skinVariant: String? = null,
        capeUrl: String? = null
    ): AccountEntity {
        return copy(
            type = "microsoft",
            accessToken = accessToken ?? this.accessToken,
            refreshToken = refreshToken ?? this.refreshToken,
            tokenExpiresAt = tokenExpiresAt ?? this.tokenExpiresAt,
            displayName = displayName ?? this.displayName,
            uuid = uuid ?? this.uuid,
            xuid = xuid ?? this.xuid,
            skinUrl = skinUrl ?? this.skinUrl,
            skinVariant = skinVariant ?? this.skinVariant,
            capeUrl = capeUrl ?? this.capeUrl,
            lastUsed = System.currentTimeMillis()
        )
    }

    // Create a copy for offline account
    fun copyWithOffline(
        offlineName: String? = null,
        displayName: String? = null
    ): AccountEntity {
        return copy(
            type = "offline",
            offlineName = offlineName ?? this.offlineName,
            displayName = displayName ?? this.displayName,
            username = offlineName ?? this.offlineName ?? this.username,
            uuid = offlineName?.let { generateOfflineUuid(it) } ?? this.uuid,
            lastUsed = System.currentTimeMillis()
        )
    }
}