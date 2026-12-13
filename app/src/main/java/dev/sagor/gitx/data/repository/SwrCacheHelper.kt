package dev.sagor.gitx.data.repository

import dev.sagor.gitx.data.local.room.ApiCacheDao
import dev.sagor.gitx.data.local.room.ApiCacheEntity
import dev.sagor.gitx.util.SettingsDataStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class SwrResult<T>(
    val data: T,
    val fromCache: Boolean,
    val isStale: Boolean
)

class SwrCacheHelper(
    val apiCacheDao: ApiCacheDao,
    val json: Json,
    private val settingsStore: SettingsDataStore
) {
    suspend fun ttlMillis(): Long {
        val mins = runCatching { settingsStore.settings.first().cacheExpiryMinutes }.getOrDefault(10)
        return mins.coerceIn(1, 120) * 60_000L
    }

    suspend inline fun <reified T> getCached(key: String): SwrResult<T>? {
        val entry = apiCacheDao.get(key) ?: return null
        val decoded = runCatching { json.decodeFromString<T>(entry.payloadJson) }.getOrNull() ?: return null
        val age = System.currentTimeMillis() - entry.cachedAtMillis
        val expired = age > ttlMillis()
        return SwrResult(decoded, fromCache = true, isStale = expired)
    }

    suspend inline fun <reified T> putCached(key: String, category: String, value: T) {
        val encoded = runCatching { json.encodeToString(value) }.getOrNull() ?: return
        apiCacheDao.put(
            ApiCacheEntity(
                cacheKey = key,
                category = category,
                payloadJson = encoded,
                cachedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend inline fun <reified T> fetchWithSwr(
        key: String,
        category: String,
        forceRefresh: Boolean = false,
        noinline onCachedEmission: (suspend (T) -> Unit)? = null,
        crossinline fetcher: suspend () -> T
    ): Result<SwrResult<T>> {
        val cached = getCached<T>(key)
        if (cached != null) {
            onCachedEmission?.invoke(cached.data)
            if (!forceRefresh && !cached.isStale) {
                return Result.success(cached)
            }
        }
        return runCatching {
            val fresh = fetcher()
            putCached(key, category, fresh)
            SwrResult(fresh, fromCache = false, isStale = false)
        }.recoverCatching { err ->
            if (cached != null) {
                cached
            } else {
                throw err
            }
        }
    }

    suspend fun invalidatePrefix(prefix: String) {
        apiCacheDao.deleteByPrefix(prefix)
    }

    suspend fun clearAll() {
        apiCacheDao.clearAll()
    }
}
