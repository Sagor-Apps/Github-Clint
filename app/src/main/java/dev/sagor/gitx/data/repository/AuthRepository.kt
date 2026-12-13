package dev.sagor.gitx.data.repository

import dev.sagor.gitx.data.remote.api.GitHubOAuthApi
import dev.sagor.gitx.data.remote.api.GitHubRestApi
import dev.sagor.gitx.data.remote.dto.DeviceCodeResponse
import dev.sagor.gitx.domain.model.AccountSession
import dev.sagor.gitx.domain.model.GitUser
import dev.sagor.gitx.util.SecureTokenStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class AuthRepository(
    private val tokenStore: SecureTokenStore,
    private val oauthApi: GitHubOAuthApi,
    private val json: Json,
    private val baseOkHttpClient: OkHttpClient
) {
    val accounts: StateFlow<List<AccountSession>> = tokenStore.accounts
    val activeAccount: StateFlow<AccountSession?> = tokenStore.activeAccount

    suspend fun previewToken(token: String, baseUrl: String = "https://api.github.com/"): Result<GitUser> {
        return runCatching {
            val normalizedBase = normalizeBaseUrl(baseUrl)
            val tempClient = baseOkHttpClient.newBuilder()
                .addInterceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder()
                            .header("Authorization", "Bearer ${token.trim()}")
                            .header("Accept", "application/vnd.github+json")
                            .build()
                    )
                }
                .build()
            val retrofit = Retrofit.Builder()
                .baseUrl(normalizedBase)
                .client(tempClient)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
            retrofit.create(GitHubRestApi::class.java).getAuthenticatedUser().toDomain()
        }
    }

    fun confirmAndSaveAccount(user: GitUser, token: String, baseUrl: String = "https://api.github.com/") {
        val normalizedBase = normalizeBaseUrl(baseUrl)
        val session = AccountSession(
            id = user.id,
            login = user.login,
            name = user.name,
            avatarUrl = user.avatarUrl,
            baseUrl = normalizedBase,
            token = token.trim(),
            email = user.email,
            bio = user.bio,
            isEnterprise = !normalizedBase.contains("api.github.com")
        )
        tokenStore.saveAccount(session)
    }

    fun switchAccount(accountId: Long) = tokenStore.switchAccount(accountId)

    fun removeAccount(accountId: Long) = tokenStore.removeAccount(accountId)

    suspend fun startDeviceFlow(clientId: String): Result<DeviceCodeResponse> = runCatching {
        oauthApi.requestDeviceCode(clientId.trim())
    }

    suspend fun pollDeviceFlowToken(clientId: String, deviceCode: String, intervalSec: Int): Result<String> = runCatching {
        var pollDelayMs = (intervalSec.coerceAtLeast(5)) * 1000L
        repeat(60) {
            delay(pollDelayMs)
            val resp = oauthApi.pollAccessToken(clientId.trim(), deviceCode)
            if (!resp.accessToken.isNullOrBlank()) {
                return@runCatching resp.accessToken
            }
            when (resp.error) {
                "slow_down" -> pollDelayMs += 5000L
                "authorization_pending", null -> Unit
                else -> throw IllegalStateException(resp.errorDescription ?: resp.error ?: "OAuth failed")
            }
        }
        throw IllegalStateException("Device flow timed out")
    }

    private fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim().ifBlank { "https://api.github.com/" }
        val withHttps = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
        return if (withHttps.endsWith("/")) withHttps else "$withHttps/"
    }
}
