package dev.sagor.gitx.ui.screens.code

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.gitx.data.local.room.OfflineRepoEntity
import dev.sagor.gitx.data.remote.dto.CompareResponseDto
import dev.sagor.gitx.data.repository.FileViewData
import dev.sagor.gitx.data.repository.GitHubRepository
import dev.sagor.gitx.data.repository.OfflineRepositoryManager
import dev.sagor.gitx.data.repository.RepoEventBus
import dev.sagor.gitx.data.repository.RepoMutationEvent
import dev.sagor.gitx.domain.model.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class CodeViewModel(
    private val repository: GitHubRepository,
    private val offlineRepoManager: OfflineRepositoryManager? = null,
    private val eventBus: RepoEventBus? = null
) : ViewModel() {

    private val _contentsState = MutableStateFlow<UiState<List<RepoContent>>>(UiState.Loading)
    val contentsState: StateFlow<UiState<List<RepoContent>>> = _contentsState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _fileSearchQuery = MutableStateFlow("")
    val fileSearchQuery: StateFlow<String> = _fileSearchQuery.asStateFlow()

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

    private val _offlineRepo = MutableStateFlow<OfflineRepoEntity?>(null)
    val offlineRepo: StateFlow<OfflineRepoEntity?> = _offlineRepo.asStateFlow()

    // Multi-file staging queue across browser & editor
    private val _stagedChanges = MutableStateFlow<List<StagedFileChange>>(emptyList())
    val stagedChanges: StateFlow<List<StagedFileChange>> = _stagedChanges.asStateFlow()

    private val _commitInProgress = MutableStateFlow(false)
    val commitInProgress: StateFlow<Boolean> = _commitInProgress.asStateFlow()

    private var loadedDirKey: String? = null
    private var loadedFileKey: String? = null
    private var loadedCommitsKey: String? = null
    private var loadedCommitDetailKey: String? = null
    private var observedRepoFullName: String? = null
    private var dirtyDir = false
    private var dirtyFile = false
    private var dirtyCommits = false
    private var offlineObserverJob: Job? = null
    private var eventJob: Job? = null

    private fun ensureObservers(owner: String, name: String) {
        val fullName = "$owner/$name"
        if (observedRepoFullName == fullName) return
        observedRepoFullName = fullName
        offlineObserverJob?.cancel()
        offlineObserverJob = viewModelScope.launch {
            offlineRepoManager?.observeOfflineRepo(owner, name)?.collect { _offlineRepo.value = it }
        }
        eventJob?.cancel()
        eventJob = viewModelScope.launch {
            eventBus?.events?.collect { ev ->
                if (ev is RepoMutationEvent.CodeChanged && ev.repoFullName == fullName) {
                    dirtyDir = true
                    dirtyFile = true
                    dirtyCommits = true
                }
            }
        }
    }

    fun observeRepo(owner: String, name: String) {
        ensureObservers(owner, name)
    }

    fun updateFileSearchQuery(q: String) {
        _fileSearchQuery.value = q
    }

    fun isNetworkAvailable(): Boolean = offlineRepoManager?.isNetworkAvailable() ?: true

    fun loadDirectory(owner: String, name: String, branch: String, path: String, forceRefresh: Boolean = false) {
        ensureObservers(owner, name)
        val key = "$owner/$name@$branch:$path"
        if (!forceRefresh && !dirtyDir && loadedDirKey == key && _contentsState.value is UiState.Success) {
            return
        }
        viewModelScope.launch {
            val hasExisting = loadedDirKey == key && _contentsState.value is UiState.Success
            if (forceRefresh || hasExisting) _isRefreshing.value = true else _contentsState.value = UiState.Loading
            repository.getContents(owner, name, path, branch, forceRefresh = forceRefresh || dirtyDir)
                .onSuccess {
                    loadedDirKey = key
                    dirtyDir = false
                    _contentsState.value = UiState.Success(it)
                }
                .onFailure {
                    if (!hasExisting) {
                        _contentsState.value = UiState.Error(it.message ?: "Failed to load directory")
                    }
                }
            if (_branches.value.isEmpty()) {
                repository.getRepoDetail(owner, name).onSuccess { _branches.value = it.branches }
                repository.getTags(owner, name).onSuccess { _tags.value = it }
            }
            _isRefreshing.value = false
        }
    }

    fun loadFile(owner: String, name: String, branch: String, path: String, forceRefresh: Boolean = false) {
        ensureObservers(owner, name)
        val key = "$owner/$name@$branch:$path"
        if (!forceRefresh && !dirtyFile && loadedFileKey == key && _fileState.value is UiState.Success) {
            return
        }
        viewModelScope.launch {
            val hasExisting = loadedFileKey == key && _fileState.value is UiState.Success
            if (forceRefresh || hasExisting) _isRefreshing.value = true else _fileState.value = UiState.Loading
            if (!hasExisting) _blameState.value = emptyList()
            repository.getFileContent(owner, name, path, branch)
                .onSuccess {
                    loadedFileKey = key
                    dirtyFile = false
                    _fileState.value = UiState.Success(it)
                }
                .onFailure {
                    if (!hasExisting) {
                        _fileState.value = UiState.Error(it.message ?: "Failed to load file")
                    }
                }
            _isRefreshing.value = false
        }
    }

    fun loadBlame(owner: String, name: String, branch: String, path: String) {
        viewModelScope.launch {
            repository.getFileBlame(owner, name, branch, path).onSuccess { _blameState.value = it }
        }
    }

    fun loadCommits(owner: String, name: String, branch: String, path: String? = null, author: String? = null, forceRefresh: Boolean = false) {
        ensureObservers(owner, name)
        val key = "$owner/$name@$branch:${path.orEmpty()}:${author.orEmpty()}"
        if (!forceRefresh && !dirtyCommits && loadedCommitsKey == key && _commitsState.value is UiState.Success) {
            return
        }
        viewModelScope.launch {
            val hasExisting = loadedCommitsKey == key && _commitsState.value is UiState.Success
            if (forceRefresh || hasExisting) _isRefreshing.value = true else _commitsState.value = UiState.Loading
            repository.getCommits(owner, name, branch, path, author)
                .onSuccess {
                    loadedCommitsKey = key
                    dirtyCommits = false
                    _commitsState.value = UiState.Success(it)
                }
                .onFailure {
                    if (!hasExisting) {
                        _commitsState.value = UiState.Error(it.message ?: "Failed to load commits")
                    }
                }
            _isRefreshing.value = false
        }
    }

    fun loadCommitDetail(owner: String, name: String, sha: String, forceRefresh: Boolean = false) {
        ensureObservers(owner, name)
        val key = "$owner/$name@$sha"
        if (!forceRefresh && loadedCommitDetailKey == key && _commitDetailState.value is UiState.Success) {
            return
        }
        viewModelScope.launch {
            if (!forceRefresh) _commitDetailState.value = UiState.Loading
            repository.getCommitDetail(owner, name, sha)
                .onSuccess {
                    loadedCommitDetailKey = key
                    _commitDetailState.value = UiState.Success(it)
                }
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
                repository.getRepoDetail(owner, name, forceRefresh = true).onSuccess { _branches.value = it.branches }
                onDone()
            }
        }
    }

    fun saveOfflineEdit(
        owner: String,
        name: String,
        branch: String,
        path: String,
        content: String,
        isNew: Boolean,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val mgr = offlineRepoManager ?: run {
            onError("Offline mode is not available for this repository")
            return
        }
        viewModelScope.launch {
            mgr.saveLocalEdit(owner, name, branch, path, content, isNew)
                .onSuccess {
                    dirtyDir = true
                    dirtyFile = true
                    onSuccess()
                }
                .onFailure { err ->
                    onError(err.message ?: "Failed to save offline edit")
                }
        }
    }

    fun deleteOfflineFile(
        owner: String,
        name: String,
        branch: String,
        path: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val mgr = offlineRepoManager ?: run {
            onError("Offline mode is not available for this repository")
            return
        }
        viewModelScope.launch {
            mgr.deleteLocalFile(owner, name, branch, path)
                .onSuccess {
                    dirtyDir = true
                    loadDirectory(owner, name, branch, path.substringBeforeLast('/', ""), forceRefresh = true)
                    onSuccess()
                }
                .onFailure { err ->
                    onError(err.message ?: "Failed to delete file locally")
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
                dirtyDir = true
                dirtyFile = true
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
                dirtyDir = true
                dirtyFile = true
                onSuccess(sha)
            }.onFailure { err ->
                _commitInProgress.value = false
                onError(err.message ?: "Commit failed")
            }
        }
    }
}
