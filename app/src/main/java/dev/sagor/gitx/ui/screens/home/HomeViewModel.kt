package dev.sagor.gitx.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.gitx.data.local.room.OfflineRepoEntity
import dev.sagor.gitx.data.repository.AuthRepository
import dev.sagor.gitx.data.repository.GitHubRepository
import dev.sagor.gitx.data.repository.HomeDashboardData
import dev.sagor.gitx.data.repository.OfflineRepositoryManager
import dev.sagor.gitx.data.repository.RepoEventBus
import dev.sagor.gitx.data.repository.RepoMutationEvent
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.util.SettingsDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

class HomeViewModel(
    private val gitHubRepository: GitHubRepository,
    private val authRepository: AuthRepository,
    private val settingsStore: SettingsDataStore,
    private val offlineRepoManager: OfflineRepositoryManager? = null,
    private val eventBus: RepoEventBus? = null
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<HomeDashboardData>>(UiState.Loading)
    val state: StateFlow<UiState<HomeDashboardData>> = _state.asStateFlow()

    private val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    private val _selectedYear = MutableStateFlow(currentYear)
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    val availableYears: List<Int> = (currentYear downTo (currentYear - 4)).toList()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _sectionOrder = MutableStateFlow(
        listOf("contrib", "quick", "pinned", "recent", "assigned", "reviews", "activity")
    )
    val sectionOrder: StateFlow<List<String>> = _sectionOrder.asStateFlow()

    val offlineReposMap: StateFlow<Map<String, OfflineRepoEntity>> = (
        offlineRepoManager?.observeAllOfflineRepos()?.map { list -> list.associateBy { it.repoFullName } }
            ?: flowOf(emptyMap())
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private var loadedKey: String? = null
    private var isDirty: Boolean = false

    init {
        viewModelScope.launch {
            val saved = settingsStore.settings.first().homeSectionsOrder
            _sectionOrder.value = saved.split(",").filter { it.isNotBlank() }
        }
        viewModelScope.launch {
            eventBus?.events?.collect { ev ->
                if (ev is RepoMutationEvent.GlobalReposChanged || ev is RepoMutationEvent.RepoUpdated) {
                    isDirty = true
                }
            }
        }
        loadDashboard()
    }

    fun selectYear(year: Int) {
        if (_selectedYear.value == year) return
        _selectedYear.value = year
        loadDashboard(refresh = true)
    }

    fun loadDashboard(refresh: Boolean = false) {
        val account = authRepository.activeAccount.value ?: return
        val key = "${account.login}:${_selectedYear.value}"
        if (!refresh && !isDirty && loadedKey == key && _state.value is UiState.Success) {
            return
        }
        viewModelScope.launch {
            val hasExisting = _state.value is UiState.Success
            if (refresh || hasExisting) {
                _isRefreshing.value = true
            } else {
                _state.value = UiState.Loading
            }
            gitHubRepository.getHomeDashboard(
                login = account.login,
                year = _selectedYear.value,
                forceRefresh = refresh || isDirty,
                onCached = { cached ->
                    if (_state.value !is UiState.Success) {
                        _state.value = UiState.Success(cached)
                        loadedKey = key
                    }
                }
            )
                .onSuccess { data ->
                    loadedKey = key
                    isDirty = false
                    _state.value = UiState.Success(data)
                }
                .onFailure { err ->
                    if (_state.value !is UiState.Success) {
                        _state.value = UiState.Error(err.message ?: "Failed to load home feed")
                    }
                }
            _isRefreshing.value = false
        }
    }

    fun updateSectionOrder(newOrder: List<String>) {
        _sectionOrder.value = newOrder
        viewModelScope.launch {
            settingsStore.update { it.copy(homeSectionsOrder = newOrder.joinToString(",")) }
        }
    }
}
