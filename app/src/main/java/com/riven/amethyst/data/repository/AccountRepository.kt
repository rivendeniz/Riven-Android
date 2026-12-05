package com.riven.amethyst.data.repository

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.riven.amethyst.data.dao.AccountDao
import com.riven.amethyst.data.entity.AccountEntity
import kotlinx.coroutines.flow.Flow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class AccountRepository(
    private val dao: AccountDao,
    private val context: Context
) {

    companion object {
        private const val KEYSTORE_ALIAS = "riven_account_keys"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val AES_GCM = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH = 128
    }

    private val cipher: Cipher by lazy { initCipher() }

    private fun initCipher(): Cipher {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        
        var secretKey: SecretKey? = keyStore.getKey(KEYSTORE_ALIAS, null) as SecretKey?
        
        if (secretKey == null) {
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGenerator.init(spec)
            secretKey = keyGenerator.generateKey()
        }
        
        return Cipher.getInstance(AES_GCM).apply { init(Cipher.ENCRYPT_MODE, secretKey) }
    }

    private fun encrypt(data: String): String {
        return try {
            val iv = ByteArray(12)
            java.security.SecureRandom().nextBytes(iv)
            val cipher = Cipher.getInstance(AES_GCM)
            val secretKey = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                .getKey(KEYSTORE_ALIAS, null) as SecretKey
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH, iv))
            
            val encrypted = cipher.doFinal(data.toByteArray())
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (e: Exception) {
            // Fallback to plaintext if encryption fails (shouldn't happen)
            data
        }
    }

    private fun decrypt(data: String): String {
        return try {
            val combined = Base64.decode(data, Base64.NO_WRAP)
            val iv = combined.copyOfRange(0, 12)
            val encrypted = combined.copyOfRange(12, combined.size)
            
            val cipher = Cipher.getInstance(AES_GCM)
            val secretKey = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                .getKey(KEYSTORE_ALIAS, null) as SecretKey
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH, iv))
            
            String(cipher.doFinal(encrypted))
        } catch (e: Exception) {
            // Return as-is if decryption fails (plaintext fallback)
            data
        }
    }

    // Store account with encrypted sensitive fields
    suspend fun create(account: AccountEntity) {
        val encrypted = encryptAccount(account)
        dao.insert(encrypted)
    }

    suspend fun update(account: AccountEntity) {
        val encrypted = encryptAccount(account)
        dao.update(encrypted)
    }

    private fun encryptAccount(account: AccountEntity): AccountEntity {
        return if (account.type == "microsoft") {
            account.copy(
                accessToken = account.accessToken?.let { encrypt(it) },
                refreshToken = account.refreshToken?.let { encrypt(it) },
                clientId = account.clientId?.let { encrypt(it) }
            )
        } else {
            account
        }
    }

    private fun decryptAccount(account: AccountEntity): AccountEntity {
        return if (account.type == "microsoft") {
            account.copy(
                accessToken = account.accessToken?.let { decrypt(it) },
                refreshToken = account.refreshToken?.let { decrypt(it) },
                clientId = account.clientId?.let { decrypt(it) }
            )
        } else {
            account
        }
    }

    suspend fun delete(id: String) {
        dao.delete(id)
    }

    suspend fun getById(id: String): AccountEntity? {
        return dao.getById(id)?.let { decryptAccount(it) }
    }

    fun getAll(): Flow<List<AccountEntity>> {
        return dao.getAll().map { list -> list.map { decryptAccount(it) } }
    }

    fun getByType(type: String): Flow<List<AccountEntity>> {
        return dao.getByType(type).map { list -> list.map { decryptAccount(it) } }
    }

    suspend fun getPrimary(): AccountEntity? {
        return dao.getPrimary()?.let { decryptAccount(it) }
    }

    suspend fun getByUsername(username: String, type: String): AccountEntity? {
        return dao.getByUsername(username, type)?.let { decryptAccount(it) }
    }

    suspend fun setPrimary(id: String) {
        dao.setPrimary(id)
    }

    suspend fun updateLastUsed(id: String) {
        dao.updateLastUsed(id, System.currentTimeMillis())
    }

    suspend fun getMicrosoftCount(): Int = dao.getMicrosoftCount()
    suspend fun getOfflineCount(): Int = dao.getOfflineCount()

    // Create offline account
    suspend fun createOffline(username: String): AccountEntity {
        val account = AccountEntity.createOffline(username)
        dao.insert(account)
        return account
    }

    // Create Microsoft account from auth result
    suspend fun createMicrosoft(
        username: String,
        displayName: String,
        uuid: String,
        xuid: String,
        accessToken: String,
        refreshToken: String,
        clientId: String,
        expiresIn: Long,
        skinUrl: String? = null,
        skinVariant: String? = null,
        capeUrl: String? = null
    ): AccountEntity {
        val account = AccountEntity(
            id = uuid,
            type = "microsoft",
            username = username,
            displayName = displayName,
            uuid = uuid,
            xuid = xuid,
            accessToken = accessToken,
            refreshToken = refreshToken,
            clientId = clientId,
            tokenExpiresAt = System.currentTimeMillis() + expiresIn,
            skinUrl = skinUrl,
            skinVariant = skinVariant,
            capeUrl = capeUrl,
            isPrimary = (dao.getMicrosoftCount() == 0)
        )
        create(account)
        return account
    }
}