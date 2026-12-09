package com.example.data.repository

import com.example.BuildConfig
import com.example.data.local.datastore.LauncherPreferencesDataStore
import com.example.data.local.db.dao.AccountDao
import com.example.data.local.db.entity.AccountEntity
import com.example.data.local.security.SecureTokenStorage
import com.example.data.remote.api.MicrosoftAuthApi
import com.example.data.remote.api.MinecraftServicesApi
import com.example.data.remote.api.XboxLiveApi
import com.example.data.remote.dto.MicrosoftOAuthErrorDto
import com.example.data.remote.dto.MinecraftLoginWithXboxRequestDto
import com.example.data.remote.dto.XboxLiveAuthPropertiesDto
import com.example.data.remote.dto.XboxLiveAuthRequestDto
import com.example.data.remote.dto.XstsAuthPropertiesDto
import com.example.data.remote.dto.XstsAuthRequestDto
import com.example.data.remote.dto.XstsErrorResponseDto
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.DeviceCodeSession
import com.example.domain.model.LauncherPreferences
import com.example.domain.model.MicrosoftAuthProgress
import com.example.domain.model.OfflineUuidGenerator
import com.example.domain.repository.AccountRepository
import com.squareup.moshi.Moshi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hesap ve kimlik doğrulama katmanının ana repository uygulaması.
 * - Microsoft OAuth2 Device Code Flow + Xbox Live + XSTS + Minecraft Services zinciri
 * - Çevrimdışı hesap (OfflinePlayer MD5 UUID)
 * - Room (çoklu hesap) + EncryptedSharedPreferences (şifreli token) + DataStore (ayarlar)
 */
@Singleton
class AccountRepositoryImpl @Inject constructor(
    private val accountDao: AccountDao,
    private val preferencesDataStore: LauncherPreferencesDataStore,
    private val secureTokenStorage: SecureTokenStorage,
    private val microsoftAuthApi: MicrosoftAuthApi,
    private val xboxLiveApi: XboxLiveApi,
    private val minecraftServicesApi: MinecraftServicesApi,
    private val moshi: Moshi
) : AccountRepository {

    override fun observeAccounts(): Flow<List<Account>> =
        accountDao.observeAllAccounts().map { list -> list.map { it.toDomain() } }

    override fun observeActiveAccount(): Flow<Account?> =
        accountDao.observeActiveAccount().map { it?.toDomain() }

    override fun observePreferences(): Flow<LauncherPreferences> =
        preferencesDataStore.preferencesFlow

    override suspend fun addOfflineAccount(username: String): Result<Account> = runCatching {
        val trimmed = username.trim()
        val uuid = OfflineUuidGenerator.generate(trimmed)
        val now = System.currentTimeMillis()
        val accountId = "offline_${trimmed.lowercase()}"

        val existing = accountDao.getAccountById(accountId)
        val account = Account(
            id = accountId,
            username = trimmed,
            uuid = uuid,
            type = AccountType.OFFLINE,
            skinUrl = null,
            playTimeMinutes = existing?.playTimeMinutes ?: 0L,
            isActive = true,
            createdAt = existing?.createdAt ?: now,
            lastUsedAt = now,
            tokenExpiresAt = null
        )

        accountDao.upsertAndActivate(AccountEntity.fromDomain(account))
        preferencesDataStore.setActiveAccountId(account.id)
        account
    }

    override suspend fun startMicrosoftDeviceCodeFlow(clientIdOverride: String?): Result<DeviceCodeSession> =
        runCatching {
            val clientId = resolveClientId(clientIdOverride)
            val response = microsoftAuthApi.requestDeviceCode(clientId = clientId)
            if (!response.isSuccessful) {
                val errorMsg = parseMicrosoftError(response.errorBody()?.string())
                    ?: "Microsoft Device Code isteği başarısız oldu (${response.code()})."
                throw IllegalStateException(errorMsg)
            }
            val body = response.body()
                ?: throw IllegalStateException("Microsoft sunucusundan boş yanıt döndü.")

            DeviceCodeSession(
                deviceCode = body.deviceCode,
                userCode = body.userCode,
                verificationUri = body.verificationUri,
                expiresInSeconds = body.expiresIn,
                intervalSeconds = body.interval.coerceAtLeast(3),
                message = body.message
            )
        }

    override fun pollAndCompleteMicrosoftAuth(
        session: DeviceCodeSession,
        clientIdOverride: String?
    ): Flow<MicrosoftAuthProgress> = flow {
        emit(MicrosoftAuthProgress.WaitingForUser(session))

        val clientId = try {
            resolveClientId(clientIdOverride)
        } catch (e: Exception) {
            emit(MicrosoftAuthProgress.Error(e.message ?: "Client ID yapılandırılmamış."))
            return@flow
        }

        val deadlineMs = System.currentTimeMillis() + session.expiresInSeconds * 1000L
        var pollIntervalSeconds = session.intervalSeconds.coerceAtLeast(3)
        var msTokenDto = null as com.example.data.remote.dto.MicrosoftTokenResponseDto?

        while (System.currentTimeMillis() < deadlineMs) {
            delay(pollIntervalSeconds * 1000L)

            val tokenResponse = try {
                microsoftAuthApi.pollToken(
                    clientId = clientId,
                    deviceCode = session.deviceCode
                )
            } catch (e: Exception) {
                emit(
                    MicrosoftAuthProgress.Error(
                        "Ağ bağlantısı hatası: ${e.localizedMessage ?: "Bilinmeyen hata"}"
                    )
                )
                return@flow
            }

            if (tokenResponse.isSuccessful) {
                msTokenDto = tokenResponse.body()
                break
            }

            val rawError = tokenResponse.errorBody()?.string()
            val oauthError = parseMicrosoftErrorDto(rawError)
            when (oauthError?.error) {
                "authorization_pending" -> continue
                "slow_down" -> {
                    pollIntervalSeconds += 5
                    continue
                }
                "expired_token" -> {
                    emit(MicrosoftAuthProgress.Error("Doğrulama kodunun süresi doldu. Lütfen tekrar deneyin."))
                    return@flow
                }
                "authorization_declined" -> {
                    emit(MicrosoftAuthProgress.Error("Microsoft oturum açma isteği reddedildi."))
                    return@flow
                }
                else -> {
                    emit(
                        MicrosoftAuthProgress.Error(
                            oauthError?.errorDescription
                                ?: "Microsoft yetkilendirme hatası (${tokenResponse.code()})."
                        )
                    )
                    return@flow
                }
            }
        }

        if (msTokenDto == null) {
            emit(MicrosoftAuthProgress.Error("Oturum açma zaman aşımına uğradı."))
            return@flow
        }

        try {
            // Adım 1: Xbox Live kimlik doğrulaması (Live v1 MBI_SSL token için "t=" öneki)
            emit(MicrosoftAuthProgress.ExchangingXboxLive)
            val xblResponse = xboxLiveApi.authenticateXboxLive(
                request = XboxLiveAuthRequestDto(
                    properties = XboxLiveAuthPropertiesDto(
                        rpsTicket = "t=${msTokenDto.accessToken}"
                    )
                )
            )
            if (!xblResponse.isSuccessful || xblResponse.body() == null) {
                throw IllegalStateException("Xbox Live kimlik doğrulaması başarısız (${xblResponse.code()}).")
            }
            val xblBody = xblResponse.body()!!
            val userHash = xblBody.displayClaims.xui.firstOrNull()?.uhs
                ?: throw IllegalStateException("Xbox kullanıcı hash bilgisi (uhs) alınamadı.")

            // Adım 2: XSTS jetonu alma
            emit(MicrosoftAuthProgress.ExchangingXsts)
            val xstsResponse = xboxLiveApi.authorizeXsts(
                request = XstsAuthRequestDto(
                    properties = XstsAuthPropertiesDto(
                        userTokens = listOf(xblBody.token)
                    )
                )
            )
            if (!xstsResponse.isSuccessful || xstsResponse.body() == null) {
                throw IllegalStateException(
                    parseXstsError(xstsResponse.errorBody()?.string(), xstsResponse.code())
                )
            }
            val xstsToken = xstsResponse.body()!!.token

            // Adım 3: Minecraft Services ile Xbox üzerinden oturum açma
            emit(MicrosoftAuthProgress.LoggingIntoMinecraft)
            val mcLoginResponse = minecraftServicesApi.loginWithXbox(
                MinecraftLoginWithXboxRequestDto(
                    identityToken = "XBL3.0 x=$userHash;$xstsToken"
                )
            )
            if (!mcLoginResponse.isSuccessful || mcLoginResponse.body() == null) {
                throw IllegalStateException("Minecraft oturum anahtarı alınamadı (${mcLoginResponse.code()}).")
            }
            val mcLoginBody = mcLoginResponse.body()!!
            val mcBearer = "Bearer ${mcLoginBody.accessToken}"

            // Adım 4: Minecraft Java Edition sahiplik doğrulaması
            emit(MicrosoftAuthProgress.CheckingEntitlement)
            val entitlementsResponse = minecraftServicesApi.checkEntitlements(mcBearer)
            if (entitlementsResponse.isSuccessful) {
                val items = entitlementsResponse.body()?.items.orEmpty()
                if (items.isEmpty()) {
                    throw IllegalStateException("Bu Microsoft hesabında Minecraft: Java Edition lisansı bulunamadı.")
                }
            }

            // Adım 5: Profil ve aktif skin URL bilgisini çekme
            emit(MicrosoftAuthProgress.FetchingProfile)
            val profileResponse = minecraftServicesApi.getProfile(mcBearer)
            if (!profileResponse.isSuccessful || profileResponse.body() == null) {
                throw IllegalStateException("Minecraft profili alınamadı (${profileResponse.code()}).")
            }
            val profile = profileResponse.body()!!
            val formattedUuid = formatDashedUuid(profile.id)
            val activeSkinUrl = profile.skins.firstOrNull {
                it.state.equals("ACTIVE", ignoreCase = true)
            }?.url ?: profile.skins.firstOrNull()?.url

            val now = System.currentTimeMillis()
            val expiresAt = now + mcLoginBody.expiresIn * 1000L
            val accountId = "ms_${profile.id.lowercase()}"
            val existing = accountDao.getAccountById(accountId)

            val account = Account(
                id = accountId,
                username = profile.name,
                uuid = formattedUuid,
                type = AccountType.MICROSOFT,
                skinUrl = activeSkinUrl,
                playTimeMinutes = existing?.playTimeMinutes ?: 0L,
                isActive = true,
                createdAt = existing?.createdAt ?: now,
                lastUsedAt = now,
                tokenExpiresAt = expiresAt
            )

            // Tokenları EncryptedSharedPreferences içine şifreli kaydet
            secureTokenStorage.saveTokens(
                accountId = account.id,
                tokens = SecureTokenStorage.StoredTokens(
                    msAccessToken = msTokenDto.accessToken,
                    msRefreshToken = msTokenDto.refreshToken,
                    mcAccessToken = mcLoginBody.accessToken,
                    xblUserHash = userHash,
                    mcTokenExpiresAt = expiresAt
                )
            )
            accountDao.upsertAndActivate(AccountEntity.fromDomain(account))
            preferencesDataStore.setActiveAccountId(account.id)

            emit(MicrosoftAuthProgress.Completed(account))
        } catch (e: Exception) {
            emit(
                MicrosoftAuthProgress.Error(
                    e.message ?: "Kimlik doğrulama zinciri tamamlanamadı."
                )
            )
        }
    }

    override suspend fun refreshMicrosoftAccountToken(accountId: String): Result<Account> = runCatching {
        val existingEntity = accountDao.getAccountById(accountId)
            ?: throw IllegalStateException("Hesap bulunamadı.")
        if (existingEntity.accountType != AccountType.MICROSOFT.name) {
            return@runCatching existingEntity.toDomain()
        }

        val storedTokens = secureTokenStorage.getTokens(accountId)
            ?: throw IllegalStateException("Kayıtlı şifreli oturum anahtarı bulunamadı. Lütfen yeniden giriş yapın.")
        if (storedTokens.msRefreshToken.isBlank()) {
            throw IllegalStateException("Yenileme jetonu (refresh_token) eksik.")
        }

        val clientId = resolveClientId(null)
        val refreshResp = microsoftAuthApi.refreshToken(
            clientId = clientId,
            refreshToken = storedTokens.msRefreshToken
        )
        if (!refreshResp.isSuccessful || refreshResp.body() == null) {
            throw IllegalStateException("Microsoft oturumu yenilenemedi (${refreshResp.code()}).")
        }
        val newMsToken = refreshResp.body()!!

        val xblResp = xboxLiveApi.authenticateXboxLive(
            request = XboxLiveAuthRequestDto(
                properties = XboxLiveAuthPropertiesDto(rpsTicket = "t=${newMsToken.accessToken}")
            )
        )
        val xblBody = xblResp.body()
            ?: throw IllegalStateException("Xbox Live yenileme başarısız.")
        val uhs = xblBody.displayClaims.xui.firstOrNull()?.uhs
            ?: throw IllegalStateException("Xbox uhs alınamadı.")

        val xstsResp = xboxLiveApi.authorizeXsts(
            request = XstsAuthRequestDto(
                properties = XstsAuthPropertiesDto(userTokens = listOf(xblBody.token))
            )
        )
        val xstsBody = xstsResp.body()
            ?: throw IllegalStateException("XSTS yenileme başarısız.")

        val mcLoginResp = minecraftServicesApi.loginWithXbox(
            MinecraftLoginWithXboxRequestDto(identityToken = "XBL3.0 x=$uhs;${xstsBody.token}")
        )
        val mcBody = mcLoginResp.body()
            ?: throw IllegalStateException("Minecraft oturum yenileme başarısız.")

        val now = System.currentTimeMillis()
        val expiresAt = now + mcBody.expiresIn * 1000L

        secureTokenStorage.saveTokens(
            accountId = accountId,
            tokens = SecureTokenStorage.StoredTokens(
                msAccessToken = newMsToken.accessToken,
                msRefreshToken = newMsToken.refreshToken.ifBlank { storedTokens.msRefreshToken },
                mcAccessToken = mcBody.accessToken,
                xblUserHash = uhs,
                mcTokenExpiresAt = expiresAt
            )
        )

        val updatedEntity = existingEntity.copy(
            lastUsedAt = now,
            tokenExpiresAt = expiresAt
        )
        accountDao.upsertAccount(updatedEntity)
        updatedEntity.toDomain()
    }

    override suspend fun switchActiveAccount(accountId: String): Result<Unit> = runCatching {
        accountDao.switchActiveAccount(accountId, System.currentTimeMillis())
        preferencesDataStore.setActiveAccountId(accountId)
    }

    override suspend fun deleteAccount(accountId: String): Result<Unit> = runCatching {
        val target = accountDao.getAccountById(accountId)
        accountDao.deleteAccountById(accountId)
        secureTokenStorage.clearTokens(accountId)

        if (target?.isActive == true) {
            val next = accountDao.getMostRecentAccount()
            if (next != null) {
                accountDao.switchActiveAccount(next.id, System.currentTimeMillis())
                preferencesDataStore.setActiveAccountId(next.id)
            } else {
                preferencesDataStore.setActiveAccountId(null)
            }
        }
    }

    override suspend fun recordPlayTime(accountId: String, addedMinutes: Long): Result<Unit> =
        runCatching {
            if (addedMinutes > 0) {
                accountDao.addPlayTime(accountId, addedMinutes, System.currentTimeMillis())
            }
        }

    override suspend fun updateDynamicColor(enabled: Boolean): Result<Unit> = runCatching {
        preferencesDataStore.setDynamicColorEnabled(enabled)
    }

    override suspend fun updateAllocatedRam(ramMb: Int): Result<Unit> = runCatching {
        preferencesDataStore.setAllocatedRamMb(ramMb)
    }

    override suspend fun updateCustomClientId(clientId: String): Result<Unit> = runCatching {
        preferencesDataStore.setCustomMicrosoftClientId(clientId)
    }

    override suspend fun updateLastPlayedVersion(version: String, loader: String): Result<Unit> =
        runCatching {
            preferencesDataStore.setLastPlayedVersion(version, loader)
        }

    override suspend fun updateAutoGcOptimization(enabled: Boolean): Result<Unit> = runCatching {
        preferencesDataStore.setAutoGcOptimization(enabled)
    }

    override suspend fun updateCustomJvmArgs(args: String): Result<Unit> = runCatching {
        preferencesDataStore.setCustomJvmArgs(args)
    }

    override suspend fun updateSelectedJavaOverride(majorVersion: Int?): Result<Unit> = runCatching {
        preferencesDataStore.setSelectedJavaOverride(majorVersion)
    }

    override suspend fun updatePojavRenderer(rendererId: String): Result<Unit> = runCatching {
        preferencesDataStore.setPojavRenderer(rendererId)
    }

    override suspend fun updateVirtualControlsJson(json: String): Result<Unit> = runCatching {
        preferencesDataStore.setVirtualControlsJson(json)
    }

    override suspend fun updateActiveInstance(instanceId: String, instanceDir: String?): Result<Unit> =
        runCatching {
            preferencesDataStore.setActiveInstance(instanceId, instanceDir)
        }

    override suspend fun updatePerformanceProfile(profileId: String): Result<Unit> = runCatching {
        preferencesDataStore.setPerformanceProfile(profileId)
    }

    override suspend fun updateFpsOverlayEnabled(enabled: Boolean): Result<Unit> = runCatching {
        preferencesDataStore.setFpsOverlayEnabled(enabled)
    }

    override suspend fun updateAppLanguage(languageCode: String): Result<Unit> = runCatching {
        preferencesDataStore.setAppLanguage(languageCode)
    }

    override suspend fun updateWifiOnlyDownloads(enabled: Boolean): Result<Unit> = runCatching {
        preferencesDataStore.setWifiOnlyDownloads(enabled)
    }

    private suspend fun resolveClientId(clientIdOverride: String?): String {
        val override = clientIdOverride?.trim().orEmpty()
        if (override.isNotEmpty()) return override

        val saved = preferencesDataStore.preferencesFlow.first().customMicrosoftClientId.trim()
        if (saved.isNotEmpty()) return saved

        val buildConfigId = BuildConfig.MS_CLIENT_ID.trim()
        if (buildConfigId.isNotEmpty()) return buildConfigId

        return MicrosoftAuthApi.DEFAULT_LIVE_CLIENT_ID
    }

    private fun parseMicrosoftErrorDto(rawJson: String?): MicrosoftOAuthErrorDto? {
        if (rawJson.isNullOrBlank()) return null
        return runCatching {
            moshi.adapter(MicrosoftOAuthErrorDto::class.java).fromJson(rawJson)
        }.getOrNull()
    }

    private fun parseMicrosoftError(rawJson: String?): String? {
        val dto = parseMicrosoftErrorDto(rawJson) ?: return null
        return dto.errorDescription?.substringBefore("\r\n") ?: dto.error
    }

    private fun parseXstsError(rawJson: String?, statusCode: Int): String {
        val dto = rawJson?.let {
            runCatching { moshi.adapter(XstsErrorResponseDto::class.java).fromJson(it) }.getOrNull()
        }
        return when (dto?.xErr) {
            2148916233L -> "Bu Microsoft hesabına bağlı bir Xbox profili bulunamadı."
            2148916235L -> "Xbox Live bu bölgede kullanılamıyor."
            2148916238L -> "Çocuk hesabı tespit edildi; aile grubu onayı gerekiyor."
            else -> "XSTS doğrulaması başarısız ($statusCode)."
        }
    }

    private fun formatDashedUuid(rawUuid: String): String {
        val clean = rawUuid.replace("-", "")
        if (clean.length != 32) return rawUuid
        return "${clean.substring(0, 8)}-${clean.substring(8, 12)}-${clean.substring(12, 16)}-${clean.substring(16, 20)}-${clean.substring(20, 32)}"
    }
}
