package com.example.ui.screens.code

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.dto.CompareResponseDto
import com.example.data.repository.FileViewData
import com.example.data.repository.GitHubRepository
import com.example.domain.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CodeViewModel(
    private val repository: GitHubRepository
) : ViewModel() {

    private val _contentsState = MutableStateFlow<UiState<List<RepoContent>>>(UiState.Loading)
    val contentsState: StateFlow<UiState<List<RepoContent>>> = _contentsState.asStateFlow()

    private val _branches = MutableStateFlow<List<RepoBranch>>(emptyList())
    val branches: StateFlow<List<RepoBranch>> = _branches.asStateFlow()

    private val _tags = MutableStateFlow<List<RepoTag>>(emptyList())
    val tags: StateFlow<List<RepoTag>> = _tags.asStateFlow()

    private val _fileState = MutableStateFlow<UiState<FileViewData>>(UiState.Loading)
    val fileState: StateFlow<UiState<FileViewData>> = _fileState.asStateFlow()

    private val _blameState = MutableStateFlow<List<BlameRangeItem>>(emptyList())
    val blameState: StateFlow<List<BlameRangeItem>> = _blameState.asStateFlow()

    private val _commitsState = MutableStateFlow<UiState<List<CommitItem>>>(UiState.Loading)
    val commitsState: StateFlow<UiState<List<CommitItem>>> = _commitsState.asStateFlow()

    private val _commitDetailState = MutableStateFlow<UiState<CommitDetail>>(UiState.Loading)
    val commitDetailState: StateFlow<UiState<CommitDetail>> = _commitDetailState.asStateFlow()

    private val _compareState = MutableStateFlow<CompareResponseDto?>(null)
    val compareState: StateFlow<CompareResponseDto?> = _compareState.asStateFlow()

    // Multi-file staging queue across browser & editor
    private val _stagedChanges = MutableStateFlow<List<StagedFileChange>>(emptyList())
    val stagedChanges: StateFlow<List<StagedFileChange>> = _stagedChanges.asStateFlow()

    private val _commitInProgress = MutableStateFlow(false)
    val commitInProgress: StateFlow<Boolean> = _commitInProgress.asStateFlow()

    fun loadDirectory(owner: String, name: String, branch: String, path: String) {
        viewModelScope.launch {
            _contentsState.value = UiState.Loading
            repository.getContents(owner, name, path, branch)
                .onSuccess { _contentsState.value = UiState.Success(it) }
                .onFailure { _contentsState.value = UiState.Error(it.message ?: "Failed to load directory") }
            if (_branches.value.isEmpty()) {
                repository.getRepoDetail(owner, name).onSuccess { _branches.value = it.branches }
                repository.getTags(owner, name).onSuccess { _tags.value = it }
            }
        }
    }

    fun loadFile(owner: String, name: String, branch: String, path: String) {
        viewModelScope.launch {
            _fileState.value = UiState.Loading
            _blameState.value = emptyList()
            repository.getFileContent(owner, name, path, branch)
                .onSuccess { _fileState.value = UiState.Success(it) }
                .onFailure { _fileState.value = UiState.Error(it.message ?: "Failed to load file") }
        }
    }

    fun loadBlame(owner: String, name: String, branch: String, path: String) {
        viewModelScope.launch {
            repository.getFileBlame(owner, name, branch, path).onSuccess { _blameState.value = it }
        }
    }

    fun loadCommits(owner: String, name: String, branch: String, path: String? = null, author: String? = null) {
        viewModelScope.launch {
            _commitsState.value = UiState.Loading
            repository.getCommits(owner, name, branch, path, author)
                .onSuccess { _commitsState.value = UiState.Success(it) }
                .onFailure { _commitsState.value = UiState.Error(it.message ?: "Failed to load commits") }
        }
    }

    fun loadCommitDetail(owner: String, name: String, sha: String) {
        viewModelScope.launch {
            _commitDetailState.value = UiState.Loading
            repository.getCommitDetail(owner, name, sha)
                .onSuccess { _commitDetailState.value = UiState.Success(it) }
                .onFailure { _commitDetailState.value = UiState.Error(it.message ?: "Failed to load commit") }
        }
    }

    fun compareBranches(owner: String, name: String, base: String, head: String) {
        viewModelScope.launch {
            repository.compareBranches(owner, name, base, head).onSuccess { _compareState.value = it }
        }
    }

    fun createBranch(owner: String, name: String, newBranch: String, fromSha: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.createBranch(owner, name, newBranch, fromSha).onSuccess {
                repository.getRepoDetail(owner, name).onSuccess { _branches.value = it.branches }
                onDone()
            }
        }
    }

    fun stageChange(change: StagedFileChange) {
        _stagedChanges.value = _stagedChanges.value.filterNot { it.path == change.path } + change
    }

    fun unstagePath(path: String) {
        _stagedChanges.value = _stagedChanges.value.filterNot { it.path == path }
    }

    fun clearStaged() {
        _stagedChanges.value = emptyList()
    }

    fun commitStaged(
        owner: String,
        name: String,
        baseBranch: String,
        targetBranch: String,
        createNewBranch: Boolean,
        message: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val changes = _stagedChanges.value
        if (changes.isEmpty()) return
        viewModelScope.launch {
            _commitInProgress.value = true
            repository.commitStagedChanges(
                owner, name, baseBranch, targetBranch, createNewBranch, message, changes
            ).onSuccess { sha ->
                _stagedChanges.value = emptyList()
                _commitInProgress.value = false
                onSuccess(sha)
            }.onFailure { err ->
                _commitInProgress.value = false
                onError(err.message ?: "Commit failed")
            }
        }
    }

    fun commitSingleFile(
        owner: String,
        name: String,
        baseBranch: String,
        targetBranch: String,
        createNewBranch: Boolean,
        message: String,
        change: StagedFileChange,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _commitInProgress.value = true
            repository.commitStagedChanges(
                owner, name, baseBranch, targetBranch, createNewBranch, message, listOf(change)
            ).onSuccess { sha ->
                _commitInProgress.value = false
                onSuccess(sha)
            }.onFailure { err ->
                _commitInProgress.value = false
                onError(err.message ?: "Commit failed")
            }
        }
    }
}
