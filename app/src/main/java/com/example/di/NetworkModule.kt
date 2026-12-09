package com.example.di

import com.example.BuildConfig
import com.example.data.local.security.SecureTokenStorage
import com.example.data.remote.api.CurseForgeApi
import com.example.data.remote.api.FabricMetaApi
import com.example.data.remote.api.MicrosoftAuthApi
import com.example.data.remote.api.MinecraftServicesApi
import com.example.data.remote.api.ModrinthApi
import com.example.data.remote.api.MojangMetaApi
import com.example.data.remote.api.XboxLiveApi
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideMoshi(): Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    @Provides
    @Singleton
    fun provideKotlinxJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
            redactHeader("Authorization")
            redactHeader("Cookie")
            redactHeader("x-api-key")
        }

        return OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(loggingInterceptor)
            .build()
    }

    @Provides
    @Singleton
    @Named("MicrosoftRetrofit")
    fun provideMicrosoftRetrofit(
        okHttpClient: OkHttpClient,
        moshi: Moshi
    ): Retrofit = Retrofit.Builder()
        .baseUrl("https://login.live.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    @Provides
    @Singleton
    @Named("MinecraftRetrofit")
    fun provideMinecraftRetrofit(
        okHttpClient: OkHttpClient,
        moshi: Moshi
    ): Retrofit = Retrofit.Builder()
        .baseUrl("https://api.minecraftservices.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    @Provides
    @Singleton
    @Named("MojangRetrofit")
    fun provideMojangRetrofit(
        okHttpClient: OkHttpClient
    ): Retrofit = Retrofit.Builder()
        .baseUrl("https://piston-meta.mojang.com/")
        .client(okHttpClient)
        .build()

    @Provides
    @Singleton
    fun provideMicrosoftAuthApi(
        @Named("MicrosoftRetrofit") retrofit: Retrofit
    ): MicrosoftAuthApi = retrofit.create(MicrosoftAuthApi::class.java)

    @Provides
    @Singleton
    fun provideXboxLiveApi(
        @Named("MicrosoftRetrofit") retrofit: Retrofit
    ): XboxLiveApi = retrofit.create(XboxLiveApi::class.java)

    @Provides
    @Singleton
    fun provideMinecraftServicesApi(
        @Named("MinecraftRetrofit") retrofit: Retrofit
    ): MinecraftServicesApi = retrofit.create(MinecraftServicesApi::class.java)

    @Provides
    @Singleton
    @Named("ModrinthRetrofit")
    fun provideModrinthRetrofit(
        okHttpClient: OkHttpClient
    ): Retrofit {
        val modrinthClient = okHttpClient.newBuilder()
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "RivenLauncher/1.0 (Android)")
                    .build()
                chain.proceed(req)
            }
            .build()
        return Retrofit.Builder()
            .baseUrl("https://api.modrinth.com/v2/")
            .client(modrinthClient)
            .build()
    }

    @Provides
    @Singleton
    @Named("CurseForgeRetrofit")
    fun provideCurseForgeRetrofit(
        okHttpClient: OkHttpClient,
        secureTokenStorage: SecureTokenStorage
    ): Retrofit {
        val cfClient = okHttpClient.newBuilder()
            .addInterceptor { chain ->
                val builder = chain.request().newBuilder()
                    .header("Accept", "application/json")
                val userKey = secureTokenStorage.getCurseForgeApiKeySync()
                val buildKey = BuildConfig.CURSEFORGE_API_KEY.trim()
                    .takeIf { it.isNotEmpty() && it != "MY_CURSEFORGE_API_KEY" }
                    .orEmpty()
                val effectiveKey = userKey.ifEmpty { buildKey }
                if (effectiveKey.isNotEmpty()) {
                    builder.header("x-api-key", effectiveKey)
                }
                chain.proceed(builder.build())
            }
            .build()
        return Retrofit.Builder()
            .baseUrl("https://api.curseforge.com/v1/")
            .client(cfClient)
            .build()
    }

    @Provides
    @Singleton
    @Named("FabricMetaRetrofit")
    fun provideFabricMetaRetrofit(
        okHttpClient: OkHttpClient
    ): Retrofit = Retrofit.Builder()
        .baseUrl("https://meta.fabricmc.net/v2/")
        .client(okHttpClient)
        .build()

    @Provides
    @Singleton
    fun provideMojangMetaApi(
        @Named("MojangRetrofit") retrofit: Retrofit
    ): MojangMetaApi = retrofit.create(MojangMetaApi::class.java)

    @Provides
    @Singleton
    fun provideModrinthApi(
        @Named("ModrinthRetrofit") retrofit: Retrofit
    ): ModrinthApi = retrofit.create(ModrinthApi::class.java)

    @Provides
    @Singleton
    fun provideCurseForgeApi(
        @Named("CurseForgeRetrofit") retrofit: Retrofit
    ): CurseForgeApi = retrofit.create(CurseForgeApi::class.java)

    @Provides
    @Singleton
    fun provideFabricMetaApi(
        @Named("FabricMetaRetrofit") retrofit: Retrofit
    ): FabricMetaApi = retrofit.create(FabricMetaApi::class.java)
}
