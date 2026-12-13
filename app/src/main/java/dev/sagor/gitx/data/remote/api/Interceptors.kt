package dev.sagor.gitx.data.remote.api

import dev.sagor.gitx.domain.model.RateLimitBucket
import dev.sagor.gitx.domain.model.RateLimitStatus
import dev.sagor.gitx.util.SecureTokenStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

class GitHubAuthAndBaseUrlInterceptor(
    private val tokenStore: SecureTokenStore
) : Interceptor {

    private val _unauthorizedEvent = MutableStateFlow(false)
    val unauthorizedEvent: StateFlow<Boolean> = _unauthorizedEvent.asStateFlow()

    fun clearUnauthorized() {
        _unauthorizedEvent.value = false
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val session = tokenStore.activeAccount.value

        val newUrl = if (session != null && session.baseUrl.isNotBlank() &&
            original.url.host == "api.github.com"
        ) {
            val targetBase = session.baseUrl.toHttpUrlOrNull()
            if (targetBase != null && targetBase.host != "api.github.com") {
                original.url.newBuilder()
                    .scheme(targetBase.scheme)
                    .host(targetBase.host)
                    .port(targetBase.port)
                    .build()
            } else {
                original.url
            }
        } else {
            original.url
        }

        val reqBuilder = original.newBuilder()
            .url(newUrl)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Gitx-Android/1.0.2")

        if (session != null && session.token.isNotBlank() && original.header("Authorization") == null) {
            reqBuilder.header("Authorization", "Bearer ${session.token}")
        }

        val response = chain.proceed(reqBuilder.build())
        if (response.code == 401) {
            _unauthorizedEvent.value = true
        }
        return response
    }
}

class RateLimitInterceptor : Interceptor {
    private val _rateLimit = MutableStateFlow(RateLimitStatus())
    val rateLimit: StateFlow<RateLimitStatus> = _rateLimit.asStateFlow()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)

        val limit = response.header("X-RateLimit-Limit")?.toIntOrNull()
        val remaining = response.header("X-RateLimit-Remaining")?.toIntOrNull()
        val reset = response.header("X-RateLimit-Reset")?.toLongOrNull()
        val resource = response.header("X-RateLimit-Resource") ?: "core"

        if (limit != null && remaining != null && reset != null) {
            val bucket = RateLimitBucket(limit, remaining, reset)
            val current = _rateLimit.value
            _rateLimit.value = when (resource) {
                "search" -> current.copy(search = bucket)
                "graphql" -> current.copy(graphql = bucket)
                else -> current.copy(core = bucket)
            }
        }
        return response
    }
}
