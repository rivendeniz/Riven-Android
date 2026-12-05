package com.riven.amethyst.value

import kotlinx.serialization.Serializable

@Serializable
data class MinecraftAccount(
    val username: String = "Player",
    val accessToken: String = "0",
    val profileId: String = "00000000-0000-0000-0000-000000000000",
    val clientToken: String = "0",
    val xuid: String = "",
    val selectedVersion: String = "1.21.11",
    val isMicrosoft: Boolean = false,
    val msaRefreshToken: String = "0",
    val expiresAt: Long = 0,
    val skinFaceBase64: String? = null
) {
    fun isLocal(): Boolean = accessToken == "0" && !username.startsWith("Demo.")
    
    fun isDemo(): Boolean = username.startsWith("Demo.")
    
    companion object {
        fun createOffline(username: String): MinecraftAccount {
            return MinecraftAccount(
                username = username,
                accessToken = "0",
                profileId = generateOfflineUuid(username),
                isMicrosoft = false
            )
        }
        
        fun generateOfflineUuid(username: String): String {
            val input = "OfflinePlayer:$username".toByteArray()
            val md = java.security.MessageDigest.getInstance("MD5")
            val digest = md.digest(input)
            digest[6] = (digest[6] and 0x0F or 0x30).toByte()
            digest[8] = (digest[8] and 0x3F or 0x80).toByte()
            val hex = digest.joinToString("") { "%02x".format(it) }
            return "${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20)}"
        }
    }
}