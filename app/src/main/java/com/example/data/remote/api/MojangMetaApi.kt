package com.example.data.remote.api

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Url

/**
 * Mojang piston-meta sürüm manifesti ve sürüm JSON dosyaları için ağ istemcisi.
 */
interface MojangMetaApi {

    @GET("mc/game/version_manifest_v2.json")
    suspend fun getVersionManifestRaw(): Response<ResponseBody>

    @GET
    suspend fun downloadTextRaw(@Url url: String): Response<ResponseBody>
}
