package dev.sagor.gitx.ui.screens.repos

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.gitx.data.remote.dto.UpdateRepoRequest
import dev.sagor.gitx.data.repository.GitHubOpsRepository
import dev.sagor.gitx.data.repository.GitHubRepository
import dev.sagor.gitx.data.repository.RepoEventBus
import dev.sagor.gitx.data.repository.RepoInsightsBundle
import dev.sagor.gitx.data.repository.RepoMutationEvent
import dev.sagor.gitx.domain.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RepoSettingsBundle(
    val repo: Repository,
    val branches: List<RepoBranch>,
    val collaborators: List<GitUser>,
    val webhooks: List<RepoWebhook>,
    val deployKeys: List<DeployKeyItem>,
    val secrets: List<ActionSecretItem>,
    val variables: List<ActionVariableItem>
)

class RepoExtraViewModel(
    private val gitHubRepo: GitHubRepository,
    private val opsRepo: GitHubOpsRepository,
    private val eventBus: RepoEventBus? = null
) : ViewModel() {

    private val _releasesState = MutableStateFlow<UiState<List<ReleaseItem>>>(UiState.Loading)
    val releasesState: StateFlow<UiState<List<ReleaseItem>>> = _releasesState.asStateFlow()

    private val _insightsState = MutableStateFlow<UiState<RepoInsightsBundle>>(UiState.Loading)
    val insightsState: StateFlow<UiState<RepoInsightsBundle>> = _insightsState.asStateFlow()

    private val _settingsState = MutableStateFlow<UiState<RepoSettingsBundle>>(UiState.Loading)
    val settingsState: StateFlow<UiState<RepoSettingsBundle>> = _settingsState.asStateFlow()

    private val _discussionsState = MutableStateFlow<UiState<Triple<String, List<DiscussionCategory>, List<DiscussionItem>>>>(UiState.Loading)
    val discussionsState: StateFlow<UiState<Triple<String, List<DiscussionCategory>, List<DiscussionItem>>>> = _discussionsState.asStateFlow()

    private val _projectsState = MutableStateFlow<UiState<List<ProjectV2Board>>>(UiState.Loading)
    val projectsState: StateFlow<UiState<List<ProjectV2Board>>> = _projectsState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var loadedReleasesKey: String? = null
    private var loadedInsightsKey: String? = null
    private var loadedSettingsKey: String? = null
    private var loadedDiscussionsKey: String? = null
    private var loadedProjectsKey: String? = null

    init {
        viewModelScope.launch {
            eventBus?.events?.collect { ev ->
                if (ev is RepoMutationEvent.RepoUpdated) {
                    if (loadedSettingsKey == ev.repoFullName) loadedSettingsKey = null
                    if (loadedReleasesKey == ev.repoFullName) loadedReleasesKey = null
                }
            }
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    // --- Releases ---
    fun loadReleases(owner: String, repo: String, forceRefresh: Boolean = false) {
        val key = "$owner/$repo"
        if (!forceRefresh && loadedReleasesKey == key && _releasesState.value is UiState.Success) return
        viewModelScope.launch {
            if (!forceRefresh) _releasesState.value = UiState.Loading
            opsRepo.getReleases(owner, repo)
                .onSuccess {
                    loadedReleasesKey = key
                    _releasesState.value = UiState.Success(it)
                }
                .onFailure { _releasesState.value = UiState.Error(it.message ?: "Failed to load releases") }
        }
    }

    fun createRelease(
        owner: String,
        repo: String,
        tag: String,
        target: String?,
        name: String,
        body: String,
        draft: Boolean,
        prerelease: Boolean,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            opsRepo.createRelease(owner, repo, tag, target, name, body, draft, prerelease)
                .onSuccess {
                    _statusMessage.value = "Release $tag published"
                    loadReleases(owner, repo, forceRefresh = true)
                    onDone()
                }
                .onFailure { _statusMessage.value = it.message ?: "Failed to create release" }
        }
    }

    fun deleteRelease(owner: String, repo: String, releaseId: Long) {
        viewModelScope.launch {
            opsRepo.deleteRelease(owner, repo, releaseId)
                .onSuccess {
                    _statusMessage.value = "Release deleted"
                    loadReleases(owner, repo, forceRefresh = true)
                }
                .onFailure { _statusMessage.value = it.message ?: "Delete failed" }
        }
    }

    fun downloadAsset(context: Context, asset: ReleaseAssetItem) {
        runCatching {
            val url = asset.browserDownloadUrl.trim()
            require(url.startsWith("http://") || url.startsWith("https://")) { "Invalid download URL" }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                ?: error("DownloadManager unavailable")
            val safeName = asset.name.substringAfterLast('/').ifBlank { "asset.bin" }
            val req = DownloadManager.Request(Uri.parse(url))
                .setTitle(safeName)
                .setDescription("Downloading release asset")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
            dm.enqueue(req)
            _statusMessage.value = "Downloading $safeName..."
        }.onFailure {
            _statusMessage.value = it.message ?: "Download failed"
        }
    }

    // --- Insights ---
    fun loadInsights(owner: String, repo: String, forceRefresh: Boolean = false) {
        val key = "$owner/$repo"
        if (!forceRefresh && loadedInsightsKey == key && _insightsState.value is UiState.Success) return
        viewModelScope.launch {
            if (!forceRefresh) _insightsState.value = UiState.Loading
            opsRepo.getRepoInsights(owner, repo)
                .onSuccess {
                    loadedInsightsKey = key
                    _insightsState.value = UiState.Success(it)
                }
                .onFailure { _insightsState.value = UiState.Error(it.message ?: "Failed to load insights") }
        }
    }

    // --- Repo Settings ---
    fun loadSettings(owner: String, repo: String, forceRefresh: Boolean = false) {
        val key = "$owner/$repo"
        if (!forceRefresh && loadedSettingsKey == key && _settingsState.value is UiState.Success) return
        viewModelScope.launch {
            if (!forceRefresh) _settingsState.value = UiState.Loading
            val detail = gitHubRepo.getRepoDetail(owner, repo, forceRefresh = forceRefresh)
            if (detail.isFailure) {
                _settingsState.value = UiState.Error(detail.exceptionOrNull()?.message ?: "Failed to load settings")
                return@launch
            }
            val bundle = detail.getOrThrow()
            val collabs = opsRepo.getCollaborators(owner, repo).getOrDefault(emptyList())
            val hooks = opsRepo.getWebhooks(owner, repo).getOrDefault(emptyList())
            val keys = opsRepo.getDeployKeys(owner, repo).getOrDefault(emptyList())
            val secrets = opsRepo.getSecrets(owner, repo).getOrDefault(emptyList())
            val vars = opsRepo.getVariables(owner, repo).getOrDefault(emptyList())
            loadedSettingsKey = key
            _settingsState.value = UiState.Success(
                RepoSettingsBundle(bundle.repo, bundle.branches, collabs, hooks, keys, secrets, vars)
            )
        }
    }

    fun updateGeneral(
        owner: String,
        repo: String,
        newName: String,
        description: String,
        homepage: String,
        isPrivate: Boolean,
        defaultBranch: String,
        hasIssues: Boolean,
        hasWiki: Boolean,
        hasProjects: Boolean,
        hasDiscussions: Boolean,
        archived: Boolean,
        topicsCsv: String
    ) {
        viewModelScope.launch {
            opsRepo.updateRepoSettings(
                owner,
                repo,
                UpdateRepoRequest(
                    name = newName.trim().ifBlank { null },
                    description = description,
                    homepage = homepage,
                    isPrivate = isPrivate,
                    defaultBranch = defaultBranch.ifBlank { null },
                    hasIssues = hasIssues,
                    hasWiki = hasWiki,
                    hasProjects = hasProjects,
                    hasDiscussions = hasDiscussions,
                    archived = archived
                )
            ).onSuccess { updated ->
                val topics = topicsCsv.split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }
                opsRepo.replaceRepoTopics(owner, updated.name, topics)
                _statusMessage.value = "Settings saved"
                loadSettings(owner, updated.name, forceRefresh = true)
            }.onFailure {
                _statusMessage.value = it.message ?: "Save failed"
            }
        }
    }

    fun addCollaborator(owner: String, repo: String, username: String) {
        if (username.isBlank()) return
        viewModelScope.launch {
            opsRepo.addCollaborator(owner, repo, username.trim())
                .onSuccess { _statusMessage.value = "Invited @$username"; loadSettings(owner, repo, forceRefresh = true) }
                .onFailure { _statusMessage.value = it.message ?: "Failed to add collaborator" }
        }
    }

    fun removeCollaborator(owner: String, repo: String, username: String) {
        viewModelScope.launch {
            opsRepo.removeCollaborator(owner, repo, username)
                .onSuccess { _statusMessage.value = "Removed @$username"; loadSettings(owner, repo, forceRefresh = true) }
                .onFailure { _statusMessage.value = it.message ?: "Failed to remove collaborator" }
        }
    }

    fun createWebhook(owner: String, repo: String, url: String) {
        if (url.isBlank()) return
        viewModelScope.launch {
            opsRepo.createWebhook(owner, repo, url.trim())
                .onSuccess { _statusMessage.value = "Webhook added"; loadSettings(owner, repo, forceRefresh = true) }
                .onFailure { _statusMessage.value = it.message ?: "Webhook creation failed" }
        }
    }

    fun deleteWebhook(owner: String, repo: String, id: Long) {
        viewModelScope.launch {
            opsRepo.deleteWebhook(owner, repo, id)
                .onSuccess { _statusMessage.value = "Webhook deleted"; loadSettings(owner, repo, forceRefresh = true) }
                .onFailure { _statusMessage.value = it.message ?: "Webhook delete failed" }
        }
    }

    fun createDeployKey(owner: String, repo: String, title: String, key: String, readOnly: Boolean) {
        if (title.isBlank() || key.isBlank()) return
        viewModelScope.launch {
            opsRepo.createDeployKey(owner, repo, title.trim(), key.trim(), readOnly)
                .onSuccess { _statusMessage.value = "Deploy key added"; loadSettings(owner, repo, forceRefresh = true) }
                .onFailure { _statusMessage.value = it.message ?: "Failed to add deploy key" }
        }
    }

    fun deleteDeployKey(owner: String, repo: String, id: Long) {
        viewModelScope.launch {
            opsRepo.deleteDeployKey(owner, repo, id)
                .onSuccess { _statusMessage.value = "Deploy key deleted"; loadSettings(owner, repo, forceRefresh = true) }
                .onFailure { _statusMessage.value = it.message ?: "Delete failed" }
        }
    }

    fun putSecret(owner: String, repo: String, name: String, value: String) {
        if (name.isBlank() || value.isBlank()) return
        viewModelScope.launch {
            opsRepo.putSecret(owner, repo, name.trim().uppercase(), value)
                .onSuccess { _statusMessage.value = "Encrypted secret saved"; loadSettings(owner, repo, forceRefresh = true) }
                .onFailure { _statusMessage.value = it.message ?: "Secret encryption/save failed" }
        }
    }

    fun deleteSecret(owner: String, repo: String, name: String) {
        viewModelScope.launch {
            opsRepo.deleteSecret(owner, repo, name)
                .onSuccess { _statusMessage.value = "Secret deleted"; loadSettings(owner, repo, forceRefresh = true) }
                .onFailure { _statusMessage.value = it.message ?: "Delete failed" }
        }
    }

    fun createVariable(owner: String, repo: String, name: String, value: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            opsRepo.createVariable(owner, repo, name.trim().uppercase(), value)
                .onSuccess { _statusMessage.value = "Variable saved"; loadSettings(owner, repo, forceRefresh = true) }
                .onFailure { _statusMessage.value = it.message ?: "Failed to save variable" }
        }
    }

    fun deleteVariable(owner: String, repo: String, name: String) {
        viewModelScope.launch {
            opsRepo.deleteVariable(owner, repo, name)
                .onSuccess { _statusMessage.value = "Variable deleted"; loadSettings(owner, repo, forceRefresh = true) }
                .onFailure { _statusMessage.value = it.message ?: "Delete failed" }
        }
    }

    fun deleteRepository(owner: String, repo: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            opsRepo.deleteRepo(owner, repo)
                .onSuccess { onDeleted() }
                .onFailure { _statusMessage.value = it.message ?: "Delete repository failed" }
        }
    }

    // --- Discussions ---
    fun loadDiscussions(owner: String, repo: String, forceRefresh: Boolean = false) {
        val key = "$owner/$repo"
        if (!forceRefresh && loadedDiscussionsKey == key && _discussionsState.value is UiState.Success) return
        viewModelScope.launch {
            if (!forceRefresh) _discussionsState.value = UiState.Loading
            opsRepo.getDiscussions(owner, repo)
                .onSuccess {
                    loadedDiscussionsKey = key
                    _discussionsState.value = UiState.Success(it)
                }
                .onFailure { _discussionsState.value = UiState.Error(it.message ?: "Failed to load discussions") }
        }
    }

    fun createDiscussion(owner: String, repo: String, repoNodeId: String, categoryId: String, title: String, body: String, onDone: () -> Unit) {
        if (repoNodeId.isBlank() || categoryId.isBlank() || title.isBlank()) return
        viewModelScope.launch {
            opsRepo.createDiscussion(repoNodeId, categoryId, title, body)
                .onSuccess {
                    _statusMessage.value = "Discussion created"
                    loadDiscussions(owner, repo, forceRefresh = true)
                    onDone()
                }
                .onFailure { _statusMessage.value = it.message ?: "Failed to create discussion" }
        }
    }

    fun toggleUpvoteDiscussion(owner: String, repo: String, item: DiscussionItem) {
        viewModelScope.launch {
            opsRepo.upvoteDiscussion(item.id, item.viewerHasUpvoted)
                .onSuccess { loadDiscussions(owner, repo, forceRefresh = true) }
                .onFailure { _statusMessage.value = it.message ?: "Vote failed" }
        }
    }

    fun addDiscussionComment(owner: String, repo: String, id: String, body: String) {
        if (body.isBlank()) return
        viewModelScope.launch {
            opsRepo.addDiscussionComment(id, body)
                .onSuccess { _statusMessage.value = "Reply posted"; loadDiscussions(owner, repo, forceRefresh = true) }
                .onFailure { _statusMessage.value = it.message ?: "Comment failed" }
        }
    }

    // --- Projects v2 ---
    fun loadProjects(owner: String, repo: String, forceRefresh: Boolean = false) {
        val key = "$owner/$repo"
        if (!forceRefresh && loadedProjectsKey == key && _projectsState.value is UiState.Success) return
        viewModelScope.launch {
            if (!forceRefresh) _projectsState.value = UiState.Loading
            opsRepo.getProjectsV2(owner, repo)
                .onSuccess {
                    loadedProjectsKey = key
                    _projectsState.value = UiState.Success(it)
                }
                .onFailure { _projectsState.value = UiState.Error(it.message ?: "Failed to load projects") }
        }
    }

    fun moveCard(owner: String, repo: String, projectId: String, itemId: String, fieldId: String, optionId: String) {
        viewModelScope.launch {
            opsRepo.moveProjectItem(projectId, itemId, fieldId, optionId)
                .onSuccess { _statusMessage.value = "Card moved"; loadProjects(owner, repo, forceRefresh = true) }
                .onFailure { _statusMessage.value = it.message ?: "Move failed" }
        }
    }

    fun addDraftCard(owner: String, repo: String, projectId: String, title: String, body: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            opsRepo.addProjectDraftItem(projectId, title, body)
                .onSuccess { _statusMessage.value = "Draft item added"; loadProjects(owner, repo, forceRefresh = true) }
                .onFailure { _statusMessage.value = it.message ?: "Failed to add item" }
        }
    }
}
