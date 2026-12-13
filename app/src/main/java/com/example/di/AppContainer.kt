package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.local.room.GitGlassDatabase
import com.example.data.remote.api.GitHubAuthAndBaseUrlInterceptor
import com.example.data.remote.api.GitHubOAuthApi
import com.example.data.remote.api.GitHubRestApi
import com.example.data.remote.api.RateLimitInterceptor
import com.example.data.repository.AuthRepository
import com.example.data.repository.GitHubOpsRepository
import com.example.data.repository.GitHubRepository
import com.example.util.SecureTokenStore
import com.example.util.SettingsDataStore
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        encodeDefaults = true
    }

    val tokenStore = SecureTokenStore(appContext)
    val settingsStore = SettingsDataStore(appContext)
    val authInterceptor = GitHubAuthAndBaseUrlInterceptor(tokenStore)
    val rateLimitInterceptor = RateLimitInterceptor()

    private val httpCache = Cache(File(appContext.cacheDir, "okhttp_cache"), 25L * 1024L * 1024L)

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cache(httpCache)
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .addInterceptor(authInterceptor)
        .addInterceptor(rateLimitInterceptor)
        .build()

    private val plainOkHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    val restApi: GitHubRestApi = Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(GitHubRestApi::class.java)

    private val oauthApi: GitHubOAuthApi = Retrofit.Builder()
        .baseUrl("https://github.com/")
        .client(plainOkHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(GitHubOAuthApi::class.java)

    val database: GitGlassDatabase = Room.databaseBuilder(
        appContext,
        GitGlassDatabase::class.java,
        "gitglass_db"
    ).fallbackToDestructiveMigration().build()

    val authRepository = AuthRepository(tokenStore, oauthApi, json, plainOkHttpClient)
    val gitHubRepository = GitHubRepository(restApi, database)
    val gitHubOpsRepository = GitHubOpsRepository(restApi, database)
}
