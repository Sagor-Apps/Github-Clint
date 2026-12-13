package com.example.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.GitHubOpsRepository
import com.example.data.repository.ProfileBundle
import com.example.domain.model.UiState
import com.example.util.SecureTokenStore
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

    private val _state = MutableStateFlow<UiState<ProfileBundle>>(UiState.Loading)
    val state: StateFlow<UiState<ProfileBundle>> = _state.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var lastUsername: String? = null

    fun load(username: String?) {
        val target = username?.takeIf { it.isNotBlank() } ?: tokenStore.activeAccount.value?.login ?: return
        lastUsername = target
        viewModelScope.launch {
            _state.value = UiState.Loading
            opsRepo.getUserProfile(target, _selectedYear.value)
                .onSuccess { _state.value = UiState.Success(it) }
                .onFailure { _state.value = UiState.Error(it.message ?: "Failed to load profile") }
        }
    }

    fun selectYear(year: Int) {
        _selectedYear.value = year
        load(lastUsername)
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
