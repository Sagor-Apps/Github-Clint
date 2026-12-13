package dev.sagor.gitx.ui.screens.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.gitx.data.repository.GitHubOpsRepository
import dev.sagor.gitx.data.repository.GitHubRepository
import dev.sagor.gitx.domain.model.NotificationItem
import dev.sagor.gitx.domain.model.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class InboxFilterTab(val label: String) {
    UNREAD("Unread"),
    PARTICIPATING("Participating"),
    ALL("All")
}

class InboxViewModel(
    private val opsRepo: GitHubOpsRepository,
    private val gitHubRepo: GitHubRepository
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(InboxFilterTab.UNREAD)
    val selectedTab: StateFlow<InboxFilterTab> = _selectedTab.asStateFlow()

    private val _reasonFilter = MutableStateFlow<String?>(null)
    val reasonFilter: StateFlow<String?> = _reasonFilter.asStateFlow()

    private val _groupByRepo = MutableStateFlow(false)
    val groupByRepo: StateFlow<Boolean> = _groupByRepo.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _rawNotifications = MutableStateFlow<UiState<List<NotificationItem>>>(UiState.Loading)

    val pendingQueueCount: StateFlow<Int> = gitHubRepo.observePendingActions()
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val unreadCount: StateFlow<Int> = gitHubRepo.observeCachedNotifications()
        .map { list -> list.count { it.unread } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val notificationsState: StateFlow<UiState<List<NotificationItem>>> = combine(
        _rawNotifications,
        _reasonFilter
    ) { state, reason ->
        when (state) {
            is UiState.Success -> {
                val filtered = if (reason == null) state.data else state.data.filter { it.reason == reason }
                UiState.Success(filtered)
            }
            else -> state
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    init {
        viewModelScope.launch {
            gitHubRepo.observeCachedNotifications().collect { cached ->
                if (cached.isNotEmpty() && _rawNotifications.value is UiState.Loading) {
                    val tab = _selectedTab.value
                    val filtered = when (tab) {
                        InboxFilterTab.UNREAD -> cached.filter { it.unread }
                        InboxFilterTab.PARTICIPATING, InboxFilterTab.ALL -> cached
                    }
                    _rawNotifications.value = UiState.Success(filtered)
                }
            }
        }
        loadNotifications()
    }

    fun selectTab(tab: InboxFilterTab) {
        if (_selectedTab.value == tab) return
        _selectedTab.value = tab
        loadNotifications()
    }

    fun selectReason(reason: String?) {
        _reasonFilter.value = if (_reasonFilter.value == reason) null else reason
    }

    fun toggleGroupByRepo() {
        _groupByRepo.value = !_groupByRepo.value
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun loadNotifications(refresh: Boolean = false) {
        viewModelScope.launch {
            if (refresh) _isRefreshing.value = true else if (_rawNotifications.value !is UiState.Success) {
                _rawNotifications.value = UiState.Loading
            }
            val tab = _selectedTab.value
            val all = tab == InboxFilterTab.ALL
            val participating = tab == InboxFilterTab.PARTICIPATING
            val res = opsRepo.getNotifications(all = all, participating = participating)
            res.onSuccess { list ->
                _rawNotifications.value = UiState.Success(list)
            }.onFailure { err ->
                if (_rawNotifications.value !is UiState.Success) {
                    _rawNotifications.value = UiState.Error(err.message ?: "Failed to load notifications")
                } else {
                    _statusMessage.value = "Offline mode: showing cached notifications"
                }
            }
            _isRefreshing.value = false
        }
    }

    fun markRead(item: NotificationItem) {
        viewModelScope.launch {
            // Optimistic update
            val current = (_rawNotifications.value as? UiState.Success)?.data.orEmpty()
            val updated = if (_selectedTab.value == InboxFilterTab.UNREAD) {
                current.filterNot { it.id == item.id }
            } else {
                current.map { if (it.id == item.id) it.copy(unread = false) else it }
            }
            _rawNotifications.value = UiState.Success(updated)
            opsRepo.markNotificationRead(item.id).onFailure {
                _statusMessage.value = "Queued offline: will mark read when online"
            }
        }
    }

    fun markDone(item: NotificationItem) {
        viewModelScope.launch {
            val current = (_rawNotifications.value as? UiState.Success)?.data.orEmpty()
            _rawNotifications.value = UiState.Success(current.filterNot { it.id == item.id })
            opsRepo.markNotificationDone(item.id)
                .onSuccess { _statusMessage.value = "Marked done" }
                .onFailure { _statusMessage.value = it.message ?: "Action failed" }
        }
    }

    fun unsubscribe(item: NotificationItem) {
        viewModelScope.launch {
            opsRepo.unsubscribeNotification(item.id)
                .onSuccess { _statusMessage.value = "Unsubscribed from thread" }
                .onFailure { _statusMessage.value = it.message ?: "Unsubscribe failed" }
        }
    }

    fun markAllRead() {
        viewModelScope.launch {
            opsRepo.markAllNotificationsRead()
                .onSuccess {
                    _statusMessage.value = "All notifications marked read"
                    loadNotifications(refresh = true)
                }
                .onFailure { _statusMessage.value = it.message ?: "Failed to mark all read" }
        }
    }
}
