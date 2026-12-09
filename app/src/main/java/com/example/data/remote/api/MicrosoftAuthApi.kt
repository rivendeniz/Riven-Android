package com.example.data.remote.api

import com.example.data.remote.dto.DeviceCodeResponseDto
import com.example.data.remote.dto.MicrosoftTokenResponseDto
import retrofit2.Response
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST
import retrofit2.http.Url

/**
 * Microsoft Live OAuth2 v1 resmi Device Code Flow API servisi (`login.live.com`).
 * Özel Azure AD Client ID gerektirmeden doğrudan Xbox Live MBI_SSL kapsamıyla çalışır.
 */
interface MicrosoftAuthApi {

    @FormUrlEncoded
    @POST
    suspend fun requestDeviceCode(
        @Url url: String = "https://login.live.com/oauth20_devicecode.srf",
        @Field("client_id") clientId: String = DEFAULT_LIVE_CLIENT_ID,
        @Field("scope") scope: String = LIVE_XBOX_SCOPE,
        @Field("response_type") responseType: String = "device_code"
    ): Response<DeviceCodeResponseDto>

    @FormUrlEncoded
    @POST
    suspend fun pollToken(
        @Url url: String = "https://login.live.com/oauth20_token.srf",
        @Field("grant_type") grantType: String = "urn:ietf:params:oauth:grant-type:device_code",
        @Field("client_id") clientId: String = DEFAULT_LIVE_CLIENT_ID,
        @Field("device_code") deviceCode: String
    ): Response<MicrosoftTokenResponseDto>

    @FormUrlEncoded
    @POST
    suspend fun refreshToken(
        @Url url: String = "https://login.live.com/oauth20_token.srf",
        @Field("grant_type") grantType: String = "refresh_token",
        @Field("client_id") clientId: String = DEFAULT_LIVE_CLIENT_ID,
        @Field("refresh_token") refreshToken: String,
        @Field("scope") scope: String = LIVE_XBOX_SCOPE
    ): Response<MicrosoftTokenResponseDto>

    companion object {
        // Microsoft Live v1 Xbox/Minecraft genel istemci kimliği
        const val DEFAULT_LIVE_CLIENT_ID = "00000000441cc96b"
        const val LIVE_XBOX_SCOPE = "service::user.auth.xboxlive.com::MBI_SSL"
    }
}
