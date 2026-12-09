package com.example.domain.model

/**
 * Başlatıcıda desteklenen hesap türleri.
 */
enum class AccountType {
    MICROSOFT,
    OFFLINE
}

/**
 * Riven Launcher domain katmanı hesap modeli.
 * Token gibi hassas veriler bu modelde tutulmaz; yalnızca şifreli depoda saklanır.
 */
data class Account(
    val id: String,
    val username: String,
    val uuid: String,
    val type: AccountType,
    val skinUrl: String?,
    val playTimeMinutes: Long,
    val isActive: Boolean,
    val createdAt: Long,
    val lastUsedAt: Long,
    val tokenExpiresAt: Long? = null
) {
    /**
     * Coil ile önizleme için kullanılabilir skin render URL'i.
     * Resmi skin URL'i varsa onu veya UUID tabanlı render kaynağını kullanır.
     */
    fun resolvePreviewRenderUrl(): String {
        val cleanUuid = uuid.replace("-", "")
        return if (type == AccountType.MICROSOFT) {
            "https://mc-heads.net/body/$cleanUuid/220"
        } else {
            // Çevrimdışı hesaplar için Steve/Alex veya kullanıcı adına göre deterministik render
            "https://mc-heads.net/body/$username/220"
        }
    }

    fun resolveAvatarUrl(): String {
        val cleanUuid = uuid.replace("-", "")
        return if (type == AccountType.MICROSOFT) {
            "https://mc-heads.net/avatar/$cleanUuid/96"
        } else {
            "https://mc-heads.net/avatar/$username/96"
        }
    }
}

/**
 * Microsoft OAuth2 Device Code Flow oturum bilgisi.
 */
data class DeviceCodeSession(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresInSeconds: Int,
    val intervalSeconds: Int,
    val message: String
)

/**
 * Microsoft → Xbox Live → XSTS → Minecraft Services kimlik doğrulama zinciri adımları.
 */
sealed interface MicrosoftAuthProgress {
    data object RequestingCode : MicrosoftAuthProgress
    data class WaitingForUser(val session: DeviceCodeSession) : MicrosoftAuthProgress
    data object ExchangingXboxLive : MicrosoftAuthProgress
    data object ExchangingXsts : MicrosoftAuthProgress
    data object LoggingIntoMinecraft : MicrosoftAuthProgress
    data object CheckingEntitlement : MicrosoftAuthProgress
    data object FetchingProfile : MicrosoftAuthProgress
    data class Completed(val account: Account) : MicrosoftAuthProgress
    data class Error(val message: String) : MicrosoftAuthProgress
}
