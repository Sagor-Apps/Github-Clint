package com.example.ui.screens.gists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.GitHubOpsRepository
import com.example.domain.model.GistItem
import com.example.domain.model.IssueComment
import com.example.domain.model.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class GistsViewModel(
    private val opsRepo: GitHubOpsRepository
) : ViewModel() {

    private val _selectedTab = MutableStateFlow("mine")
    val selectedTab: StateFlow<String> = _selectedTab.asStateFlow()

    private val _listState = MutableStateFlow<UiState<List<GistItem>>>(UiState.Loading)
    val listState: StateFlow<UiState<List<GistItem>>> = _listState.asStateFlow()

    private val _detailState = MutableStateFlow<UiState<Pair<GistItem, List<IssueComment>>>>(UiState.Loading)
    val detailState: StateFlow<UiState<Pair<GistItem, List<IssueComment>>>> = _detailState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        loadGists()
    }

    fun selectTab(tab: String) {
        _selectedTab.value = tab
        loadGists()
    }

    fun loadGists() {
        viewModelScope.launch {
            _listState.value = UiState.Loading
            opsRepo.getGists(_selectedTab.value)
                .onSuccess { _listState.value = UiState.Success(it) }
                .onFailure { _listState.value = UiState.Error(it.message ?: "Failed to load gists") }
        }
    }

    fun loadDetail(gistId: String) {
        viewModelScope.launch {
            _detailState.value = UiState.Loading
            opsRepo.getGistDetail(gistId)
                .onSuccess { _detailState.value = UiState.Success(it) }
                .onFailure { _detailState.value = UiState.Error(it.message ?: "Failed to load gist") }
        }
    }

    fun createGist(description: String, isPublic: Boolean, files: Map<String, String>, onCreated: (GistItem) -> Unit) {
        viewModelScope.launch {
            opsRepo.createGist(description, isPublic, files)
                .onSuccess {
                    _statusMessage.value = "Gist created"
                    loadGists()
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
                    loadGists()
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
                .onSuccess { loadDetail(gistId) }
                .onFailure { _statusMessage.value = it.message ?: "Comment failed" }
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }
}
