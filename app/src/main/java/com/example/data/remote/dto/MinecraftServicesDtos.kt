package com.example.data.remote.dto

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class MinecraftLoginWithXboxRequestDto(
    @Json(name = "identityToken") val identityToken: String
)

@JsonClass(generateAdapter = true)
data class MinecraftLoginResponseDto(
    @Json(name = "username") val username: String? = null,
    @Json(name = "access_token") val accessToken: String,
    @Json(name = "expires_in") val expiresIn: Int
)

@JsonClass(generateAdapter = true)
data class MinecraftEntitlementsResponseDto(
    @Json(name = "items") val items: List<MinecraftEntitlementItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MinecraftEntitlementItemDto(
    @Json(name = "name") val name: String,
    @Json(name = "signature") val signature: String? = null
)

@JsonClass(generateAdapter = true)
data class MinecraftProfileResponseDto(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "skins") val skins: List<MinecraftSkinDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MinecraftSkinDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "state") val state: String = "",
    @Json(name = "url") val url: String = "",
    @Json(name = "variant") val variant: String = "CLASSIC"
)
