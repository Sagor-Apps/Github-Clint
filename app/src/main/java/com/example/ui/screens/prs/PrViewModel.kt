package com.example.ui.screens.prs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.GitHubRepository
import com.example.data.repository.PrDetailBundle
import com.example.domain.model.PullRequestItem
import com.example.domain.model.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PrViewModel(
    private val repository: GitHubRepository
) : ViewModel() {

    private val _listState = MutableStateFlow<UiState<List<PullRequestItem>>>(UiState.Loading)
    val listState: StateFlow<UiState<List<PullRequestItem>>> = _listState.asStateFlow()

    private val _detailState = MutableStateFlow<UiState<PrDetailBundle>>(UiState.Loading)
    val detailState: StateFlow<UiState<PrDetailBundle>> = _detailState.asStateFlow()

    private val _viewedFiles = MutableStateFlow<Set<String>>(emptySet())
    val viewedFiles: StateFlow<Set<String>> = _viewedFiles.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    fun loadPullRequests(owner: String, name: String, state: String = "open") {
        viewModelScope.launch {
            _listState.value = UiState.Loading
            repository.getPullRequests(owner, name, state)
                .onSuccess { _listState.value = UiState.Success(it) }
                .onFailure { _listState.value = UiState.Error(it.message ?: "Failed to load PRs") }
        }
    }

    fun loadPrDetail(owner: String, name: String, number: Int) {
        viewModelScope.launch {
            _detailState.value = UiState.Loading
            repository.getPullRequestDetail(owner, name, number)
                .onSuccess { _detailState.value = UiState.Success(it) }
                .onFailure { _detailState.value = UiState.Error(it.message ?: "Failed to load PR detail") }
        }
    }

    fun toggleFileViewed(filename: String) {
        val cur = _viewedFiles.value
        _viewedFiles.value = if (filename in cur) cur - filename else cur + filename
    }

    fun addComment(owner: String, name: String, number: Int, body: String) {
        viewModelScope.launch {
            repository.addIssueComment(owner, name, number, body)
            loadPrDetail(owner, name, number)
        }
    }

    fun addInlineComment(owner: String, name: String, number: Int, commitSha: String, path: String, line: Int, body: String) {
        viewModelScope.launch {
            repository.addPrInlineComment(owner, name, number, commitSha, path, line, body)
                .onSuccess {
                    _actionMessage.value = "Inline review comment added on $path:$line"
                    loadPrDetail(owner, name, number)
                }
                .onFailure { _actionMessage.value = it.message ?: "Failed to add inline comment" }
        }
    }

    fun submitReview(owner: String, name: String, number: Int, event: String, body: String) {
        viewModelScope.launch {
            repository.submitPrReview(owner, name, number, event, body)
                .onSuccess {
                    _actionMessage.value = "Review submitted ($event)"
                    loadPrDetail(owner, name, number)
                }
                .onFailure { _actionMessage.value = it.message ?: "Review submission failed" }
        }
    }

    fun mergePr(owner: String, name: String, number: Int, method: String, title: String?) {
        viewModelScope.launch {
            repository.mergePr(owner, name, number, method, title)
                .onSuccess {
                    _actionMessage.value = "Pull Request merged via $method!"
                    loadPrDetail(owner, name, number)
                }
                .onFailure { _actionMessage.value = it.message ?: "Merge failed" }
        }
    }

    fun updateBranch(owner: String, name: String, number: Int) {
        viewModelScope.launch {
            repository.updatePrBranch(owner, name, number)
                .onSuccess {
                    _actionMessage.value = "Branch updated with base"
                    loadPrDetail(owner, name, number)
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
