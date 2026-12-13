package dev.sagor.gitx.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.gitx.data.repository.GitHubOpsRepository
import dev.sagor.gitx.data.repository.ProfileBundle
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.util.SecureTokenStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Calendar

class ProfileViewModel(
    private val opsRepo: GitHubOpsRepository,
    private val tokenStore: SecureTokenStore
) : ViewModel() {

    private val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    val availableYears: List<Int> = (currentYear downTo (currentYear - 4)).toList()

    private val _selectedYear = MutableStateFlow(currentYear)
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _state = MutableStateFlow<UiState<ProfileBundle>>(UiState.Loading)
    val state: StateFlow<UiState<ProfileBundle>> = _state.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var lastUsername: String? = null
    private var lastLoadedYear: Int? = null

    fun selectTab(tab: Int) { _selectedTab.value = tab }

    fun load(username: String?, forceRefresh: Boolean = false) {
        val target = username?.takeIf { it.isNotBlank() } ?: tokenStore.activeAccount.value?.login ?: return
        val year = _selectedYear.value
        if (!forceRefresh && lastUsername == target && lastLoadedYear == year && _state.value is UiState.Success) {
            return
        }
        val hasExisting = lastUsername == target && _state.value is UiState.Success
        lastUsername = target
        viewModelScope.launch {
            if (forceRefresh || hasExisting) _isRefreshing.value = true else _state.value = UiState.Loading
            opsRepo.getUserProfile(target, year, forceRefresh = forceRefresh)
                .onSuccess {
                    lastLoadedYear = year
                    _state.value = UiState.Success(it)
                }
                .onFailure {
                    if (!hasExisting) {
                        _state.value = UiState.Error(it.message ?: "Failed to load profile")
                    }
                }
            _isRefreshing.value = false
        }
    }

    fun selectYear(year: Int) {
        if (_selectedYear.value == year) return
        _selectedYear.value = year
        load(lastUsername, forceRefresh = true)
    }

    fun isOwnProfile(username: String): Boolean {
        return tokenStore.activeAccount.value?.login.equals(username, ignoreCase = true)
    }

    fun toggleFollow() {
        val current = (_state.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            opsRepo.toggleFollow(current.user.login, current.isFollowing)
                .onSuccess { nowFollowing ->
                    _state.value = UiState.Success(
                        current.copy(
                            isFollowing = nowFollowing,
                            user = current.user.copy(
                                followers = (current.user.followers + if (nowFollowing) 1 else -1).coerceAtLeast(0)
                            )
                        )
                    )
                }
                .onFailure { _statusMessage.value = it.message ?: "Action failed" }
        }
    }

    fun toggleBlock() {
        val current = (_state.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            opsRepo.toggleBlock(current.user.login, current.isBlocked)
                .onSuccess { nowBlocked ->
                    _state.value = UiState.Success(current.copy(isBlocked = nowBlocked))
                    _statusMessage.value = if (nowBlocked) "User blocked" else "User unblocked"
                }
                .onFailure { _statusMessage.value = it.message ?: "Block toggle failed" }
        }
    }

    fun updateOwnProfile(name: String, bio: String, company: String, location: String, blog: String, onDone: () -> Unit) {
        val current = (_state.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            opsRepo.updateMyProfile(name, bio, company, location, blog)
                .onSuccess { updatedUser ->
                    _state.value = UiState.Success(current.copy(user = updatedUser))
                    _statusMessage.value = "Profile updated"
                    onDone()
                }
                .onFailure { _statusMessage.value = it.message ?: "Update failed" }
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }
}
