package dev.sagor.gitx.di

import android.content.Context
import androidx.room.Room
import dev.sagor.gitx.data.local.room.GitxDatabase
import dev.sagor.gitx.data.remote.api.GitHubAuthAndBaseUrlInterceptor
import dev.sagor.gitx.data.remote.api.GitHubOAuthApi
import dev.sagor.gitx.data.remote.api.GitHubRestApi
import dev.sagor.gitx.data.remote.api.RateLimitInterceptor
import dev.sagor.gitx.data.repository.AuthRepository
import dev.sagor.gitx.data.repository.GitHubOpsRepository
import dev.sagor.gitx.data.repository.GitHubRepository
import dev.sagor.gitx.data.repository.OfflineRepositoryManager
import dev.sagor.gitx.data.repository.RepoEventBus
import dev.sagor.gitx.data.repository.SwrCacheHelper
import dev.sagor.gitx.util.SecureTokenStore
import dev.sagor.gitx.util.SettingsDataStore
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

    val database: GitxDatabase = Room.databaseBuilder(
        appContext,
        GitxDatabase::class.java,
        "gitx_db"
    ).fallbackToDestructiveMigration().build()

    val repoEventBus = RepoEventBus()
    val swrCacheHelper = SwrCacheHelper(database.apiCacheDao(), json, settingsStore)
    val offlineRepositoryManager = OfflineRepositoryManager(
        context = appContext,
        api = restApi,
        dao = database.offlineRepoDao(),
        json = json,
        eventBus = repoEventBus,
        swrCache = swrCacheHelper
    )

    val authRepository = AuthRepository(tokenStore, oauthApi, json, plainOkHttpClient)
    val gitHubRepository = GitHubRepository(
        api = restApi,
        db = database,
        swrCache = swrCacheHelper,
        offlineRepoManager = offlineRepositoryManager,
        eventBus = repoEventBus
    )
    val gitHubOpsRepository = GitHubOpsRepository(
        api = restApi,
        db = database,
        swrCache = swrCacheHelper,
        eventBus = repoEventBus
    )
}
