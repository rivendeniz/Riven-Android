package com.example.data.remote.api

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * CurseForge Core v1 REST API (https://api.curseforge.com/v1/).
 * `x-api-key` başlığı NetworkModule üzerinden BuildConfig.CURSEFORGE_API_KEY ile enjekte edilir.
 */
interface CurseForgeApi {

    @GET("mods/search")
    suspend fun searchModsRaw(
        @Query("gameId") gameId: Int = 432,
        @Query("classId") classId: Int = 6, // 6 = Mods, 4471 = Modpacks
        @Query("searchFilter") searchFilter: String? = null,
        @Query("gameVersion") gameVersion: String? = null,
        @Query("modLoaderType") modLoaderType: Int? = null,
        @Query("categoryId") categoryId: Int? = null,
        @Query("sortField") sortField: Int = 2, // Popularity
        @Query("sortOrder") sortOrder: String = "desc",
        @Query("index") index: Int = 0,
        @Query("pageSize") pageSize: Int = 50
    ): Response<ResponseBody>

    @GET("mods/{modId}")
    suspend fun getModRaw(
        @Path("modId") modId: Long
    ): Response<ResponseBody>

    @GET("mods/{modId}/files")
    suspend fun getModFilesRaw(
        @Path("modId") modId: Long,
        @Query("gameVersion") gameVersion: String? = null,
        @Query("modLoaderType") modLoaderType: Int? = null
    ): Response<ResponseBody>

    @GET("mods/{modId}/files/{fileId}")
    suspend fun getModFileRaw(
        @Path("modId") modId: Long,
        @Path("fileId") fileId: Long
    ): Response<ResponseBody>

    @GET("mods/{modId}/files/{fileId}/download-url")
    suspend fun getModFileDownloadUrlRaw(
        @Path("modId") modId: Long,
        @Path("fileId") fileId: Long
    ): Response<ResponseBody>
}
