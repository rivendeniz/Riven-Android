package com.example.data.remote.api

import com.example.data.remote.dto.MinecraftEntitlementsResponseDto
import com.example.data.remote.dto.MinecraftLoginResponseDto
import com.example.data.remote.dto.MinecraftLoginWithXboxRequestDto
import com.example.data.remote.dto.MinecraftProfileResponseDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * Resmi Minecraft Services kimlik doğrulama, sahiplik ve profil API uç noktaları.
 */
interface MinecraftServicesApi {

    @Headers("Content-Type: application/json", "Accept: application/json")
    @POST("authentication/login_with_xbox")
    suspend fun loginWithXbox(
        @Body request: MinecraftLoginWithXboxRequestDto
    ): Response<MinecraftLoginResponseDto>

    @GET("entitlements/mcstore")
    suspend fun checkEntitlements(
        @Header("Authorization") bearerToken: String
    ): Response<MinecraftEntitlementsResponseDto>

    @GET("minecraft/profile")
    suspend fun getProfile(
        @Header("Authorization") bearerToken: String
    ): Response<MinecraftProfileResponseDto>
}
