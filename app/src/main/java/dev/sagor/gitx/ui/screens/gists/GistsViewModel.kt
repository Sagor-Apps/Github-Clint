package dev.sagor.gitx.ui.screens.gists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.gitx.data.repository.GitHubOpsRepository
import dev.sagor.gitx.domain.model.GistItem
import dev.sagor.gitx.domain.model.IssueComment
import dev.sagor.gitx.domain.model.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class GistsViewModel(
    private val opsRepo: GitHubOpsRepository
) : ViewModel() {

    private val _selectedTab = MutableStateFlow("mine")
    val selectedTab: StateFlow<String> = _selectedTab.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _listState = MutableStateFlow<UiState<List<GistItem>>>(UiState.Loading)
    val listState: StateFlow<UiState<List<GistItem>>> = _listState.asStateFlow()

    private val _detailState = MutableStateFlow<UiState<Pair<GistItem, List<IssueComment>>>>(UiState.Loading)
    val detailState: StateFlow<UiState<Pair<GistItem, List<IssueComment>>>> = _detailState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val cachedTabs = mutableMapOf<String, List<GistItem>>()
    private var loadedDetailId: String? = null

    init {
        loadGists()
    }

    fun selectTab(tab: String) {
        if (_selectedTab.value == tab) return
        _selectedTab.value = tab
        val cached = cachedTabs[tab]
        if (cached != null) {
            _listState.value = UiState.Success(cached)
        } else {
            loadGists()
        }
    }

    fun loadGists(forceRefresh: Boolean = false) {
        val tab = _selectedTab.value
        val existing = cachedTabs[tab]
        if (!forceRefresh && existing != null) {
            _listState.value = UiState.Success(existing)
            return
        }
        viewModelScope.launch {
            if (forceRefresh || existing != null) _isRefreshing.value = true else _listState.value = UiState.Loading
            opsRepo.getGists(tab)
                .onSuccess {
                    cachedTabs[tab] = it
                    if (_selectedTab.value == tab) {
                        _listState.value = UiState.Success(it)
                    }
                }
                .onFailure {
                    if (_selectedTab.value == tab && existing == null) {
                        _listState.value = UiState.Error(it.message ?: "Failed to load gists")
                    }
                }
            _isRefreshing.value = false
        }
    }

    fun loadDetail(gistId: String, forceRefresh: Boolean = false) {
        if (!forceRefresh && loadedDetailId == gistId && _detailState.value is UiState.Success) {
            return
        }
        viewModelScope.launch {
            val hasExisting = loadedDetailId == gistId && _detailState.value is UiState.Success
            if (forceRefresh || hasExisting) _isRefreshing.value = true else _detailState.value = UiState.Loading
            opsRepo.getGistDetail(gistId)
                .onSuccess {
                    loadedDetailId = gistId
                    _detailState.value = UiState.Success(it)
                }
                .onFailure {
                    if (!hasExisting) {
                        _detailState.value = UiState.Error(it.message ?: "Failed to load gist")
                    }
                }
            _isRefreshing.value = false
        }
    }

    fun createGist(description: String, isPublic: Boolean, files: Map<String, String>, onCreated: (GistItem) -> Unit) {
        viewModelScope.launch {
            opsRepo.createGist(description, isPublic, files)
                .onSuccess {
                    _statusMessage.value = "Gist created"
                    loadGists(forceRefresh = true)
                    onCreated(it)
                }
                .onFailure { _statusMessage.value = it.message ?: "Create failed" }
        }
    }

    fun deleteGist(gistId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            opsRepo.deleteGist(gistId)
                .onSuccess {
                    _statusMessage.value = "Gist deleted"
                    loadGists(forceRefresh = true)
                    onDeleted()
                }
                .onFailure { _statusMessage.value = it.message ?: "Delete failed" }
        }
    }

    fun starGist(gistId: String, star: Boolean) {
        viewModelScope.launch {
            opsRepo.starGist(gistId, star)
                .onSuccess { _statusMessage.value = if (star) "Gist starred" else "Star removed" }
                .onFailure { _statusMessage.value = it.message ?: "Failed" }
        }
    }

    fun forkGist(gistId: String) {
        viewModelScope.launch {
            opsRepo.forkGist(gistId)
                .onSuccess { _statusMessage.value = "Forked gist (${it.id})" }
                .onFailure { _statusMessage.value = it.message ?: "Fork failed" }
        }
    }

    fun addComment(gistId: String, body: String) {
        if (body.isBlank()) return
        viewModelScope.launch {
            opsRepo.addGistComment(gistId, body)
                .onSuccess { loadDetail(gistId, forceRefresh = true) }
                .onFailure { _statusMessage.value = it.message ?: "Comment failed" }
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }
}
