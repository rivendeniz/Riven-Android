package com.example.data.local.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Microsoft OAuth2 erişim/yenileme jetonlarını, Minecraft Services oturum jetonunu
 * ve kullanıcının girdiği CurseForge API anahtarını AES-256-GCM donanım destekli
 * Android Keystore anahtarıyla şifreli olarak saklar.
 */
@Singleton
class SecureTokenStorage @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences by lazy { createEncryptedPrefs() }
    private val curseForgeKeyFlow: MutableStateFlow<String> by lazy {
        MutableStateFlow(prefs.getString(KEY_CURSEFORGE_API, "").orEmpty())
    }

    private fun createEncryptedPrefs(): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            EncryptedSharedPreferences.create(
                context,
                PREFS_FILE_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Exception) {
            // Keystore anahtarı bozulmuşsa eski şifreli dosyayı sıfırlayıp yeniden oluştur
            context.deleteSharedPreferences(PREFS_FILE_NAME)
            val fallbackMasterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                PREFS_FILE_NAME,
                fallbackMasterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }
    }

    data class StoredTokens(
        val msAccessToken: String,
        val msRefreshToken: String,
        val mcAccessToken: String,
        val xblUserHash: String,
        val mcTokenExpiresAt: Long
    )

    suspend fun saveTokens(accountId: String, tokens: StoredTokens) = withContext(Dispatchers.IO) {
        prefs.edit()
            .putString(key(accountId, "ms_access"), tokens.msAccessToken)
            .putString(key(accountId, "ms_refresh"), tokens.msRefreshToken)
            .putString(key(accountId, "mc_access"), tokens.mcAccessToken)
            .putString(key(accountId, "xbl_uhs"), tokens.xblUserHash)
            .putLong(key(accountId, "mc_expires"), tokens.mcTokenExpiresAt)
            .apply()
    }

    suspend fun getTokens(accountId: String): StoredTokens? = withContext(Dispatchers.IO) {
        val msRefresh = prefs.getString(key(accountId, "ms_refresh"), null) ?: return@withContext null
        val mcAccess = prefs.getString(key(accountId, "mc_access"), null) ?: return@withContext null
        StoredTokens(
            msAccessToken = prefs.getString(key(accountId, "ms_access"), "").orEmpty(),
            msRefreshToken = msRefresh,
            mcAccessToken = mcAccess,
            xblUserHash = prefs.getString(key(accountId, "xbl_uhs"), "").orEmpty(),
            mcTokenExpiresAt = prefs.getLong(key(accountId, "mc_expires"), 0L)
        )
    }

    suspend fun clearTokens(accountId: String) = withContext(Dispatchers.IO) {
        prefs.edit()
            .remove(key(accountId, "ms_access"))
            .remove(key(accountId, "ms_refresh"))
            .remove(key(accountId, "mc_access"))
            .remove(key(accountId, "xbl_uhs"))
            .remove(key(accountId, "mc_expires"))
            .apply()
    }

    fun observeCurseForgeApiKey(): StateFlow<String> = curseForgeKeyFlow.asStateFlow()

    fun getCurseForgeApiKeySync(): String =
        prefs.getString(KEY_CURSEFORGE_API, "").orEmpty().trim()

    suspend fun saveCurseForgeApiKey(apiKey: String) = withContext(Dispatchers.IO) {
        val cleaned = apiKey.trim()
        prefs.edit()
            .putString(KEY_CURSEFORGE_API, cleaned)
            .apply()
        curseForgeKeyFlow.value = cleaned
    }

    suspend fun clearCurseForgeApiKey() = withContext(Dispatchers.IO) {
        prefs.edit()
            .remove(KEY_CURSEFORGE_API)
            .apply()
        curseForgeKeyFlow.value = ""
    }

    private val pinEnabledFlow: MutableStateFlow<Boolean> by lazy {
        MutableStateFlow(!prefs.getString(KEY_PIN_HASH, null).isNullOrBlank())
    }

    fun observePinEnabled(): StateFlow<Boolean> = pinEnabledFlow.asStateFlow()

    fun isPinEnabledSync(): Boolean = !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()

    suspend fun setPin(pin: String) = withContext(Dispatchers.IO) {
        val cleaned = pin.trim()
        require(PinHashHelper.isValidPinFormat(cleaned)) {
            "PIN 4 ila 6 haneli rakamlardan oluşmalıdır."
        }
        val saltHex = PinHashHelper.generateSaltHex()
        val hashHex = PinHashHelper.hashPin(cleaned, saltHex)
        prefs.edit()
            .putString(KEY_PIN_SALT, saltHex)
            .putString(KEY_PIN_HASH, hashHex)
            .apply()
        pinEnabledFlow.value = true
    }

    suspend fun verifyPin(pin: String): Boolean = withContext(Dispatchers.IO) {
        val saltHex = prefs.getString(KEY_PIN_SALT, null) ?: return@withContext false
        val storedHash = prefs.getString(KEY_PIN_HASH, null) ?: return@withContext false
        PinHashHelper.verifyHash(pin.trim(), saltHex, storedHash)
    }

    suspend fun clearPin() = withContext(Dispatchers.IO) {
        prefs.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .apply()
        pinEnabledFlow.value = false
    }

    private fun key(accountId: String, suffix: String): String = "acct_${accountId}_$suffix"

    private companion object {
        const val PREFS_FILE_NAME = "riven_secure_account_tokens"
        const val KEY_CURSEFORGE_API = "curseforge_user_api_key"
        const val KEY_PIN_SALT = "riven_pin_salt"
        const val KEY_PIN_HASH = "riven_pin_hash"
    }
}

object PinHashHelper {
    fun isValidPinFormat(pin: String): Boolean {
        val cleaned = pin.trim()
        return cleaned.length in 4..6 && cleaned.all { it.isDigit() }
    }

    fun generateSaltHex(): String {
        val salt = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        return salt.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, saltHex: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$saltHex:${pin.trim()}".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyHash(candidatePin: String, saltHex: String, storedHashHex: String): Boolean {
        val candidateHash = hashPin(candidatePin, saltHex)
        return java.security.MessageDigest.isEqual(
            storedHashHex.toByteArray(Charsets.UTF_8),
            candidateHash.toByteArray(Charsets.UTF_8)
        )
    }
}
