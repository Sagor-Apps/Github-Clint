package dev.sagor.gitx.ui.screens.repos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.gitx.data.local.room.OfflineRepoEntity
import dev.sagor.gitx.data.repository.GitHubOpsRepository
import dev.sagor.gitx.data.repository.GitHubRepository
import dev.sagor.gitx.data.repository.OfflineRepositoryManager
import dev.sagor.gitx.data.repository.RepoDetailBundle
import dev.sagor.gitx.data.repository.RepoEventBus
import dev.sagor.gitx.data.repository.RepoMutationEvent
import dev.sagor.gitx.domain.model.OfflineDiffSummary
import dev.sagor.gitx.domain.model.OfflinePushResult
import dev.sagor.gitx.domain.model.OfflineSyncState
import dev.sagor.gitx.domain.model.RemoteConflictStatus
import dev.sagor.gitx.domain.model.Repository
import dev.sagor.gitx.domain.model.StarredList
import dev.sagor.gitx.domain.model.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class ReposViewModel(
    private val gitHubRepository: GitHubRepository,
    private val offlineRepoManager: OfflineRepositoryManager? = null,
    private val eventBus: RepoEventBus? = null
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }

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

    val offlineRepoMetaMap: StateFlow<Map<String, OfflineRepoEntity>> = (
        offlineRepoManager?.observeAllOfflineRepos()?.map { list -> list.associateBy { it.repoFullName } }
            ?: flowOf(emptyMap())
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val starredLists: StateFlow<List<StarredList>> = gitHubRepository.observeStarredLists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val cachedByCategory = mutableMapOf<String, List<Repository>>()
    private val dirtyCategories = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            eventBus?.events?.collect { ev ->
                when (ev) {
                    is RepoMutationEvent.GlobalReposChanged,
                    is RepoMutationEvent.RepoUpdated -> {
                        dirtyCategories.addAll(cachedByCategory.keys)
                    }
                    else -> Unit
                }
            }
        }
        viewModelScope.launch {
            offlineRepoMetaMap.collect { map ->
                if (_selectedTab.value == "offline") {
                    val offlineList = map.values.map { it.toDomainRepo() }
                    cachedByCategory["offline"] = offlineList
                    _reposState.value = UiState.Success(offlineList)
                }
            }
        }
        loadRepos()
    }

    fun selectTab(tab: String) {
        if (_selectedTab.value == tab) return
        _selectedTab.value = tab
        if (tab == "offline") {
            val offlineList = offlineRepoMetaMap.value.values.map { it.toDomainRepo() }
            cachedByCategory["offline"] = offlineList
            _reposState.value = UiState.Success(offlineList)
            return
        }
        val cached = cachedByCategory[tab]
        if (cached != null && !dirtyCategories.contains(tab)) {
            _reposState.value = UiState.Success(cached)
        } else {
            loadRepos()
        }
    }

    fun updateSearch(q: String) { _searchQuery.value = q }
    fun updateSort(s: String) { _sortOption.value = s }
    fun updateVisibility(v: String) { _visibilityFilter.value = v }
    fun updateLanguage(l: String?) { _languageFilter.value = l }
    fun toggleGridView() { _isGridView.value = !_isGridView.value }

    fun loadRepos(refresh: Boolean = false) {
        val cat = _selectedTab.value
        if (cat == "offline") {
            viewModelScope.launch {
                val entities = offlineRepoManager?.observeAllOfflineRepos()?.first().orEmpty()
                val list = entities.map { it.toDomainRepo() }
                cachedByCategory["offline"] = list
                _reposState.value = UiState.Success(list)
                _isRefreshing.value = false
            }
            return
        }
        val existing = cachedByCategory[cat]
        if (!refresh && existing != null && !dirtyCategories.contains(cat)) {
            _reposState.value = UiState.Success(existing)
            return
        }
        viewModelScope.launch {
            if (refresh || existing != null) _isRefreshing.value = true else _reposState.value = UiState.Loading
            gitHubRepository.getReposByCategory(
                category = cat,
                forceRefresh = refresh || dirtyCategories.contains(cat),
                onCached = { cached ->
                    cachedByCategory[cat] = cached
                    if (_selectedTab.value == cat && _reposState.value !is UiState.Success) {
                        _reposState.value = UiState.Success(cached)
                    }
                }
            )
                .onSuccess {
                    cachedByCategory[cat] = it
                    dirtyCategories.remove(cat)
                    if (_selectedTab.value == cat) {
                        _reposState.value = UiState.Success(it)
                    }
                }
                .onFailure {
                    if (_selectedTab.value == cat && existing == null) {
                        _reposState.value = UiState.Error(it.message ?: "Failed to load repositories")
                    }
                }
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

    private fun OfflineRepoEntity.toDomainRepo(): Repository {
        return runCatching { json.decodeFromString<Repository>(repoJson) }.getOrElse {
            Repository(
                id = repoFullName.hashCode().toLong(),
                name = name,
                fullName = repoFullName,
                ownerLogin = owner,
                ownerAvatarUrl = "",
                description = "Available offline · $fileCount files",
                isPrivate = false,
                isFork = false,
                isArchived = false,
                language = null,
                stargazersCount = 0,
                forksCount = 0,
                watchersCount = 0,
                openIssuesCount = 0,
                defaultBranch = branch,
                topics = emptyList(),
                licenseName = null,
                homepage = "",
                sizeKb = sizeBytes / 1024L,
                updatedAt = "",
                pushedAt = "",
                htmlUrl = "https://github.com/$repoFullName",
                cloneUrl = "https://github.com/$repoFullName.git",
                sshUrl = "git@github.com:$repoFullName.git"
            )
        }
    }
}

class RepoDetailViewModel(
    private val gitHubRepository: GitHubRepository,
    private val opsRepository: GitHubOpsRepository,
    private val offlineRepoManager: OfflineRepositoryManager? = null,
    private val eventBus: RepoEventBus? = null
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<RepoDetailBundle>>(UiState.Loading)
    val state: StateFlow<UiState<RepoDetailBundle>> = _state.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _offlineRepo = MutableStateFlow<OfflineRepoEntity?>(null)
    val offlineRepo: StateFlow<OfflineRepoEntity?> = _offlineRepo.asStateFlow()

    val syncState: StateFlow<OfflineSyncState?> = offlineRepoManager?.syncState
        ?: MutableStateFlow(null)

    private val _pendingDiffs = MutableStateFlow<List<OfflineDiffSummary>>(emptyList())
    val pendingDiffs: StateFlow<List<OfflineDiffSummary>> = _pendingDiffs.asStateFlow()

    private val _conflictStatus = MutableStateFlow<RemoteConflictStatus?>(null)
    val conflictStatus: StateFlow<RemoteConflictStatus?> = _conflictStatus.asStateFlow()

    private val _isCheckingConflict = MutableStateFlow(false)
    val isCheckingConflict: StateFlow<Boolean> = _isCheckingConflict.asStateFlow()

    private val _isPushingOffline = MutableStateFlow(false)
    val isPushingOffline: StateFlow<Boolean> = _isPushingOffline.asStateFlow()

    private val _offlineStatusMessage = MutableStateFlow<String?>(null)
    val offlineStatusMessage: StateFlow<String?> = _offlineStatusMessage.asStateFlow()

    val starredLists: StateFlow<List<StarredList>> = gitHubRepository.observeStarredLists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var loadedKey: String? = null
    private var isDirty: Boolean = false
    private var offlineObserverJob: Job? = null
    private var eventJob: Job? = null

    fun load(owner: String, name: String, forceRefresh: Boolean = false) {
        val key = "$owner/$name"
        if (offlineObserverJob == null || loadedKey != key) {
            offlineObserverJob?.cancel()
            offlineObserverJob = viewModelScope.launch {
                offlineRepoManager?.observeOfflineRepo(owner, name)?.collect { entity ->
                    _offlineRepo.value = entity
                }
            }
            eventJob?.cancel()
            eventJob = viewModelScope.launch {
                eventBus?.events?.collect { ev ->
                    if (ev.repoFullName == key) {
                        isDirty = true
                    }
                }
            }
        }

        if (!forceRefresh && !isDirty && loadedKey == key && _state.value is UiState.Success) {
            return
        }

        viewModelScope.launch {
            val hasExisting = loadedKey == key && _state.value is UiState.Success
            if (forceRefresh || hasExisting) _isRefreshing.value = true else _state.value = UiState.Loading
            gitHubRepository.getRepoDetail(
                owner = owner,
                repo = name,
                forceRefresh = forceRefresh || isDirty,
                onCached = { cached ->
                    if (_state.value !is UiState.Success || loadedKey != key) {
                        _state.value = UiState.Success(cached)
                        loadedKey = key
                    }
                }
            )
                .onSuccess {
                    loadedKey = key
                    isDirty = false
                    _state.value = UiState.Success(it)
                }
                .onFailure {
                    if (!hasExisting) {
                        _state.value = UiState.Error(it.message ?: "Failed to load repository")
                    }
                }
            _isRefreshing.value = false
        }
    }

    fun downloadOffline(owner: String, name: String, branch: String) {
        val mgr = offlineRepoManager ?: return
        viewModelScope.launch {
            mgr.downloadRepoOffline(owner, name, branch)
                .onSuccess { entity ->
                    _offlineStatusMessage.value = "Downloaded ${entity.fileCount} files for offline access"
                }
                .onFailure { err ->
                    _offlineStatusMessage.value = err.message ?: "Offline download failed"
                }
        }
    }

    fun removeOffline(owner: String, name: String) {
        val mgr = offlineRepoManager ?: return
        viewModelScope.launch {
            mgr.removeOfflineRepo(owner, name)
            _pendingDiffs.value = emptyList()
            _conflictStatus.value = null
            _offlineStatusMessage.value = "Removed offline copy"
        }
    }

    fun preparePushOfflineSheet(owner: String, name: String) {
        val mgr = offlineRepoManager ?: return
        viewModelScope.launch {
            _pendingDiffs.value = mgr.getPendingDiffs(owner, name)
            _conflictStatus.value = null
            _isCheckingConflict.value = true
            mgr.checkRemoteAhead(owner, name)
                .onSuccess { _conflictStatus.value = it }
                .onFailure { _conflictStatus.value = null }
            _isCheckingConflict.value = false
        }
    }

    fun revertPendingFile(owner: String, name: String, branch: String, path: String) {
        val mgr = offlineRepoManager ?: return
        viewModelScope.launch {
            val fileKey = "$owner/$name@$branch:$path"
            mgr.revertLocalChange(owner, name, fileKey)
            _pendingDiffs.value = mgr.getPendingDiffs(owner, name)
            _offlineStatusMessage.value = "Reverted $path"
        }
    }

    fun pushPendingChanges(
        owner: String,
        name: String,
        commitMessage: String,
        forceOverwrite: Boolean = false,
        onPushed: (OfflinePushResult.Success) -> Unit = {}
    ) {
        val mgr = offlineRepoManager ?: return
        viewModelScope.launch {
            _isPushingOffline.value = true
            mgr.pushPendingChanges(owner, name, commitMessage, forceOverwrite)
                .onSuccess { res ->
                    when (res) {
                        is OfflinePushResult.Success -> {
                            _pendingDiffs.value = emptyList()
                            _conflictStatus.value = RemoteConflictStatus.UpToDate
                            _offlineStatusMessage.value = "Pushed ${res.pushedFilesCount} file(s) (${res.commitSha.take(7)})"
                            onPushed(res)
                        }
                        is OfflinePushResult.Conflict -> {
                            _conflictStatus.value = RemoteConflictStatus.RemoteAhead(res.localBaseSha, res.remoteHeadSha)
                            _offlineStatusMessage.value = "Remote branch moved ahead (${res.remoteHeadSha.take(7)}). Review before force pushing."
                        }
                        OfflinePushResult.NothingToPush -> {
                            _offlineStatusMessage.value = "No pending local changes to push"
                        }
                    }
                }
                .onFailure { err ->
                    _offlineStatusMessage.value = err.message ?: "Push failed"
                }
            _isPushingOffline.value = false
        }
    }

    fun clearOfflineStatus() {
        _offlineStatusMessage.value = null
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
