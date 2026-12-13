package com.example.ui.screens.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.api.RateLimitInterceptor
import com.example.data.repository.GitHubOpsRepository
import com.example.data.repository.GitHubRepository
import com.example.domain.model.AccountSession
import com.example.domain.model.RateLimitStatus
import com.example.util.AppSettings
import com.example.util.SecureTokenStore
import com.example.util.SettingsDataStore
import com.example.worker.WorkScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class SettingsViewModel(
    private val appContext: Context,
    private val settingsStore: SettingsDataStore,
    private val tokenStore: SecureTokenStore,
    private val gitHubRepo: GitHubRepository,
    private val opsRepo: GitHubOpsRepository,
    private val rateLimitInterceptor: RateLimitInterceptor
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val accounts: StateFlow<List<AccountSession>> = tokenStore.accounts
    val activeAccount: StateFlow<AccountSession?> = tokenStore.activeAccount
    val rateLimit: StateFlow<RateLimitStatus> = rateLimitInterceptor.rateLimit

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _hasPin = MutableStateFlow(tokenStore.hasPin())
    val hasPin: StateFlow<Boolean> = _hasPin.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        refreshCacheSize()
        refreshRateLimit()
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            settingsStore.update(transform)
        }
    }

    fun updateSyncInterval(minutes: Int) {
        viewModelScope.launch {
            settingsStore.update { it.copy(syncIntervalMinutes = minutes) }
            WorkScheduler.scheduleInboxSync(appContext, minutes)
            _statusMessage.value = "Sync interval set to $minutes min"
        }
    }

    fun setPin(pin: String?) {
        tokenStore.setPin(pin)
        _hasPin.value = tokenStore.hasPin()
        _statusMessage.value = if (pin.isNullOrBlank()) "PIN removed" else "App PIN saved"
    }

    fun switchAccount(accountId: Long) {
        tokenStore.switchAccount(accountId)
        refreshRateLimit()
        _statusMessage.value = "Switched account"
    }

    fun removeAccount(accountId: Long) {
        tokenStore.removeAccount(accountId)
        _statusMessage.value = "Account removed"
    }

    fun refreshRateLimit() {
        viewModelScope.launch {
            opsRepo.fetchRateLimit()
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val total = withContext(Dispatchers.IO) {
                dirSize(appContext.cacheDir) + (appContext.getDatabasePath("gitglass_db")?.length() ?: 0L)
            }
            _cacheSizeBytes.value = total
        }
    }

    fun clearAllCaches() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                gitHubRepo.clearAllCaches()
                appContext.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            }
            refreshCacheSize()
            _statusMessage.value = "Caches cleared"
        }
    }

    suspend fun exportSettingsJson(): String {
        return settingsStore.exportJson(settings.value)
    }

    fun importSettingsJson(raw: String) {
        viewModelScope.launch {
            val ok = settingsStore.importJson(raw)
            _statusMessage.value = if (ok) "Settings imported" else "Invalid JSON format"
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }
}
