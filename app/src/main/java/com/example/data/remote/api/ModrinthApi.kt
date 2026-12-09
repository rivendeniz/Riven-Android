package com.example.data.remote.api

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Modrinth v2 REST API (https://api.modrinth.com/v2/).
 */
interface ModrinthApi {

    @GET("search")
    suspend fun searchProjectsRaw(
        @Query("query") query: String,
        @Query("facets") facets: String?,
        @Query("index") index: String = "downloads",
        @Query("limit") limit: Int = 100,
        @Query("offset") offset: Int = 0
    ): Response<ResponseBody>

    @GET("project/{id}")
    suspend fun getProjectRaw(
        @Path("id") idOrSlug: String
    ): Response<ResponseBody>

    @GET("project/{id}/version")
    suspend fun getProjectVersionsRaw(
        @Path("id") idOrSlug: String,
        @Query("loaders") loadersJson: String? = null,
        @Query("game_versions") gameVersionsJson: String? = null
    ): Response<ResponseBody>

    @GET("version/{id}")
    suspend fun getVersionRaw(
        @Path("id") versionId: String
    ): Response<ResponseBody>
}
