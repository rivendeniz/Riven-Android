package com.example.domain.repository

import com.example.domain.model.Account
import com.example.domain.model.DeviceCodeSession
import com.example.domain.model.LauncherPreferences
import com.example.domain.model.MicrosoftAuthProgress
import kotlinx.coroutines.flow.Flow

/**
 * Hesap yönetimi, Microsoft OAuth2 kimlik doğrulama zinciri,
 * çevrimdışı hesap oluşturma ve başlatıcı tercihleri için repository sözleşmesi.
 */
interface AccountRepository {

    fun observeAccounts(): Flow<List<Account>>

    fun observeActiveAccount(): Flow<Account?>

    fun observePreferences(): Flow<LauncherPreferences>

    suspend fun addOfflineAccount(username: String): Result<Account>

    suspend fun startMicrosoftDeviceCodeFlow(clientIdOverride: String? = null): Result<DeviceCodeSession>

    fun pollAndCompleteMicrosoftAuth(
        session: DeviceCodeSession,
        clientIdOverride: String? = null
    ): Flow<MicrosoftAuthProgress>

    suspend fun refreshMicrosoftAccountToken(accountId: String): Result<Account>

    suspend fun switchActiveAccount(accountId: String): Result<Unit>

    suspend fun deleteAccount(accountId: String): Result<Unit>

    suspend fun recordPlayTime(accountId: String, addedMinutes: Long): Result<Unit>

    suspend fun updateDynamicColor(enabled: Boolean): Result<Unit>

    suspend fun updateAllocatedRam(ramMb: Int): Result<Unit>

    suspend fun updateCustomClientId(clientId: String): Result<Unit>

    suspend fun updateLastPlayedVersion(version: String, loader: String): Result<Unit>

    suspend fun updateAutoGcOptimization(enabled: Boolean): Result<Unit>

    suspend fun updateCustomJvmArgs(args: String): Result<Unit>

    suspend fun updateSelectedJavaOverride(majorVersion: Int?): Result<Unit>

    suspend fun updatePojavRenderer(rendererId: String): Result<Unit>

    suspend fun updateVirtualControlsJson(json: String): Result<Unit>

    suspend fun updateActiveInstance(instanceId: String, instanceDir: String?): Result<Unit>

    suspend fun updatePerformanceProfile(profileId: String): Result<Unit>

    suspend fun updateFpsOverlayEnabled(enabled: Boolean): Result<Unit>

    suspend fun updateAppLanguage(languageCode: String): Result<Unit>

    suspend fun updateWifiOnlyDownloads(enabled: Boolean): Result<Unit>
}
