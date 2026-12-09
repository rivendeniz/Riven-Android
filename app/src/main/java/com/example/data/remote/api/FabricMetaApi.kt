package com.example.data.remote.api

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * Resmi Fabric Meta API (https://meta.fabricmc.net/v2/) — Fabric loader sürümleri ve
 * Mojang uyumlu profil JSON üretimi için.
 */
interface FabricMetaApi {

    @GET("versions/loader/{gameVersion}")
    suspend fun getLoaderVersionsRaw(
        @Path("gameVersion") gameVersion: String
    ): Response<ResponseBody>

    @GET("versions/loader/{gameVersion}/{loaderVersion}/profile/json")
    suspend fun getProfileJsonRaw(
        @Path("gameVersion") gameVersion: String,
        @Path("loaderVersion") loaderVersion: String
    ): Response<ResponseBody>
}
