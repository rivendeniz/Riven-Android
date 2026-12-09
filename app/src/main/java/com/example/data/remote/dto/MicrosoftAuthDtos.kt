package com.example.data.remote.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class DeviceCodeResponseDto(
    @Json(name = "device_code") val deviceCode: String,
    @Json(name = "user_code") val userCode: String,
    @Json(name = "verification_uri") val verificationUri: String = "https://www.microsoft.com/link",
    @Json(name = "expires_in") val expiresIn: Int = 900,
    @Json(name = "interval") val interval: Int = 5,
    @Json(name = "message") val message: String = ""
)

@JsonClass(generateAdapter = true)
data class MicrosoftTokenResponseDto(
    @Json(name = "token_type") val tokenType: String,
    @Json(name = "scope") val scope: String = "",
    @Json(name = "expires_in") val expiresIn: Int,
    @Json(name = "access_token") val accessToken: String,
    @Json(name = "refresh_token") val refreshToken: String = ""
)

@JsonClass(generateAdapter = true)
data class MicrosoftOAuthErrorDto(
    @Json(name = "error") val error: String,
    @Json(name = "error_description") val errorDescription: String? = null
)
