package dev.sagor.gitx.ui.screens.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.gitx.data.local.room.OfflineRepoEntity
import dev.sagor.gitx.data.remote.api.RateLimitInterceptor
import dev.sagor.gitx.data.repository.GitHubOpsRepository
import dev.sagor.gitx.data.repository.GitHubRepository
import dev.sagor.gitx.data.repository.OfflineRepositoryManager
import dev.sagor.gitx.domain.model.AccountSession
import dev.sagor.gitx.domain.model.OfflinePushResult
import dev.sagor.gitx.domain.model.OfflineSyncState
import dev.sagor.gitx.domain.model.RateLimitStatus
import dev.sagor.gitx.util.AppSettings
import dev.sagor.gitx.util.SecureTokenStore
import dev.sagor.gitx.util.SettingsDataStore
import dev.sagor.gitx.worker.WorkScheduler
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
    private val rateLimitInterceptor: RateLimitInterceptor,
    private val offlineRepoManager: OfflineRepositoryManager? = null
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val accounts: StateFlow<List<AccountSession>> = tokenStore.accounts
    val activeAccount: StateFlow<AccountSession?> = tokenStore.activeAccount
    val rateLimit: StateFlow<RateLimitStatus> = rateLimitInterceptor.rateLimit

    val offlineRepos: StateFlow<List<OfflineRepoEntity>> = (
        offlineRepoManager?.observeAllOfflineRepos()
            ?: kotlinx.coroutines.flow.flowOf(emptyList())
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val offlineSyncState: StateFlow<OfflineSyncState?> =
        offlineRepoManager?.syncState ?: MutableStateFlow(null)

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _offlineSizeBytes = MutableStateFlow(0L)
    val offlineSizeBytes: StateFlow<Long> = _offlineSizeBytes.asStateFlow()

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
            val (cacheTotal, offlineTotal) = withContext(Dispatchers.IO) {
                val c = dirSize(appContext.cacheDir) + (appContext.getDatabasePath("gitx_db")?.length() ?: 0L)
                val o = dirSize(File(appContext.filesDir, "offline_repos"))
                c to o
            }
            _cacheSizeBytes.value = cacheTotal
            _offlineSizeBytes.value = offlineTotal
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

    fun syncOfflineRepo(owner: String, name: String, branch: String) {
        val manager = offlineRepoManager ?: return
        viewModelScope.launch {
            manager.downloadRepoOffline(owner, name, branch)
                .onSuccess {
                    refreshCacheSize()
                    _statusMessage.value = "Synced $owner/$name (${it.fileCount} files)"
                }
                .onFailure {
                    _statusMessage.value = "Sync failed: ${it.message}"
                }
        }
    }

    fun pushOfflineRepo(owner: String, name: String) {
        val manager = offlineRepoManager ?: return
        viewModelScope.launch {
            manager.pushPendingChanges(owner, name, "Push offline changes from Gitx")
                .onSuccess { res ->
                    refreshCacheSize()
                    _statusMessage.value = when (res) {
                        is OfflinePushResult.Success -> "Pushed ${res.pushedFilesCount} file(s) to $owner/$name"
                        is OfflinePushResult.Conflict -> "Remote branch has new commits; open $owner/$name to review push conflict"
                        OfflinePushResult.NothingToPush -> "No pending changes to push"
                    }
                }
                .onFailure {
                    _statusMessage.value = "Push failed: ${it.message}"
                }
        }
    }

    fun removeOfflineRepo(owner: String, name: String) {
        val manager = offlineRepoManager ?: return
        viewModelScope.launch {
            manager.removeOfflineRepo(owner, name)
            refreshCacheSize()
            _statusMessage.value = "Removed offline copy of $owner/$name"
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
