package dev.sagor.gitx.data.repository

import dev.sagor.gitx.data.local.room.GitxDatabase
import dev.sagor.gitx.data.local.room.PendingActionEntity
import dev.sagor.gitx.data.remote.api.GitHubRestApi
import dev.sagor.gitx.data.remote.dto.*
import dev.sagor.gitx.data.remote.graphql.GitHubGraphQL
import dev.sagor.gitx.domain.model.*
import dev.sagor.gitx.util.NaClSealedBox
import kotlinx.serialization.Serializable
import retrofit2.HttpException
import retrofit2.Response

class GitHubOpsRepository(
    private val api: GitHubRestApi,
    private val db: GitxDatabase,
    private val swrCache: SwrCacheHelper? = null,
    private val eventBus: RepoEventBus? = null
) {
    private val notificationDao = db.notificationDao()
    private val pendingActionDao = db.pendingActionDao()

    private fun <T> Response<T>.ensureSuccess(): Response<T> {
        if (!isSuccessful) throw HttpException(this)
        return this
    }

    private fun GraphQLResponse.ensureNoErrors(): GraphQLResponse {
        val msg = errors?.firstOrNull()?.message
        if (!msg.isNullOrBlank()) throw IllegalStateException(msg)
        return this
    }

    // --- GitHub Actions ---
    suspend fun getWorkflows(owner: String, repo: String): Result<List<WorkflowItem>> = runCatching {
        api.getWorkflows(owner, repo).workflows.map { WorkflowItem(it.id, it.name, it.path, it.state, it.htmlUrl) }
    }

    suspend fun toggleWorkflow(owner: String, repo: String, workflowId: Long, enable: Boolean): Result<Unit> = runCatching {
        val resp = if (enable) api.enableWorkflow(owner, repo, workflowId) else api.disableWorkflow(owner, repo, workflowId)
        resp.ensureSuccess()
        eventBus?.emit(RepoMutationEvent.ActionsChanged("$owner/$repo"))
        Unit
    }

    suspend fun dispatchWorkflow(owner: String, repo: String, workflowId: Long, ref: String, inputs: Map<String, String>): Result<Unit> = runCatching {
        api.dispatchWorkflow(owner, repo, workflowId, WorkflowDispatchRequest(ref, inputs)).ensureSuccess()
        val fullName = "$owner/$repo"
        swrCache?.invalidatePrefix("actions:$fullName")
        eventBus?.emit(RepoMutationEvent.ActionsChanged(fullName))
        Unit
    }

    suspend fun getWorkflowRuns(
        owner: String,
        repo: String,
        status: String? = null,
        branch: String? = null,
        forceRefresh: Boolean = false
    ): Result<List<WorkflowRunItem>> {
        val fullName = "$owner/$repo"
        val cacheKey = "actions:$fullName:${status.orEmpty()}:${branch.orEmpty()}"
        if (swrCache != null) {
            return swrCache.fetchWithSwr(
                key = cacheKey,
                category = "actions",
                forceRefresh = forceRefresh
            ) {
                api.getWorkflowRuns(owner, repo, status = status, branch = branch).workflowRuns.map {
                    it.toDomain().copy(repoFullName = fullName)
                }
            }.map { it.data }
        }
        return runCatching {
            api.getWorkflowRuns(owner, repo, status = status, branch = branch).workflowRuns.map {
                it.toDomain().copy(repoFullName = fullName)
            }
        }
    }

    suspend fun getRecentActionsAcrossRepos(forceRefresh: Boolean = false): Result<List<WorkflowRunItem>> {
        val cacheKey = "actions:global"
        if (swrCache != null) {
            return swrCache.fetchWithSwr(
                key = cacheKey,
                category = "actions",
                forceRefresh = forceRefresh
            ) {
                fetchRecentActionsRemote()
            }.map { it.data }
        }
        return runCatching { fetchRecentActionsRemote() }
    }

    private suspend fun fetchRecentActionsRemote(): List<WorkflowRunItem> {
        val repos = api.getMyRepos(perPage = 10)
        return repos.take(6).flatMap { r ->
            runCatching {
                api.getWorkflowRuns(r.owner.login, r.name, perPage = 5).workflowRuns.map {
                    it.toDomain().copy(repoFullName = r.fullName)
                }
            }.getOrDefault(emptyList())
        }.sortedByDescending { it.createdAt }
    }

    suspend fun getRunDetail(owner: String, repo: String, runId: Long): Result<RunDetailBundle> = runCatching {
        val run = api.getWorkflowRun(owner, repo, runId).toDomain().copy(repoFullName = "$owner/$repo")
        val jobs = api.getWorkflowRunJobs(owner, repo, runId).jobs.map { it.toDomain() }
        val artifacts = runCatching {
            api.getRunArtifacts(owner, repo, runId).artifacts.map {
                ArtifactItem(it.id, it.name, it.sizeInBytes, it.expired, it.createdAt, it.archiveDownloadUrl)
            }
        }.getOrDefault(emptyList())
        RunDetailBundle(run, jobs, artifacts)
    }

    suspend fun getJobLogs(owner: String, repo: String, jobId: Long): Result<String> = runCatching {
        val resp = api.getJobLogs(owner, repo, jobId).ensureSuccess()
        resp.body()?.string()?.takeIf { it.isNotBlank() } ?: "No logs available yet."
    }

    suspend fun downloadStreaming(url: String) = runCatching { api.downloadFileStreaming(url) }

    suspend fun rerunRun(owner: String, repo: String, runId: Long, failedOnly: Boolean): Result<Unit> = runCatching {
        val resp = if (failedOnly) api.rerunFailedJobs(owner, repo, runId) else api.rerunWorkflow(owner, repo, runId)
        resp.ensureSuccess()
        val fullName = "$owner/$repo"
        swrCache?.invalidatePrefix("actions:$fullName")
        swrCache?.invalidatePrefix("actions:global")
        eventBus?.emit(RepoMutationEvent.ActionsChanged(fullName))
        Unit
    }

    suspend fun cancelRun(owner: String, repo: String, runId: Long, force: Boolean = false): Result<Unit> = runCatching {
        val resp = if (force) api.forceCancelWorkflowRun(owner, repo, runId) else api.cancelWorkflowRun(owner, repo, runId)
        resp.ensureSuccess()
        val fullName = "$owner/$repo"
        swrCache?.invalidatePrefix("actions:$fullName")
        swrCache?.invalidatePrefix("actions:global")
        eventBus?.emit(RepoMutationEvent.ActionsChanged(fullName))
        Unit
    }

    suspend fun deleteRun(owner: String, repo: String, runId: Long): Result<Unit> = runCatching {
        api.deleteWorkflowRun(owner, repo, runId).ensureSuccess()
        val fullName = "$owner/$repo"
        swrCache?.invalidatePrefix("actions:$fullName")
        swrCache?.invalidatePrefix("actions:global")
        eventBus?.emit(RepoMutationEvent.ActionsChanged(fullName))
        Unit
    }

    suspend fun deleteArtifact(owner: String, repo: String, artifactId: Long): Result<Unit> = runCatching {
        api.deleteArtifact(owner, repo, artifactId).ensureSuccess()
        Unit
    }

    // --- Secrets, Variables & Caches ---
    suspend fun getSecrets(owner: String, repo: String): Result<List<ActionSecretItem>> = runCatching {
        api.getRepoSecrets(owner, repo).secrets.map { ActionSecretItem(it.name, it.updatedAt) }
    }

    suspend fun putSecret(owner: String, repo: String, name: String, value: String): Result<Unit> = runCatching {
        val pubKey = api.getRepoPublicKey(owner, repo)
        val encrypted = NaClSealedBox.sealToBase64(value, pubKey.key)
        api.putRepoSecret(owner, repo, name, CreateSecretRequest(encrypted, pubKey.keyId)).ensureSuccess()
        Unit
    }

    suspend fun deleteSecret(owner: String, repo: String, name: String): Result<Unit> = runCatching {
        api.deleteRepoSecret(owner, repo, name).ensureSuccess()
        Unit
    }

    suspend fun getVariables(owner: String, repo: String): Result<List<ActionVariableItem>> = runCatching {
        api.getRepoVariables(owner, repo).variables.map { ActionVariableItem(it.name, it.value, it.updatedAt) }
    }

    suspend fun createVariable(owner: String, repo: String, name: String, value: String): Result<Unit> = runCatching {
        api.createRepoVariable(owner, repo, CreateVariableRequest(name, value)).ensureSuccess()
        Unit
    }

    suspend fun deleteVariable(owner: String, repo: String, name: String): Result<Unit> = runCatching {
        api.deleteRepoVariable(owner, repo, name).ensureSuccess()
        Unit
    }

    suspend fun getActionCaches(owner: String, repo: String): Result<List<ActionCacheItem>> = runCatching {
        api.getActionCaches(owner, repo).actionsCaches.map {
            ActionCacheItem(it.id, it.key, it.sizeInBytes, it.createdAt, it.lastAccessedAt)
        }
    }

    suspend fun deleteActionCache(owner: String, repo: String, cacheId: Long): Result<Unit> = runCatching {
        api.deleteActionCache(owner, repo, cacheId).ensureSuccess()
        Unit
    }

    // --- Repo Insights & Settings & Releases ---
    suspend fun getRepoInsights(owner: String, repo: String): Result<RepoInsightsBundle> = runCatching {
        val contributors = runCatching { api.getRepoContributors(owner, repo).map { it.toDomain() } }.getOrDefault(emptyList())
        val languages = runCatching { api.getRepoLanguages(owner, repo) }.getOrDefault(emptyMap())
        val views = runCatching { api.getTrafficViews(owner, repo) }.getOrNull()
        val clones = runCatching { api.getTrafficClones(owner, repo) }.getOrNull()
        val referrers = runCatching { api.getTrafficReferrers(owner, repo).map { it.referrer to it.count } }.getOrDefault(emptyList())
        val dependabot = runCatching {
            api.getDependabotAlerts(owner, repo).map {
                DependabotAlertItem(it.number, it.state, it.advisory.severity, it.dependency.pkg.name, it.advisory.summary)
            }
        }.getOrDefault(emptyList())
        RepoInsightsBundle(
            contributors = contributors,
            languages = languages,
            traffic = TrafficStats(views?.count ?: 0, views?.uniques ?: 0, clones?.count ?: 0, clones?.uniques ?: 0, referrers),
            dependabotAlerts = dependabot
        )
    }

    suspend fun updateRepoSettings(owner: String, repo: String, req: UpdateRepoRequest): Result<Repository> = runCatching {
        val updated = api.updateRepo(owner, repo, req).toDomain()
        val fullName = "$owner/$repo"
        swrCache?.invalidatePrefix("repo_detail:$fullName")
        swrCache?.invalidatePrefix("repos:")
        eventBus?.emit(RepoMutationEvent.RepoUpdated(fullName))
        updated
    }

    suspend fun replaceRepoTopics(owner: String, repo: String, topics: List<String>): Result<Unit> = runCatching {
        api.replaceRepoTopics(owner, repo, TopicsRequest(topics)).ensureSuccess()
        val fullName = "$owner/$repo"
        swrCache?.invalidatePrefix("repo_detail:$fullName")
        eventBus?.emit(RepoMutationEvent.RepoUpdated(fullName))
        Unit
    }

    suspend fun deleteRepo(owner: String, repo: String): Result<Unit> = runCatching {
        api.deleteRepo(owner, repo).ensureSuccess()
        val fullName = "$owner/$repo"
        swrCache?.invalidatePrefix("repo_detail:$fullName")
        swrCache?.invalidatePrefix("repos:")
        swrCache?.invalidatePrefix("home:")
        eventBus?.emit(RepoMutationEvent.GlobalReposChanged)
        Unit
    }

    suspend fun getCollaborators(owner: String, repo: String): Result<List<GitUser>> = runCatching {
        api.getCollaborators(owner, repo).map { it.toDomain() }
    }

    suspend fun addCollaborator(owner: String, repo: String, username: String): Result<Unit> = runCatching {
        api.addCollaborator(owner, repo, username).ensureSuccess()
        Unit
    }

    suspend fun removeCollaborator(owner: String, repo: String, username: String): Result<Unit> = runCatching {
        api.removeCollaborator(owner, repo, username).ensureSuccess()
        Unit
    }

    suspend fun getWebhooks(owner: String, repo: String): Result<List<RepoWebhook>> = runCatching {
        api.getWebhooks(owner, repo).map { RepoWebhook(it.id, it.name, it.active, it.events, it.config.url) }
    }

    suspend fun createWebhook(owner: String, repo: String, url: String): Result<RepoWebhook> = runCatching {
        val dto = api.createWebhook(owner, repo, CreateWebhookRequest(config = WebhookConfigDto(url = url)))
        RepoWebhook(dto.id, dto.name, dto.active, dto.events, dto.config.url)
    }

    suspend fun deleteWebhook(owner: String, repo: String, id: Long): Result<Unit> = runCatching {
        api.deleteWebhook(owner, repo, id).ensureSuccess()
        Unit
    }

    suspend fun getDeployKeys(owner: String, repo: String): Result<List<DeployKeyItem>> = runCatching {
        api.getDeployKeys(owner, repo).map { DeployKeyItem(it.id, it.title, it.readOnly, it.createdAt) }
    }

    suspend fun createDeployKey(owner: String, repo: String, title: String, key: String, readOnly: Boolean): Result<DeployKeyItem> = runCatching {
        val dto = api.createDeployKey(owner, repo, CreateDeployKeyRequest(title, key, readOnly))
        DeployKeyItem(dto.id, dto.title, dto.readOnly, dto.createdAt)
    }

    suspend fun deleteDeployKey(owner: String, repo: String, id: Long): Result<Unit> = runCatching {
        api.deleteDeployKey(owner, repo, id).ensureSuccess()
        Unit
    }

    suspend fun getReleases(owner: String, repo: String): Result<List<ReleaseItem>> = runCatching {
        api.getReleases(owner, repo).map { it.toDomain() }
    }

    suspend fun createRelease(owner: String, repo: String, tag: String, target: String?, name: String, body: String, draft: Boolean, prerelease: Boolean): Result<ReleaseItem> = runCatching {
        api.createRelease(owner, repo, CreateReleaseRequest(tag, target, name, body, draft, prerelease)).toDomain()
    }

    suspend fun deleteRelease(owner: String, repo: String, releaseId: Long): Result<Unit> = runCatching {
        api.deleteRelease(owner, repo, releaseId).ensureSuccess()
        Unit
    }

    // --- Notifications ---
    suspend fun getNotifications(all: Boolean, participating: Boolean): Result<List<NotificationItem>> = runCatching {
        val dtos = api.getNotifications(all = all, participating = participating)
        notificationDao.insertAll(dtos.map { it.toEntity() })
        dtos.map { it.toDomain() }
    }

    suspend fun markNotificationRead(id: String): Result<Unit> {
        notificationDao.markRead(id)
        val res = runCatching { api.markNotificationRead(id).ensureSuccess(); Unit }
        if (res.isFailure) {
            pendingActionDao.insert(PendingActionEntity(actionType = "MARK_NOTIF_READ", targetOwner = "", targetRepo = "", targetId = id))
        }
        return res
    }

    suspend fun markAllNotificationsRead(): Result<Unit> = runCatching {
        notificationDao.markAllRead()
        api.markAllNotificationsRead().ensureSuccess()
        Unit
    }

    suspend fun markNotificationDone(id: String): Result<Unit> = runCatching {
        notificationDao.markRead(id)
        api.markNotificationDone(id).ensureSuccess()
        Unit
    }

    suspend fun unsubscribeNotification(id: String): Result<Unit> = runCatching {
        api.unsubscribeThread(id).ensureSuccess()
        Unit
    }

    // --- Search & Explore ---
    suspend fun searchRepos(query: String, sort: String? = null): Result<List<Repository>> = runCatching {
        api.searchRepositories(query, sort = sort).items.map { it.toDomain() }
    }

    suspend fun searchCode(query: String): Result<List<CodeSearchItemDto>> = runCatching {
        api.searchCode(query).items
    }

    suspend fun searchIssues(query: String): Result<List<IssueItem>> = runCatching {
        api.searchIssues(query).items.map { it.toDomain() }
    }

    suspend fun searchUsers(query: String): Result<List<GitUser>> = runCatching {
        api.searchUsers(query).items.map { it.toDomain() }
    }

    suspend fun searchCommits(query: String): Result<List<CommitItem>> = runCatching {
        api.searchCommits(query).items.map { it.toDomain() }
    }

    // --- Profile & Social ---
    suspend fun getUserProfile(
        username: String,
        year: Int,
        forceRefresh: Boolean = false,
        onCached: suspend (ProfileBundle) -> Unit = {}
    ): Result<ProfileBundle> {
        val cacheKey = "profile:$username:$year"
        if (swrCache != null) {
            return swrCache.fetchWithSwr(
                key = cacheKey,
                category = "profile",
                forceRefresh = forceRefresh,
                onCachedEmission = onCached
            ) {
                fetchUserProfileRemote(username, year)
            }.map { it.data }
        }
        return runCatching { fetchUserProfileRemote(username, year) }
    }

    private suspend fun fetchUserProfileRemote(username: String, year: Int): ProfileBundle {
        val user = api.getUser(username).toDomain()
        val isFollowing = runCatching { api.checkFollowing(username).isSuccessful }.getOrDefault(false)
        val isBlocked = runCatching { api.checkBlocked(username).isSuccessful }.getOrDefault(false)
        val repos = runCatching { api.getUserRepos(username).map { it.toDomain() } }.getOrDefault(emptyList())
        val starred = runCatching { api.getUserStarredRepos(username).map { it.toDomain() } }.getOrDefault(emptyList())
        val orgs = runCatching { api.getUserOrgs(username).map { it.toDomain() } }.getOrDefault(emptyList())
        val followers = runCatching { api.getUserFollowers(username).map { it.toDomain() } }.getOrDefault(emptyList())
        val following = runCatching { api.getUserFollowing(username).map { it.toDomain() } }.getOrDefault(emptyList())
        val gists = runCatching { api.getUserGists(username).map { it.toDomain() } }.getOrDefault(emptyList())
        val gql = runCatching {
            api.graphql(GitHubGraphQL.contributionAndPinnedQuery(username, "${year}-01-01T00:00:00Z", "${year}-12-31T23:59:59Z"))
        }.getOrNull()
        val calendar = GitHubGraphQL.parseContributionCalendar(gql?.data)
        val pinned = GitHubGraphQL.parsePinnedRepos(gql?.data)
        return ProfileBundle(user, isFollowing, isBlocked, pinned, calendar, repos, starred, orgs, followers, following, gists)
    }

    suspend fun toggleFollow(username: String, currentlyFollowing: Boolean): Result<Boolean> = runCatching {
        val resp = if (currentlyFollowing) api.unfollowUser(username) else api.followUser(username)
        resp.ensureSuccess()
        swrCache?.invalidatePrefix("profile:$username")
        !currentlyFollowing
    }

    suspend fun toggleBlock(username: String, currentlyBlocked: Boolean): Result<Boolean> = runCatching {
        val resp = if (currentlyBlocked) api.unblockUser(username) else api.blockUser(username)
        resp.ensureSuccess()
        swrCache?.invalidatePrefix("profile:$username")
        !currentlyBlocked
    }

    suspend fun updateMyProfile(name: String, bio: String, company: String, location: String, blog: String): Result<GitUser> = runCatching {
        val updated = api.updateAuthenticatedUser(UpdateProfileRequest(name, bio, company, location, blog)).toDomain()
        swrCache?.invalidatePrefix("profile:${updated.login}")
        updated
    }

    suspend fun getOrgDetail(org: String): Result<Pair<List<GitUser>, List<Repository>>> = runCatching {
        val members = runCatching { api.getOrgMembers(org).map { it.toDomain() } }.getOrDefault(emptyList())
        val repos = runCatching { api.getOrgRepos(org).map { it.toDomain() } }.getOrDefault(emptyList())
        members to repos
    }

    // --- Gists ---
    suspend fun getGists(tab: String): Result<List<GistItem>> = runCatching {
        val dtos = when (tab) {
            "starred" -> api.getStarredGists()
            "public" -> api.getPublicGists()
            else -> api.getMyGists()
        }
        dtos.map { it.toDomain() }
    }

    suspend fun getGistDetail(gistId: String): Result<Pair<GistItem, List<IssueComment>>> = runCatching {
        val gist = api.getGist(gistId).toDomain()
        val comments = runCatching { api.getGistComments(gistId).map { it.toDomain() } }.getOrDefault(emptyList())
        gist to comments
    }

    suspend fun createGist(description: String, isPublic: Boolean, files: Map<String, String>): Result<GistItem> = runCatching {
        api.createGist(
            CreateGistRequest(
                description = description,
                isPublic = isPublic,
                files = files.mapValues { GistFileInput(it.value) }
            )
        ).toDomain()
    }

    suspend fun deleteGist(gistId: String): Result<Unit> = runCatching {
        api.deleteGist(gistId).ensureSuccess()
        Unit
    }

    suspend fun starGist(gistId: String, star: Boolean): Result<Unit> = runCatching {
        val resp = if (star) api.starGist(gistId) else api.unstarGist(gistId)
        resp.ensureSuccess()
        Unit
    }

    suspend fun forkGist(gistId: String): Result<GistItem> = runCatching {
        api.forkGist(gistId).toDomain()
    }

    suspend fun addGistComment(gistId: String, body: String): Result<IssueComment> = runCatching {
        api.addGistComment(gistId, CommentRequest(body)).toDomain()
    }

    // --- Discussions & Projects (GraphQL) ---
    suspend fun getDiscussions(owner: String, repo: String): Result<Triple<String, List<DiscussionCategory>, List<DiscussionItem>>> = runCatching {
        val resp = api.graphql(GitHubGraphQL.discussionsQuery(owner, repo)).ensureNoErrors()
        GitHubGraphQL.parseDiscussions(resp.data)
    }

    suspend fun createDiscussion(repoId: String, categoryId: String, title: String, body: String): Result<Unit> = runCatching {
        api.graphql(GitHubGraphQL.createDiscussionMutation(repoId, categoryId, title, body)).ensureNoErrors()
        Unit
    }

    suspend fun upvoteDiscussion(id: String, remove: Boolean): Result<Unit> = runCatching {
        api.graphql(GitHubGraphQL.toggleUpvoteMutation(id, remove)).ensureNoErrors()
        Unit
    }

    suspend fun addDiscussionComment(id: String, body: String): Result<Unit> = runCatching {
        api.graphql(GitHubGraphQL.addDiscussionCommentMutation(id, body)).ensureNoErrors()
        Unit
    }

    suspend fun getProjectsV2(owner: String, repo: String): Result<List<ProjectV2Board>> = runCatching {
        val resp = api.graphql(GitHubGraphQL.projectsV2Query(owner, repo)).ensureNoErrors()
        GitHubGraphQL.parseProjectsV2(resp.data)
    }

    suspend fun moveProjectItem(projectId: String, itemId: String, fieldId: String, optionId: String): Result<Unit> = runCatching {
        api.graphql(GitHubGraphQL.moveProjectItemMutation(projectId, itemId, fieldId, optionId)).ensureNoErrors()
        Unit
    }

    suspend fun addProjectDraftItem(projectId: String, title: String, body: String): Result<Unit> = runCatching {
        api.graphql(GitHubGraphQL.addProjectDraftItemMutation(projectId, title, body)).ensureNoErrors()
        Unit
    }

    suspend fun fetchRateLimit(): Result<RateLimitStatus> = runCatching {
        val r = api.getRateLimit().resources
        RateLimitStatus(
            core = RateLimitBucket(r.core.limit, r.core.remaining, r.core.reset),
            search = RateLimitBucket(r.search.limit, r.search.remaining, r.search.reset),
            graphql = RateLimitBucket(r.graphql.limit, r.graphql.remaining, r.graphql.reset)
        )
    }
}

@Serializable
data class RunDetailBundle(
    val run: WorkflowRunItem,
    val jobs: List<WorkflowJobItem>,
    val artifacts: List<ArtifactItem>
)

@Serializable
data class RepoInsightsBundle(
    val contributors: List<GitUser>,
    val languages: Map<String, Long>,
    val traffic: TrafficStats,
    val dependabotAlerts: List<DependabotAlertItem>
)

@Serializable
data class ProfileBundle(
    val user: GitUser,
    val isFollowing: Boolean,
    val isBlocked: Boolean,
    val pinnedRepos: List<Repository>,
    val contributionCalendar: ContributionCalendar,
    val repos: List<Repository>,
    val starred: List<Repository>,
    val orgs: List<UserDtoOrGitUser> = emptyList(),
    val followers: List<GitUser>,
    val following: List<GitUser>,
    val gists: List<GistItem>
)
typealias UserDtoOrGitUser = GitUser
