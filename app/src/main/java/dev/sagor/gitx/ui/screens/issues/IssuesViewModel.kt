package dev.sagor.gitx.ui.screens.issues

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.gitx.data.repository.GitHubRepository
import dev.sagor.gitx.data.repository.IssueDetailBundle
import dev.sagor.gitx.data.repository.RepoEventBus
import dev.sagor.gitx.data.repository.RepoMutationEvent
import dev.sagor.gitx.domain.model.IssueItem
import dev.sagor.gitx.domain.model.LabelItem
import dev.sagor.gitx.domain.model.MilestoneItem
import dev.sagor.gitx.domain.model.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class IssuesViewModel(
    private val repository: GitHubRepository,
    private val eventBus: RepoEventBus? = null
) : ViewModel() {

    private val _selectedState = MutableStateFlow("open")
    val selectedState: StateFlow<String> = _selectedState.asStateFlow()

    private val _selectedSort = MutableStateFlow("updated")
    val selectedSort: StateFlow<String> = _selectedSort.asStateFlow()

    private val _selectedLabel = MutableStateFlow<String?>(null)
    val selectedLabel: StateFlow<String?> = _selectedLabel.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _issuesState = MutableStateFlow<UiState<List<IssueItem>>>(UiState.Loading)
    val issuesState: StateFlow<UiState<List<IssueItem>>> = _issuesState.asStateFlow()

    private val _detailState = MutableStateFlow<UiState<IssueDetailBundle>>(UiState.Loading)
    val detailState: StateFlow<UiState<IssueDetailBundle>> = _detailState.asStateFlow()

    private val _labels = MutableStateFlow<List<LabelItem>>(emptyList())
    val labels: StateFlow<List<LabelItem>> = _labels.asStateFlow()

    private val _milestones = MutableStateFlow<List<MilestoneItem>>(emptyList())
    val milestones: StateFlow<List<MilestoneItem>> = _milestones.asStateFlow()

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
                if (ev is RepoMutationEvent.IssuesChanged && ev.repoFullName == fullName) {
                    dirtyList = true
                    dirtyDetail = true
                }
            }
        }
    }

    fun setStateFilter(state: String) { _selectedState.value = state }
    fun setSortOption(sort: String) { _selectedSort.value = sort }
    fun setSelectedLabel(label: String?) { _selectedLabel.value = label }
    fun setSearchQuery(query: String) { _searchQuery.value = query }

    fun loadIssues(
        owner: String,
        name: String,
        state: String = _selectedState.value,
        sort: String = _selectedSort.value,
        label: String? = _selectedLabel.value,
        forceRefresh: Boolean = false
    ) {
        ensureEventObserver(owner, name)
        val key = "$owner/$name:$state:$sort:${label.orEmpty()}"
        if (!forceRefresh && !dirtyList && loadedListKey == key && _issuesState.value is UiState.Success) {
            return
        }
        viewModelScope.launch {
            val hasExisting = loadedListKey == key && _issuesState.value is UiState.Success
            if (forceRefresh || hasExisting) _isRefreshing.value = true else _issuesState.value = UiState.Loading
            repository.getIssues(owner, name, state, sort, label, forceRefresh = forceRefresh || dirtyList)
                .onSuccess {
                    loadedListKey = key
                    dirtyList = false
                    _issuesState.value = UiState.Success(it)
                }
                .onFailure {
                    if (!hasExisting) {
                        _issuesState.value = UiState.Error(it.message ?: "Failed to load issues")
                    }
                }
            if (_labels.value.isEmpty()) {
                repository.getLabels(owner, name).onSuccess { _labels.value = it }
            }
            if (_milestones.value.isEmpty()) {
                repository.getMilestones(owner, name).onSuccess { _milestones.value = it }
            }
            _isRefreshing.value = false
        }
    }

    fun loadIssueDetail(owner: String, name: String, number: Int, forceRefresh: Boolean = false) {
        ensureEventObserver(owner, name)
        val key = "$owner/$name#$number"
        if (!forceRefresh && !dirtyDetail && loadedDetailKey == key && _detailState.value is UiState.Success) {
            return
        }
        viewModelScope.launch {
            val hasExisting = loadedDetailKey == key && _detailState.value is UiState.Success
            if (forceRefresh || hasExisting) _isRefreshing.value = true else _detailState.value = UiState.Loading
            repository.getIssueDetail(owner, name, number)
                .onSuccess {
                    loadedDetailKey = key
                    dirtyDetail = false
                    _detailState.value = UiState.Success(it)
                }
                .onFailure {
                    if (!hasExisting) {
                        _detailState.value = UiState.Error(it.message ?: "Failed to load issue")
                    }
                }
            _isRefreshing.value = false
        }
    }

    fun addComment(owner: String, name: String, number: Int, body: String) {
        viewModelScope.launch {
            repository.addIssueComment(owner, name, number, body)
            loadIssueDetail(owner, name, number, forceRefresh = true)
        }
    }

    fun editComment(owner: String, name: String, number: Int, commentId: Long, body: String) {
        viewModelScope.launch {
            repository.editIssueComment(owner, name, commentId, body)
            loadIssueDetail(owner, name, number, forceRefresh = true)
        }
    }

    fun deleteComment(owner: String, name: String, number: Int, commentId: Long) {
        viewModelScope.launch {
            repository.deleteIssueComment(owner, name, commentId)
            loadIssueDetail(owner, name, number, forceRefresh = true)
        }
    }

    fun updateState(owner: String, name: String, number: Int, state: String, reason: String? = null) {
        viewModelScope.launch {
            repository.updateIssueState(owner, name, number, state, reason)
            loadIssueDetail(owner, name, number, forceRefresh = true)
        }
    }

    fun toggleLock(owner: String, name: String, number: Int, currentlyLocked: Boolean) {
        viewModelScope.launch {
            repository.toggleLockIssue(owner, name, number, currentlyLocked)
            loadIssueDetail(owner, name, number, forceRefresh = true)
        }
    }

    fun addReaction(owner: String, name: String, number: Int, content: String) {
        viewModelScope.launch {
            repository.addIssueReaction(owner, name, number, content)
            loadIssueDetail(owner, name, number, forceRefresh = true)
        }
    }

    fun createIssue(
        owner: String,
        name: String,
        title: String,
        body: String,
        labels: List<String>,
        assignees: List<String>,
        onCreated: (IssueItem) -> Unit
    ) {
        viewModelScope.launch {
            repository.createIssue(owner, name, title, body, labels, assignees).onSuccess(onCreated)
        }
    }

    fun createLabel(owner: String, name: String, labelName: String, colorHex: String, desc: String) {
        viewModelScope.launch {
            repository.createLabel(owner, name, labelName, colorHex, desc)
            repository.getLabels(owner, name).onSuccess { _labels.value = it }
        }
    }

    fun deleteLabel(owner: String, name: String, labelName: String) {
        viewModelScope.launch {
            repository.deleteLabel(owner, name, labelName)
            repository.getLabels(owner, name).onSuccess { _labels.value = it }
        }
    }

    fun createMilestone(owner: String, name: String, title: String, desc: String) {
        viewModelScope.launch {
            repository.createMilestone(owner, name, title, desc)
            repository.getMilestones(owner, name).onSuccess { _milestones.value = it }
        }
    }
}
