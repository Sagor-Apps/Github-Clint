package dev.sagor.gitx.data.repository

import android.util.Base64
import dev.sagor.gitx.data.local.room.*
import dev.sagor.gitx.data.remote.api.GitHubRestApi
import dev.sagor.gitx.data.remote.dto.*
import dev.sagor.gitx.data.remote.graphql.GitHubGraphQL
import dev.sagor.gitx.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import retrofit2.HttpException
import retrofit2.Response

class GitHubRepository(
    private val api: GitHubRestApi,
    private val db: GitxDatabase,
    private val swrCache: SwrCacheHelper? = null,
    private val offlineRepoManager: OfflineRepositoryManager? = null,
    private val eventBus: RepoEventBus? = null
) {
    private fun <T> Response<T>.ensureSuccess(): Response<T> {
        if (!isSuccessful) throw HttpException(this)
        return this
    }
    private val repoDao = db.repoDao()
    private val fileCacheDao = db.fileCacheDao()
    private val notificationDao = db.notificationDao()
    private val pendingActionDao = db.pendingActionDao()
    private val starredListDao = db.starredListDao()

    fun observeCachedRepos(category: String): Flow<List<Repository>> =
        repoDao.observeByCategory(category).map { list -> list.map { it.toDomain() } }

    fun observeRecentRepos(): Flow<List<Repository>> =
        repoDao.observeRecent().map { list -> list.map { it.toDomain() } }

    fun observeCachedNotifications(): Flow<List<NotificationItem>> =
        notificationDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observePendingActions(): Flow<List<PendingActionEntity>> = pendingActionDao.observeAll()

    fun observeStarredLists(): Flow<List<StarredList>> =
        starredListDao.observeAll().map { list ->
            list.map {
                StarredList(
                    id = it.id,
                    name = it.name,
                    description = it.description,
                    repoFullNames = it.repoFullNamesCsv.split(",").filter { s -> s.isNotBlank() }
                )
            }
        }

    suspend fun saveStarredList(list: StarredList) {
        starredListDao.upsert(
            StarredListEntity(
                id = list.id,
                name = list.name,
                description = list.description,
                repoFullNamesCsv = list.repoFullNames.joinToString(",")
            )
        )
    }

    suspend fun deleteStarredList(id: Long) = starredListDao.deleteById(id)

    suspend fun getHomeDashboard(
        login: String,
        year: Int,
        forceRefresh: Boolean = false,
        onCached: suspend (HomeDashboardData) -> Unit = {}
    ): Result<HomeDashboardData> {
        val cacheKey = "home:$login:$year"
        if (swrCache != null) {
            return swrCache.fetchWithSwr(
                key = cacheKey,
                category = "home",
                forceRefresh = forceRefresh,
                onCachedEmission = onCached
            ) {
                fetchHomeDashboardRemote(login, year)
            }.map { it.data }
        }
        return runCatching { fetchHomeDashboardRemote(login, year) }
    }

    private suspend fun fetchHomeDashboardRemote(login: String, year: Int): HomeDashboardData {
        val fromIso = "${year}-01-01T00:00:00Z"
        val toIso = "${year}-12-31T23:59:59Z"
        val gql = runCatching { api.graphql(GitHubGraphQL.contributionAndPinnedQuery(login, fromIso, toIso)) }.getOrNull()
        val calendar = GitHubGraphQL.parseContributionCalendar(gql?.data)
        val pinned = GitHubGraphQL.parsePinnedRepos(gql?.data)

        val myRepos = runCatching {
            val dtos = api.getMyRepos(perPage = 20)
            repoDao.insertAll(dtos.map { it.toEntity("mine") })
            dtos.map { it.toDomain() }
        }.getOrDefault(emptyList())

        val assignedIssues = runCatching {
            api.getMyAssignedIssues(filter = "assigned", state = "open", perPage = 15)
                .map { it.toDomain() }
                .filter { !it.isPullRequest }
        }.getOrDefault(emptyList())

        val reviewPrs = runCatching {
            api.searchIssues("is:open is:pr review-requested:$login").items.map { it.toDomain() }
        }.getOrDefault(emptyList())

        val events = runCatching {
            api.getReceivedEvents(login, perPage = 25).map {
                ActivityEvent(
                    id = it.id,
                    type = it.type,
                    actorLogin = it.actor.login,
                    actorAvatarUrl = it.actor.avatarUrl,
                    repoName = it.repo.name,
                    summary = "${it.type.removeSuffix("Event")} on ${it.repo.name}",
                    createdAt = it.createdAt
                )
            }
        }.getOrDefault(emptyList())

        return HomeDashboardData(calendar, pinned, myRepos.take(6), assignedIssues, reviewPrs, events)
    }

    suspend fun getReposByCategory(
        category: String,
        forceRefresh: Boolean = false,
        onCached: suspend (List<Repository>) -> Unit = {}
    ): Result<List<Repository>> {
        val cacheKey = "repos:$category"
        if (swrCache != null) {
            return swrCache.fetchWithSwr(
                key = cacheKey,
                category = "repos",
                forceRefresh = forceRefresh,
                onCachedEmission = onCached
            ) {
                fetchReposByCategoryRemote(category)
            }.map { it.data }
        }
        return runCatching { fetchReposByCategoryRemote(category) }
    }

    private suspend fun fetchReposByCategoryRemote(category: String): List<Repository> {
        val dtos = when (category) {
            "starred" -> api.getMyStarredRepos(perPage = 60)
            "watching" -> api.getMyWatchedRepos(perPage = 60)
            "orgs" -> {
                val orgs = api.getMyOrgs()
                orgs.flatMap { org -> runCatching { api.getOrgRepos(org.login, 30) }.getOrDefault(emptyList()) }
            }
            "forks" -> api.getMyRepos(perPage = 80).filter { it.fork }
            "archived" -> api.getMyRepos(perPage = 80).filter { it.archived }
            else -> api.getMyRepos(perPage = 80)
        }
        if (category in listOf("mine", "starred", "watching")) {
            repoDao.clearCategory(category)
            repoDao.insertAll(dtos.map { it.toEntity(category) })
        }
        return dtos.map { it.toDomain() }
    }

    suspend fun createRepo(
        name: String,
        description: String,
        isPrivate: Boolean,
        autoInit: Boolean,
        gitignoreTemplate: String?,
        licenseTemplate: String?,
        templateFullName: String?
    ): Result<Repository> = runCatching {
        val created = if (!templateFullName.isNullOrBlank() && templateFullName.contains("/")) {
            val (tOwner, tRepo) = templateFullName.split("/", limit = 2)
            api.createRepoFromTemplate(
                tOwner.trim(),
                tRepo.trim(),
                CreateRepoFromTemplateRequest(name = name, description = description, isPrivate = isPrivate)
            ).toDomain()
        } else {
            api.createRepo(
                CreateRepoRequest(
                    name = name,
                    description = description,
                    isPrivate = isPrivate,
                    autoInit = autoInit,
                    gitignoreTemplate = gitignoreTemplate?.ifBlank { null },
                    licenseTemplate = licenseTemplate?.ifBlank { null }
                )
            ).toDomain()
        }
        swrCache?.invalidatePrefix("repos:")
        swrCache?.invalidatePrefix("home:")
        eventBus?.emit(RepoMutationEvent.GlobalReposChanged)
        created
    }

    suspend fun getRepoDetail(
        owner: String,
        repo: String,
        forceRefresh: Boolean = false,
        onCached: suspend (RepoDetailBundle) -> Unit = {}
    ): Result<RepoDetailBundle> {
        val fullName = "$owner/$repo"
        val cacheKey = "repo_detail:$fullName"
        if (offlineRepoManager != null && !offlineRepoManager.isNetworkAvailable()) {
            val offlineBundle = offlineRepoManager.getOfflineRepoDetail(owner, repo)
            if (offlineBundle != null) {
                onCached(offlineBundle)
                return Result.success(offlineBundle)
            }
        }
        if (swrCache != null) {
            return swrCache.fetchWithSwr(
                key = cacheKey,
                category = "repo_detail",
                forceRefresh = forceRefresh,
                onCachedEmission = onCached
            ) {
                fetchRepoDetailRemote(owner, repo)
            }.map { it.data }.recoverCatching { err ->
                offlineRepoManager?.getOfflineRepoDetail(owner, repo) ?: throw err
            }
        }
        return runCatching { fetchRepoDetailRemote(owner, repo) }
            .recoverCatching { err -> offlineRepoManager?.getOfflineRepoDetail(owner, repo) ?: throw err }
    }

    private suspend fun fetchRepoDetailRemote(owner: String, repo: String): RepoDetailBundle {
        val repoDto = api.getRepo(owner, repo)
        repoDao.insertAll(listOf(repoDto.toEntity("recent")))
        val isStarred = runCatching { api.isRepoStarred(owner, repo).isSuccessful }.getOrDefault(false)
        val isWatched = runCatching { api.getRepoSubscription(owner, repo).isSuccessful }.getOrDefault(false)
        val languages = runCatching { api.getRepoLanguages(owner, repo) }.getOrDefault(emptyMap())
        val readme = runCatching {
            val r = api.getReadme(owner, repo)
            decodeBase64Content(r.content)
        }.getOrNull()
        val branches = runCatching {
            api.getBranches(owner, repo).map { RepoBranch(it.name, it.commit.sha, it.isProtected) }
        }.getOrDefault(emptyList())
        return RepoDetailBundle(repoDto.toDomain(), isStarred, isWatched, languages, readme, branches)
    }

    suspend fun toggleStar(owner: String, repo: String, currentlyStarred: Boolean): Result<Boolean> {
        val res = runCatching {
            val resp = if (currentlyStarred) api.unstarRepo(owner, repo) else api.starRepo(owner, repo)
            resp.ensureSuccess()
            !currentlyStarred
        }
        if (res.isSuccess) {
            swrCache?.invalidatePrefix("repo_detail:$owner/$repo")
            swrCache?.invalidatePrefix("repos:starred")
            eventBus?.emit(RepoMutationEvent.RepoUpdated("$owner/$repo"))
        } else {
            pendingActionDao.insert(
                PendingActionEntity(
                    actionType = if (currentlyStarred) "UNSTAR_REPO" else "STAR_REPO",
                    targetOwner = owner,
                    targetRepo = repo
                )
            )
        }
        return res
    }

    suspend fun toggleWatch(owner: String, repo: String, currentlyWatched: Boolean): Result<Boolean> = runCatching {
        if (currentlyWatched) {
            api.deleteRepoSubscription(owner, repo).ensureSuccess()
        } else {
            api.setRepoSubscription(owner, repo, mapOf("subscribed" to true)).ensureSuccess()
        }
        swrCache?.invalidatePrefix("repo_detail:$owner/$repo")
        swrCache?.invalidatePrefix("repos:watching")
        eventBus?.emit(RepoMutationEvent.RepoUpdated("$owner/$repo"))
        !currentlyWatched
    }

    suspend fun forkRepo(owner: String, repo: String): Result<Repository> = runCatching {
        val forked = api.forkRepo(owner, repo).toDomain()
        swrCache?.invalidatePrefix("repos:")
        eventBus?.emit(RepoMutationEvent.GlobalReposChanged)
        forked
    }

    suspend fun getContents(
        owner: String,
        repo: String,
        path: String,
        ref: String,
        forceRefresh: Boolean = false
    ): Result<List<RepoContent>> {
        val fullName = "$owner/$repo"
        val offline = offlineRepoManager?.getOfflineRepo(owner, repo)
        if (offline != null) {
            val isOffline = !offlineRepoManager.isNetworkAvailable()
            val hasPending = offline.pendingCount > 0 && (ref.isBlank() || ref == offline.branch)
            if (isOffline || hasPending) {
                val localDir = offlineRepoManager.getOfflineDirectory(owner, repo, ref, path)
                if (localDir != null) return Result.success(localDir)
            }
        }
        val cacheKey = "contents:$fullName@$ref:$path"
        if (swrCache != null) {
            return swrCache.fetchWithSwr(
                key = cacheKey,
                category = "contents",
                forceRefresh = forceRefresh
            ) {
                api.getContentsList(owner, repo, path, ref)
                    .map { it.toDomain() }
                    .sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
            }.map { it.data }.recoverCatching { err ->
                offlineRepoManager?.getOfflineDirectory(owner, repo, ref, path) ?: throw err
            }
        }
        return runCatching {
            api.getContentsList(owner, repo, path, ref)
                .map { it.toDomain() }
                .sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
        }.recoverCatching { err ->
            offlineRepoManager?.getOfflineDirectory(owner, repo, ref, path) ?: throw err
        }
    }

    suspend fun getFileContent(owner: String, repo: String, path: String, ref: String): Result<FileViewData> {
        val offlineFile = offlineRepoManager?.getOfflineFile(owner, repo, ref, path)
        if (offlineFile != null) {
            val isOffline = !offlineRepoManager.isNetworkAvailable()
            if (isOffline || offlineFile.contentMeta.isLocallyModified || offlineFile.contentMeta.isLocallyCreated) {
                return Result.success(offlineFile)
            }
        }
        return runCatching {
            val cacheKey = "$owner/$repo@$ref:$path"
            val dto = api.getContentFile(owner, repo, path, ref)
            val text = if (!dto.content.isNullOrBlank()) {
                decodeBase64Content(dto.content)
            } else if (dto.sha.isNotBlank()) {
                val blob = api.getGitBlob(owner, repo, dto.sha)
                decodeBase64Content(blob.content)
            } else {
                ""
            }
            fileCacheDao.putFile(CachedFileEntity(cacheKey, text, dto.sha))
            FileViewData(dto.toDomain(), text, fromCache = false)
        }.recoverCatching { err ->
            offlineFile ?: run {
                val cacheKey = "$owner/$repo@$ref:$path"
                val cached = fileCacheDao.getFile(cacheKey)
                if (cached != null) {
                    FileViewData(
                        RepoContent(path.substringAfterLast('/'), path, cached.sha, cached.content.length.toLong(), "file", null, null),
                        cached.content,
                        fromCache = true
                    )
                } else {
                    throw err
                }
            }
        }
    }

    suspend fun getFileBlame(owner: String, repo: String, branch: String, path: String): Result<List<BlameRangeItem>> = runCatching {
        val resp = api.graphql(GitHubGraphQL.blameQuery(owner, repo, branch, path))
        resp.errors?.firstOrNull()?.message?.let { if (it.isNotBlank()) throw IllegalStateException(it) }
        GitHubGraphQL.parseBlame(resp.data)
    }

    /**
     * Commits 1 or many staged file edits/creations/deletions/uploads in a single atomic commit
     * using the Git Data API (blobs -> tree -> commit -> update/create branch ref).
     */
    suspend fun commitStagedChanges(
        owner: String,
        repo: String,
        baseBranch: String,
        targetBranch: String,
        createNewBranch: Boolean,
        commitMessage: String,
        changes: List<StagedFileChange>
    ): Result<String> = runCatching {
        val baseRef = api.getBranchRef(owner, repo, baseBranch)
        val baseCommitSha = baseRef.obj.sha
        val baseCommit = api.getGitCommit(owner, repo, baseCommitSha)
        val baseTreeSha = baseCommit.tree.sha

        val treeItems = changes.map { change ->
            when (change.action) {
                StageAction.DELETE -> TreeItemRequest(path = change.path, sha = null)
                StageAction.CREATE, StageAction.MODIFY -> {
                    val bytes = change.binaryBytes ?: change.content.toByteArray(Charsets.UTF_8)
                    val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    val blobSha = api.createGitBlob(owner, repo, CreateBlobRequest(encoded, "base64")).sha
                    TreeItemRequest(path = change.path, sha = blobSha)
                }
            }
        }
        val newTreeSha = api.createGitTree(owner, repo, CreateTreeRequest(baseTreeSha, treeItems)).sha
        val newCommitSha = api.createGitCommit(
            owner,
            repo,
            CreateGitCommitRequest(commitMessage, newTreeSha, listOf(baseCommitSha))
        ).sha

        if (createNewBranch && targetBranch != baseBranch) {
            api.createRef(owner, repo, CreateRefRequest("refs/heads/$targetBranch", newCommitSha))
        } else {
            api.updateBranchRef(owner, repo, targetBranch, UpdateRefRequest(newCommitSha))
        }
        val fullName = "$owner/$repo"
        swrCache?.invalidatePrefix("contents:$fullName")
        swrCache?.invalidatePrefix("repo_detail:$fullName")
        eventBus?.emit(RepoMutationEvent.CodeChanged(fullName, targetBranch))
        newCommitSha
    }

    suspend fun getCommits(owner: String, repo: String, branch: String, path: String? = null, author: String? = null): Result<List<CommitItem>> = runCatching {
        api.getCommits(owner, repo, sha = branch, path = path, author = author).map { it.toDomain() }
    }

    suspend fun getCommitDetail(owner: String, repo: String, sha: String): Result<CommitDetail> = runCatching {
        val dto = api.getCommitDetail(owner, repo, sha)
        CommitDetail(
            sha = dto.sha,
            message = dto.commit.message,
            authorName = dto.commit.author.name,
            authorAvatarUrl = dto.author?.avatarUrl,
            date = dto.commit.author.date,
            additions = dto.stats?.additions ?: 0,
            deletions = dto.stats?.deletions ?: 0,
            files = dto.files.map { it.toDomain() }
        )
    }

    suspend fun compareBranches(owner: String, repo: String, base: String, head: String): Result<CompareResponseDto> = runCatching {
        api.compareBranches(owner, repo, "$base...$head")
    }

    suspend fun createBranch(owner: String, repo: String, newBranch: String, fromSha: String): Result<Unit> = runCatching {
        api.createRef(owner, repo, CreateRefRequest("refs/heads/$newBranch", fromSha))
        val fullName = "$owner/$repo"
        swrCache?.invalidatePrefix("repo_detail:$fullName")
        eventBus?.emit(RepoMutationEvent.CodeChanged(fullName, newBranch))
        Unit
    }

    suspend fun deleteBranch(owner: String, repo: String, branch: String): Result<Unit> = runCatching {
        api.deleteBranchRef(owner, repo, branch).ensureSuccess()
        val fullName = "$owner/$repo"
        swrCache?.invalidatePrefix("repo_detail:$fullName")
        eventBus?.emit(RepoMutationEvent.CodeChanged(fullName, branch))
        Unit
    }

    suspend fun getTags(owner: String, repo: String): Result<List<RepoTag>> = runCatching {
        api.getTags(owner, repo).map { RepoTag(it.name, it.commit.sha, it.zipballUrl) }
    }

    suspend fun downloadZipball(owner: String, repo: String, ref: String) =
        runCatching { api.downloadZipball(owner, repo, ref) }

    // --- Issues ---
    suspend fun getIssues(
        owner: String,
        repo: String,
        state: String,
        sort: String,
        labels: String? = null,
        forceRefresh: Boolean = false
    ): Result<List<IssueItem>> {
        val fullName = "$owner/$repo"
        val cacheKey = "issues:$fullName:$state:$sort:${labels.orEmpty()}"
        if (swrCache != null) {
            return swrCache.fetchWithSwr(
                key = cacheKey,
                category = "issues",
                forceRefresh = forceRefresh
            ) {
                api.getRepoIssues(owner, repo, state = state, sort = sort, labels = labels)
                    .map { it.toDomain() }
                    .filter { !it.isPullRequest }
            }.map { it.data }
        }
        return runCatching {
            api.getRepoIssues(owner, repo, state = state, sort = sort, labels = labels)
                .map { it.toDomain() }
                .filter { !it.isPullRequest }
        }
    }

    suspend fun getIssueDetail(owner: String, repo: String, number: Int): Result<IssueDetailBundle> = runCatching {
        val issue = api.getIssue(owner, repo, number).toDomain()
        val comments = api.getIssueComments(owner, repo, number).map { it.toDomain() }
        val timeline = runCatching {
            api.getIssueTimeline(owner, repo, number).map {
                IssueTimelineEvent(it.id, it.event, it.actor?.login ?: "system", it.actor?.avatarUrl, it.createdAt.orEmpty(), it.label?.name, it.commitId)
            }
        }.getOrDefault(emptyList())
        IssueDetailBundle(issue, comments, timeline)
    }

    suspend fun createIssue(owner: String, repo: String, title: String, body: String, labels: List<String>, assignees: List<String>): Result<IssueItem> = runCatching {
        val created = api.createIssue(owner, repo, CreateIssueRequest(title, body, labels, assignees)).toDomain()
        val fullName = "$owner/$repo"
        swrCache?.invalidatePrefix("issues:$fullName")
        eventBus?.emit(RepoMutationEvent.IssuesChanged(fullName))
        created
    }

    suspend fun updateIssueState(owner: String, repo: String, number: Int, state: String, reason: String? = null): Result<IssueItem> = runCatching {
        val updated = api.updateIssue(owner, repo, number, UpdateIssueRequest(state = state, stateReason = reason)).toDomain()
        val fullName = "$owner/$repo"
        swrCache?.invalidatePrefix("issues:$fullName")
        eventBus?.emit(RepoMutationEvent.IssuesChanged(fullName))
        updated
    }

    suspend fun toggleLockIssue(owner: String, repo: String, number: Int, currentlyLocked: Boolean): Result<Boolean> = runCatching {
        val resp = if (currentlyLocked) api.unlockIssue(owner, repo, number) else api.lockIssue(owner, repo, number)
        resp.ensureSuccess()
        !currentlyLocked
    }

    suspend fun addIssueComment(owner: String, repo: String, number: Int, body: String): Result<IssueComment> {
        val res = runCatching { api.addIssueComment(owner, repo, number, CommentRequest(body)).toDomain() }
        if (res.isSuccess) {
            val fullName = "$owner/$repo"
            swrCache?.invalidatePrefix("issues:$fullName")
            eventBus?.emit(RepoMutationEvent.IssuesChanged(fullName))
        } else {
            pendingActionDao.insert(
                PendingActionEntity(
                    actionType = "ISSUE_COMMENT",
                    targetOwner = owner,
                    targetRepo = repo,
                    targetNumber = number,
                    payload = body
                )
            )
        }
        return res
    }

    suspend fun editIssueComment(owner: String, repo: String, commentId: Long, body: String): Result<IssueComment> = runCatching {
        api.updateIssueComment(owner, repo, commentId, CommentRequest(body)).toDomain()
    }

    suspend fun deleteIssueComment(owner: String, repo: String, commentId: Long): Result<Unit> = runCatching {
        api.deleteIssueComment(owner, repo, commentId).ensureSuccess()
        Unit
    }

    suspend fun addIssueReaction(owner: String, repo: String, number: Int, content: String): Result<Unit> = runCatching {
        api.addIssueReaction(owner, repo, number, CreateReactionRequest(content)).ensureSuccess()
        Unit
    }

    suspend fun getLabels(owner: String, repo: String): Result<List<LabelItem>> = runCatching {
        api.getLabels(owner, repo).map { it.toDomain() }
    }

    suspend fun createLabel(owner: String, repo: String, name: String, colorHex: String, desc: String): Result<LabelItem> = runCatching {
        api.createLabel(owner, repo, CreateLabelRequest(name, colorHex.removePrefix("#"), desc)).toDomain()
    }

    suspend fun deleteLabel(owner: String, repo: String, name: String): Result<Unit> = runCatching {
        api.deleteLabel(owner, repo, name).ensureSuccess()
        Unit
    }

    suspend fun getMilestones(owner: String, repo: String): Result<List<MilestoneItem>> = runCatching {
        api.getMilestones(owner, repo).map { it.toDomain() }
    }

    suspend fun createMilestone(owner: String, repo: String, title: String, desc: String): Result<MilestoneItem> = runCatching {
        api.createMilestone(owner, repo, CreateMilestoneRequest(title, desc)).toDomain()
    }

    // --- Pull Requests ---
    suspend fun getPullRequests(
        owner: String,
        repo: String,
        state: String,
        forceRefresh: Boolean = false
    ): Result<List<PullRequestItem>> {
        val fullName = "$owner/$repo"
        val cacheKey = "prs:$fullName:$state"
        if (swrCache != null) {
            return swrCache.fetchWithSwr(
                key = cacheKey,
                category = "prs",
                forceRefresh = forceRefresh
            ) {
                api.getPullRequests(owner, repo, state = state).map { it.toDomain() }
            }.map { it.data }
        }
        return runCatching {
            api.getPullRequests(owner, repo, state = state).map { it.toDomain() }
        }
    }

    suspend fun getPullRequestDetail(owner: String, repo: String, number: Int): Result<PrDetailBundle> = runCatching {
        val pr = api.getPullRequest(owner, repo, number).toDomain()
        val files = runCatching { api.getPullRequestFiles(owner, repo, number).map { it.toDomain() } }.getOrDefault(emptyList())
        val commits = runCatching { api.getPullRequestCommits(owner, repo, number).map { it.toDomain() } }.getOrDefault(emptyList())
        val comments = runCatching { api.getIssueComments(owner, repo, number).map { it.toDomain() } }.getOrDefault(emptyList())
        val reviews = runCatching {
            api.getPullRequestReviews(owner, repo, number).map {
                PrReviewItem(it.id, it.user.login, it.user.avatarUrl, it.state, it.body.orEmpty(), it.submittedAt.orEmpty())
            }
        }.getOrDefault(emptyList())
        val checks = runCatching {
            api.getCheckRuns(owner, repo, pr.headSha).checkRuns.map {
                CheckRunItem(it.id, it.name, it.status, it.conclusion, it.detailsUrl, it.startedAt, it.completedAt)
            }
        }.getOrDefault(emptyList())
        PrDetailBundle(pr, files, commits, comments, reviews, checks)
    }

    suspend fun createPullRequest(owner: String, repo: String, title: String, body: String, head: String, base: String, draft: Boolean): Result<PullRequestItem> = runCatching {
        val created = api.createPullRequest(owner, repo, CreatePullRequest(title, body, head, base, draft)).toDomain()
        val fullName = "$owner/$repo"
        swrCache?.invalidatePrefix("prs:$fullName")
        eventBus?.emit(RepoMutationEvent.PullsChanged(fullName))
        created
    }

    suspend fun submitPrReview(owner: String, repo: String, number: Int, event: String, body: String): Result<Unit> = runCatching {
        api.submitPullRequestReview(owner, repo, number, CreatePrReviewRequest(body, event))
        val fullName = "$owner/$repo"
        swrCache?.invalidatePrefix("prs:$fullName")
        eventBus?.emit(RepoMutationEvent.PullsChanged(fullName))
        Unit
    }

    suspend fun addPrInlineComment(owner: String, repo: String, number: Int, commitSha: String, path: String, line: Int, body: String): Result<IssueComment> = runCatching {
        api.addPullRequestInlineComment(owner, repo, number, CreateInlineReviewCommentRequest(body, commitSha, path, line)).toDomain()
    }

    suspend fun mergePr(owner: String, repo: String, number: Int, method: String, title: String?): Result<Unit> = runCatching {
        val res = api.mergePullRequest(owner, repo, number, MergePrRequest(commitTitle = title, mergeMethod = method))
        if (!res.isSuccessful) throw IllegalStateException("Merge failed (${res.code()})")
        val fullName = "$owner/$repo"
        swrCache?.invalidatePrefix("prs:$fullName")
        eventBus?.emit(RepoMutationEvent.PullsChanged(fullName))
    }

    suspend fun updatePrBranch(owner: String, repo: String, number: Int): Result<Unit> = runCatching {
        api.updatePullRequestBranch(owner, repo, number).ensureSuccess()
        Unit
    }

    // --- Offline Queue ---
    suspend fun processOfflineQueue(): Int {
        val pending = pendingActionDao.getAll()
        var processed = 0
        pending.forEach { action ->
            val ok = runCatching {
                when (action.actionType) {
                    "STAR_REPO" -> api.starRepo(action.targetOwner, action.targetRepo).ensureSuccess()
                    "UNSTAR_REPO" -> api.unstarRepo(action.targetOwner, action.targetRepo).ensureSuccess()
                    "ISSUE_COMMENT" -> api.addIssueComment(action.targetOwner, action.targetRepo, action.targetNumber, CommentRequest(action.payload))
                    "MARK_NOTIF_READ" -> api.markNotificationRead(action.targetId).ensureSuccess()
                }
            }.isSuccess
            if (ok) {
                pendingActionDao.deleteById(action.id)
                processed++
            }
        }
        return processed
    }

    suspend fun clearAllCaches() {
        repoDao.clearAll()
        fileCacheDao.clearAll()
        notificationDao.clearAll()
        swrCache?.clearAll()
    }

    private fun decodeBase64Content(encoded: String?): String {
        if (encoded.isNullOrBlank()) return ""
        return runCatching {
            String(Base64.decode(encoded.replace("\n", ""), Base64.DEFAULT), Charsets.UTF_8)
        }.getOrDefault("")
    }
}

@Serializable
data class HomeDashboardData(
    val contributionCalendar: ContributionCalendar,
    val pinnedRepos: List<Repository>,
    val recentRepos: List<Repository>,
    val assignedIssues: List<IssueItem>,
    val reviewRequests: List<IssueItem>,
    val activityFeed: List<ActivityEvent>
)

@Serializable
data class RepoDetailBundle(
    val repo: Repository,
    val isStarred: Boolean,
    val isWatched: Boolean,
    val languages: Map<String, Long>,
    val readme: String?,
    val branches: List<RepoBranch>
)

@Serializable
data class FileViewData(
    val contentMeta: RepoContent,
    val text: String,
    val fromCache: Boolean
)

@Serializable
data class IssueDetailBundle(
    val issue: IssueItem,
    val comments: List<IssueComment>,
    val timeline: List<IssueTimelineEvent>
)

@Serializable
data class PrDetailBundle(
    val pr: PullRequestItem,
    val files: List<CommitFileChange>,
    val commits: List<CommitItem>,
    val comments: List<IssueComment>,
    val reviews: List<PrReviewItem>,
    val checkRuns: List<CheckRunItem>
)
