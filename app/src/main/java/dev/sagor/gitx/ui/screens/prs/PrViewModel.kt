package dev.sagor.gitx.ui.screens.prs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.gitx.data.repository.GitHubRepository
import dev.sagor.gitx.data.repository.PrDetailBundle
import dev.sagor.gitx.data.repository.RepoEventBus
import dev.sagor.gitx.data.repository.RepoMutationEvent
import dev.sagor.gitx.domain.model.PullRequestItem
import dev.sagor.gitx.domain.model.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PrViewModel(
    private val repository: GitHubRepository,
    private val eventBus: RepoEventBus? = null
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow("open")
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _listState = MutableStateFlow<UiState<List<PullRequestItem>>>(UiState.Loading)
    val listState: StateFlow<UiState<List<PullRequestItem>>> = _listState.asStateFlow()

    private val _detailState = MutableStateFlow<UiState<PrDetailBundle>>(UiState.Loading)
    val detailState: StateFlow<UiState<PrDetailBundle>> = _detailState.asStateFlow()

    private val _viewedFiles = MutableStateFlow<Set<String>>(emptySet())
    val viewedFiles: StateFlow<Set<String>> = _viewedFiles.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private var loadedListKey: String? = null
    private var loadedDetailKey: String? = null
    private var dirtyList = false
    private var dirtyDetail = false
    private var observedRepo: String? = null
    private var eventJob: Job? = null

    private fun ensureEventObserver(owner: String, name: String) {
        val fullName = "$owner/$name"
        if (observedRepo == fullName) return
        observedRepo = fullName
        eventJob?.cancel()
        eventJob = viewModelScope.launch {
            eventBus?.events?.collect { ev ->
                if (ev is RepoMutationEvent.PullsChanged && ev.repoFullName == fullName) {
                    dirtyList = true
                    dirtyDetail = true
                }
            }
        }
    }

    fun setFilter(filter: String) { _selectedFilter.value = filter }
    fun setSearchQuery(query: String) { _searchQuery.value = query }

    fun loadPullRequests(owner: String, name: String, state: String = "open", forceRefresh: Boolean = false) {
        ensureEventObserver(owner, name)
        val key = "$owner/$name:$state"
        if (!forceRefresh && !dirtyList && loadedListKey == key && _listState.value is UiState.Success) {
            return
        }
        viewModelScope.launch {
            val hasExisting = loadedListKey == key && _listState.value is UiState.Success
            if (forceRefresh || hasExisting) _isRefreshing.value = true else _listState.value = UiState.Loading
            repository.getPullRequests(owner, name, state, forceRefresh = forceRefresh || dirtyList)
                .onSuccess {
                    loadedListKey = key
                    dirtyList = false
                    _listState.value = UiState.Success(it)
                }
                .onFailure {
                    if (!hasExisting) {
                        _listState.value = UiState.Error(it.message ?: "Failed to load PRs")
                    }
                }
            _isRefreshing.value = false
        }
    }

    fun loadPrDetail(owner: String, name: String, number: Int, forceRefresh: Boolean = false) {
        ensureEventObserver(owner, name)
        val key = "$owner/$name#$number"
        if (!forceRefresh && !dirtyDetail && loadedDetailKey == key && _detailState.value is UiState.Success) {
            return
        }
        viewModelScope.launch {
            val hasExisting = loadedDetailKey == key && _detailState.value is UiState.Success
            if (forceRefresh || hasExisting) _isRefreshing.value = true else _detailState.value = UiState.Loading
            repository.getPullRequestDetail(owner, name, number)
                .onSuccess {
                    loadedDetailKey = key
                    dirtyDetail = false
                    _detailState.value = UiState.Success(it)
                }
                .onFailure {
                    if (!hasExisting) {
                        _detailState.value = UiState.Error(it.message ?: "Failed to load PR detail")
                    }
                }
            _isRefreshing.value = false
        }
    }

    fun toggleFileViewed(filename: String) {
        val cur = _viewedFiles.value
        _viewedFiles.value = if (filename in cur) cur - filename else cur + filename
    }

    fun addComment(owner: String, name: String, number: Int, body: String) {
        viewModelScope.launch {
            repository.addIssueComment(owner, name, number, body)
            loadPrDetail(owner, name, number, forceRefresh = true)
        }
    }

    fun addInlineComment(owner: String, name: String, number: Int, commitSha: String, path: String, line: Int, body: String) {
        viewModelScope.launch {
            repository.addPrInlineComment(owner, name, number, commitSha, path, line, body)
                .onSuccess {
                    _actionMessage.value = "Inline review comment added on $path:$line"
                    loadPrDetail(owner, name, number, forceRefresh = true)
                }
                .onFailure { _actionMessage.value = it.message ?: "Failed to add inline comment" }
        }
    }

    fun submitReview(owner: String, name: String, number: Int, event: String, body: String) {
        viewModelScope.launch {
            repository.submitPrReview(owner, name, number, event, body)
                .onSuccess {
                    _actionMessage.value = "Review submitted ($event)"
                    loadPrDetail(owner, name, number, forceRefresh = true)
                }
                .onFailure { _actionMessage.value = it.message ?: "Review submission failed" }
        }
    }

    fun mergePr(owner: String, name: String, number: Int, method: String, title: String?) {
        viewModelScope.launch {
            repository.mergePr(owner, name, number, method, title)
                .onSuccess {
                    _actionMessage.value = "Pull Request merged via $method!"
                    loadPrDetail(owner, name, number, forceRefresh = true)
                }
                .onFailure { _actionMessage.value = it.message ?: "Merge failed" }
        }
    }

    fun updateBranch(owner: String, name: String, number: Int) {
        viewModelScope.launch {
            repository.updatePrBranch(owner, name, number)
                .onSuccess {
                    _actionMessage.value = "Branch updated with base"
                    loadPrDetail(owner, name, number, forceRefresh = true)
                }
                .onFailure { _actionMessage.value = it.message ?: "Update branch failed" }
        }
    }

    fun createPr(
        owner: String,
        name: String,
        title: String,
        body: String,
        head: String,
        base: String,
        draft: Boolean,
        onCreated: (PullRequestItem) -> Unit
    ) {
        viewModelScope.launch {
            repository.createPullRequest(owner, name, title, body, head, base, draft)
                .onSuccess(onCreated)
                .onFailure { _actionMessage.value = it.message ?: "Failed to create PR" }
        }
    }
}
