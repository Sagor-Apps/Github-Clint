package com.example.ui.screens.repos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.GitHubOpsRepository
import com.example.data.repository.GitHubRepository
import com.example.data.repository.RepoDetailBundle
import com.example.domain.model.Repository
import com.example.domain.model.StarredList
import com.example.domain.model.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ReposViewModel(
    private val gitHubRepository: GitHubRepository
) : ViewModel() {

    private val _selectedTab = MutableStateFlow("mine")
    val selectedTab: StateFlow<String> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOption = MutableStateFlow("updated")
    val sortOption: StateFlow<String> = _sortOption.asStateFlow()

    private val _visibilityFilter = MutableStateFlow("all") // all, public, private
    val visibilityFilter: StateFlow<String> = _visibilityFilter.asStateFlow()

    private val _languageFilter = MutableStateFlow<String?>(null)
    val languageFilter: StateFlow<String?> = _languageFilter.asStateFlow()

    private val _isGridView = MutableStateFlow(false)
    val isGridView: StateFlow<Boolean> = _isGridView.asStateFlow()

    private val _reposState = MutableStateFlow<UiState<List<Repository>>>(UiState.Loading)
    val reposState: StateFlow<UiState<List<Repository>>> = _reposState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    val starredLists: StateFlow<List<StarredList>> = gitHubRepository.observeStarredLists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        loadRepos()
    }

    fun selectTab(tab: String) {
        _selectedTab.value = tab
        loadRepos()
    }

    fun updateSearch(q: String) { _searchQuery.value = q }
    fun updateSort(s: String) { _sortOption.value = s }
    fun updateVisibility(v: String) { _visibilityFilter.value = v }
    fun updateLanguage(l: String?) { _languageFilter.value = l }
    fun toggleGridView() { _isGridView.value = !_isGridView.value }

    fun loadRepos(refresh: Boolean = false) {
        val cat = _selectedTab.value
        viewModelScope.launch {
            if (refresh) _isRefreshing.value = true else _reposState.value = UiState.Loading
            gitHubRepository.getReposByCategory(cat)
                .onSuccess { _reposState.value = UiState.Success(it) }
                .onFailure { _reposState.value = UiState.Error(it.message ?: "Failed to load repositories") }
            _isRefreshing.value = false
        }
    }

    fun quickStar(repo: Repository) {
        viewModelScope.launch {
            gitHubRepository.toggleStar(repo.ownerLogin, repo.name, _selectedTab.value == "starred")
            loadRepos(refresh = true)
        }
    }

    fun createRepository(
        name: String,
        description: String,
        isPrivate: Boolean,
        autoInit: Boolean,
        gitignore: String?,
        license: String?,
        templateFullName: String?,
        onSuccess: (Repository) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            gitHubRepository.createRepo(name, description, isPrivate, autoInit, gitignore, license, templateFullName)
                .onSuccess {
                    loadRepos(refresh = true)
                    onSuccess(it)
                }
                .onFailure { onError(it.message ?: "Could not create repository") }
        }
    }

    fun saveStarredList(name: String, desc: String) {
        viewModelScope.launch {
            gitHubRepository.saveStarredList(StarredList(name = name, description = desc))
        }
    }

    fun deleteStarredList(id: Long) {
        viewModelScope.launch { gitHubRepository.deleteStarredList(id) }
    }
}

class RepoDetailViewModel(
    private val gitHubRepository: GitHubRepository,
    private val opsRepository: GitHubOpsRepository
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<RepoDetailBundle>>(UiState.Loading)
    val state: StateFlow<UiState<RepoDetailBundle>> = _state.asStateFlow()

    val starredLists: StateFlow<List<StarredList>> = gitHubRepository.observeStarredLists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun load(owner: String, name: String) {
        viewModelScope.launch {
            _state.value = UiState.Loading
            gitHubRepository.getRepoDetail(owner, name)
                .onSuccess { _state.value = UiState.Success(it) }
                .onFailure { _state.value = UiState.Error(it.message ?: "Failed to load repository") }
        }
    }

    fun toggleStar(owner: String, name: String) {
        val current = (_state.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            gitHubRepository.toggleStar(owner, name, current.isStarred).onSuccess { nextStarred ->
                val delta = if (nextStarred) 1 else -1
                _state.value = UiState.Success(
                    current.copy(
                        isStarred = nextStarred,
                        repo = current.repo.copy(stargazersCount = (current.repo.stargazersCount + delta).coerceAtLeast(0))
                    )
                )
            }
        }
    }

    fun toggleWatch(owner: String, name: String) {
        val current = (_state.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            gitHubRepository.toggleWatch(owner, name, current.isWatched).onSuccess { nextWatched ->
                _state.value = UiState.Success(current.copy(isWatched = nextWatched))
            }
        }
    }

    fun fork(owner: String, name: String, onForked: (Repository) -> Unit) {
        viewModelScope.launch {
            gitHubRepository.forkRepo(owner, name).onSuccess(onForked)
        }
    }

    fun addToStarredList(list: StarredList, fullName: String) {
        viewModelScope.launch {
            val updated = list.copy(repoFullNames = (list.repoFullNames + fullName).distinct())
            gitHubRepository.saveStarredList(updated)
        }
    }
}
