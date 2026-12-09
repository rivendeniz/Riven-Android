package com.example.data.remote.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class XboxLiveAuthRequestDto(
    @Json(name = "Properties") val properties: XboxLiveAuthPropertiesDto,
    @Json(name = "RelyingParty") val relyingParty: String = "http://auth.xboxlive.com",
    @Json(name = "TokenType") val tokenType: String = "JWT"
)

@JsonClass(generateAdapter = true)
data class XboxLiveAuthPropertiesDto(
    @Json(name = "AuthMethod") val authMethod: String = "RPS",
    @Json(name = "SiteName") val siteName: String = "user.auth.xboxlive.com",
    @Json(name = "RpsTicket") val rpsTicket: String
)

@JsonClass(generateAdapter = true)
data class XstsAuthRequestDto(
    @Json(name = "Properties") val properties: XstsAuthPropertiesDto,
    @Json(name = "RelyingParty") val relyingParty: String = "rp://api.minecraftservices.com/",
    @Json(name = "TokenType") val tokenType: String = "JWT"
)

@JsonClass(generateAdapter = true)
data class XstsAuthPropertiesDto(
    @Json(name = "SandboxId") val sandboxId: String = "RETAIL",
    @Json(name = "UserTokens") val userTokens: List<String>
)

@JsonClass(generateAdapter = true)
data class XboxTokenResponseDto(
    @Json(name = "IssueInstant") val issueInstant: String? = null,
    @Json(name = "NotAfter") val notAfter: String? = null,
    @Json(name = "Token") val token: String,
    @Json(name = "DisplayClaims") val displayClaims: XboxDisplayClaimsDto
)

@JsonClass(generateAdapter = true)
data class XboxDisplayClaimsDto(
    @Json(name = "xui") val xui: List<XboxXuiClaimDto>
)

@JsonClass(generateAdapter = true)
data class XboxXuiClaimDto(
    @Json(name = "uhs") val uhs: String
)

@JsonClass(generateAdapter = true)
data class XstsErrorResponseDto(
    @Json(name = "XErr") val xErr: Long? = null,
    @Json(name = "Message") val message: String? = null
)
