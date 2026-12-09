package com.example.data.remote.api

import com.example.data.remote.dto.XboxLiveAuthRequestDto
import com.example.data.remote.dto.XboxTokenResponseDto
import com.example.data.remote.dto.XstsAuthRequestDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Url

/**
 * Xbox Live User Authenticate ve XSTS Authorize servis uç noktaları.
 */
interface XboxLiveApi {

    @Headers("Content-Type: application/json", "Accept: application/json")
    @POST
    suspend fun authenticateXboxLive(
        @Url url: String = "https://user.auth.xboxlive.com/user/authenticate",
        @Body request: XboxLiveAuthRequestDto
    ): Response<XboxTokenResponseDto>

    @Headers("Content-Type: application/json", "Accept: application/json")
    @POST
    suspend fun authorizeXsts(
        @Url url: String = "https://xsts.auth.xboxlive.com/xsts/authorize",
        @Body request: XstsAuthRequestDto
    ): Response<XboxTokenResponseDto>
}
