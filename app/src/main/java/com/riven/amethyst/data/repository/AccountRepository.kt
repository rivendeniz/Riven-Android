package com.riven.amethyst.data.repository

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.riven.amethyst.data.dao.AccountDao
import com.riven.amethyst.data.entity.AccountEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class AccountRepository(private val dao: AccountDao, private val context: Context) {
    companion object {
        private const val ALIAS = "riven_account_keys"
        private const val KEYSTORE = "AndroidKeyStore"
        private const val AES_GCM = "AES/GCM/NoPadding"
        private const val TAG_LEN = 128
    }
    private val cipher: Cipher by lazy { initCipher() }

    private fun initCipher(): Cipher {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        var key = ks.getKey(ALIAS, null) as SecretKey?
        if (key == null) {
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply {
                init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true).build())
                key = generateKey()
            }
        }
        return Cipher.getInstance(AES_GCM).apply { init(Cipher.ENCRYPT_MODE, key!!) }
    }

    private fun encrypt(data: String): String = try {
        val iv = ByteArray(12); java.security.SecureRandom().nextBytes(iv)
        val c = Cipher.getInstance(AES_GCM)
        val k = KeyStore.getInstance(KEYSTORE).apply { load(null) }.getKey(ALIAS, null) as SecretKey
        c.init(Cipher.ENCRYPT_MODE, k, GCMParameterSpec(TAG_LEN, iv))
        val enc = c.doFinal(data.toByteArray())
        val combined = ByteArray(iv.size + enc.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(enc, 0, combined, iv.size, enc.size)
        Base64.encodeToString(combined, Base64.NO_WRAP)
    } catch (e: Exception) { data }

    private fun decrypt(data: String): String = try {
        val combined = Base64.decode(data, Base64.NO_WRAP)
        val iv = combined.copyOfRange(0, 12)
        val enc = combined.copyOfRange(12, combined.size)
        val c = Cipher.getInstance(AES_GCM)
        val k = KeyStore.getInstance(KEYSTORE).apply { load(null) }.getKey(ALIAS, null) as SecretKey
        c.init(Cipher.DECRYPT_MODE, k, GCMParameterSpec(TAG_LEN, iv))
        String(c.doFinal(enc))
    } catch (e: Exception) { data }

    private fun encryptAccount(a: AccountEntity) = if (a.type == "microsoft") a.copy(
        accessToken = a.accessToken?.let { encrypt(it) },
        refreshToken = a.refreshToken?.let { encrypt(it) },
        clientId = a.clientId?.let { encrypt(it) }
    ) else a

    private fun decryptAccount(a: AccountEntity) = if (a.type == "microsoft") a.copy(
        accessToken = a.accessToken?.let { decrypt(it) },
        refreshToken = a.refreshToken?.let { decrypt(it) },
        clientId = a.clientId?.let { decrypt(it) }
    ) else a

    suspend fun create(account: AccountEntity) { dao.insert(encryptAccount(account)) }
    suspend fun update(account: AccountEntity) { dao.update(encryptAccount(account)) }
    suspend fun delete(id: String) { dao.delete(id) }
    suspend fun getById(id: String): AccountEntity? = dao.getById(id)?.let { decryptAccount(it) }
    fun getAll(): Flow<List<AccountEntity>> = dao.getAll().map { it.map { decryptAccount(it) } }
    fun getByType(type: String): Flow<List<AccountEntity>> = dao.getByType(type).map { it.map { decryptAccount(it) } }
    suspend fun getPrimary(): AccountEntity? = dao.getPrimary()?.let { decryptAccount(it) }
    suspend fun getByUsername(username: String, type: String): AccountEntity? = dao.getByUsername(username, type)?.let { decryptAccount(it) }
    suspend fun setPrimary(id: String) { dao.setPrimary(id) }
    suspend fun updateLastUsed(id: String) { dao.updateLastUsed(id, System.currentTimeMillis()) }

    suspend fun createOffline(username: String): AccountEntity {
        val acc = AccountEntity.createOffline(username)
        dao.insert(acc)
        return acc
    }

    suspend fun createMicrosoft(username: String, displayName: String, uuid: String, xuid: String,
        accessToken: String, refreshToken: String, clientId: String, expiresIn: Long,
        skinUrl: String? = null, skinVariant: String? = null, capeUrl: String? = null): AccountEntity {
        val acc = AccountEntity(id = uuid, type = "microsoft", username = username, displayName = displayName,
            uuid = uuid, xuid = xuid, accessToken = accessToken, refreshToken = refreshToken,
            clientId = clientId, tokenExpiresAt = System.currentTimeMillis() + expiresIn,
            skinUrl = skinUrl, skinVariant = skinVariant, capeUrl = capeUrl, isPrimary = true)
        create(acc)
        return acc
    }
}