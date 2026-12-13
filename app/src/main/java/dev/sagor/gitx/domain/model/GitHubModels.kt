package dev.sagor.gitx.domain.model

import kotlinx.serialization.Serializable

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String, val code: Int? = null) : UiState<Nothing>
}

@Serializable
data class AccountSession(
    val id: Long,
    val login: String,
    val name: String,
    val avatarUrl: String,
    val baseUrl: String = "https://api.github.com/",
    val token: String,
    val email: String = "",
    val bio: String = "",
    val isEnterprise: Boolean = false
)

@Serializable
data class GitUser(
    val id: Long,
    val login: String,
    val name: String,
    val avatarUrl: String,
    val bio: String = "",
    val company: String = "",
    val location: String = "",
    val blog: String = "",
    val email: String = "",
    val twitterUsername: String = "",
    val followers: Int = 0,
    val following: Int = 0,
    val publicRepos: Int = 0,
    val publicGists: Int = 0,
    val htmlUrl: String = "",
    val type: String = "User",
    val statusEmoji: String = "",
    val statusMessage: String = ""
)

@Serializable
data class Repository(
    val id: Long,
    val name: String,
    val fullName: String,
    val ownerLogin: String,
    val ownerAvatarUrl: String,
    val description: String,
    val isPrivate: Boolean,
    val isFork: Boolean,
    val isArchived: Boolean,
    val isTemplate: Boolean = false,
    val language: String?,
    val stargazersCount: Int,
    val forksCount: Int,
    val watchersCount: Int,
    val openIssuesCount: Int,
    val defaultBranch: String,
    val topics: List<String>,
    val licenseName: String?,
    val homepage: String,
    val sizeKb: Long,
    val updatedAt: String,
    val pushedAt: String,
    val htmlUrl: String,
    val cloneUrl: String,
    val sshUrl: String,
    val hasIssues: Boolean = true,
    val hasWiki: Boolean = true,
    val hasProjects: Boolean = true,
    val hasDiscussions: Boolean = false,
    val allowSquashMerge: Boolean = true,
    val allowMergeCommit: Boolean = true,
    val allowRebaseMerge: Boolean = true,
    val isOwnerAdmin: Boolean = false,
    val pagesUrl: String? = null
)

@Serializable
data class RepoContent(
    val name: String,
    val path: String,
    val sha: String,
    val size: Long,
    val type: String, // "file", "dir", "symlink"
    val downloadUrl: String?,
    val htmlUrl: String?,
    val contentBase64: String? = null,
    val lastCommitMessage: String? = null,
    val lastCommitDate: String? = null,
    val isLocallyModified: Boolean = false,
    val isLocallyCreated: Boolean = false
)

@Serializable
data class RepoBranch(
    val name: String,
    val commitSha: String,
    val isProtected: Boolean
)

@Serializable
data class RepoTag(
    val name: String,
    val commitSha: String,
    val zipballUrl: String
)

@Serializable
data class CommitItem(
    val sha: String,
    val shortSha: String,
    val message: String,
    val authorName: String,
    val authorLogin: String?,
    val authorAvatarUrl: String?,
    val date: String,
    val htmlUrl: String
)

@Serializable
data class CommitDetail(
    val sha: String,
    val message: String,
    val authorName: String,
    val authorAvatarUrl: String?,
    val date: String,
    val additions: Int,
    val deletions: Int,
    val files: List<CommitFileChange>
)

@Serializable
data class CommitFileChange(
    val filename: String,
    val status: String,
    val additions: Int,
    val deletions: Int,
    val changes: Int,
    val patch: String?,
    val blobUrl: String?
)

data class StagedFileChange(
    val path: String,
    val action: StageAction,
    val content: String = "",
    val binaryBytes: ByteArray? = null
)

enum class StageAction {
    MODIFY, CREATE, DELETE
}

@Serializable
data class LabelItem(
    val id: Long,
    val name: String,
    val colorHex: String,
    val description: String
)

@Serializable
data class MilestoneItem(
    val id: Long,
    val number: Int,
    val title: String,
    val description: String,
    val state: String,
    val openIssues: Int,
    val closedIssues: Int,
    val dueOn: String?
)

@Serializable
data class ReactionSummary(
    val content: String,
    val count: Int
)

@Serializable
data class IssueItem(
    val id: Long,
    val number: Int,
    val title: String,
    val body: String,
    val state: String,
    val stateReason: String? = null,
    val authorLogin: String,
    val authorAvatarUrl: String,
    val labels: List<LabelItem>,
    val assignees: List<GitUser>,
    val milestone: MilestoneItem? = null,
    val commentsCount: Int,
    val createdAt: String,
    val updatedAt: String,
    val htmlUrl: String,
    val isPullRequest: Boolean = false,
    val isLocked: Boolean = false,
    val repoFullName: String = "",
    val reactions: List<ReactionSummary> = emptyList()
)

@Serializable
data class IssueComment(
    val id: Long,
    val body: String,
    val authorLogin: String,
    val authorAvatarUrl: String,
    val createdAt: String,
    val updatedAt: String,
    val path: String? = null,
    val line: Int? = null,
    val reactions: List<ReactionSummary> = emptyList()
)

@Serializable
data class IssueTimelineEvent(
    val id: Long,
    val event: String,
    val actorLogin: String,
    val actorAvatarUrl: String?,
    val createdAt: String,
    val labelName: String? = null,
    val commitId: String? = null
)

@Serializable
data class PullRequestItem(
    val id: Long,
    val number: Int,
    val title: String,
    val body: String,
    val state: String,
    val isDraft: Boolean,
    val isMerged: Boolean,
    val mergeableState: String,
    val authorLogin: String,
    val authorAvatarUrl: String,
    val headRef: String,
    val headSha: String,
    val baseRef: String,
    val additions: Int,
    val deletions: Int,
    val changedFiles: Int,
    val commitsCount: Int,
    val commentsCount: Int,
    val labels: List<LabelItem>,
    val createdAt: String,
    val updatedAt: String,
    val htmlUrl: String,
    val repoFullName: String = ""
)

@Serializable
data class PrReviewItem(
    val id: Long,
    val userLogin: String,
    val userAvatarUrl: String,
    val state: String,
    val body: String,
    val submittedAt: String
)

@Serializable
data class CheckRunItem(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String?,
    val detailsUrl: String?,
    val startedAt: String?,
    val completedAt: String?
)

@Serializable
data class WorkflowItem(
    val id: Long,
    val name: String,
    val path: String,
    val state: String,
    val htmlUrl: String
)

@Serializable
data class WorkflowRunItem(
    val id: Long,
    val name: String,
    val runNumber: Int,
    val event: String,
    val status: String,
    val conclusion: String?,
    val headBranch: String,
    val headSha: String,
    val actorLogin: String,
    val actorAvatarUrl: String,
    val createdAt: String,
    val updatedAt: String,
    val htmlUrl: String,
    val workflowId: Long,
    val repoFullName: String = ""
)

@Serializable
data class WorkflowStepItem(
    val number: Int,
    val name: String,
    val status: String,
    val conclusion: String?,
    val startedAt: String?,
    val completedAt: String?
)

@Serializable
data class WorkflowJobItem(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String?,
    val startedAt: String?,
    val completedAt: String?,
    val steps: List<WorkflowStepItem>
)

@Serializable
data class ArtifactItem(
    val id: Long,
    val name: String,
    val sizeInBytes: Long,
    val expired: Boolean,
    val createdAt: String,
    val archiveDownloadUrl: String
)

@Serializable
data class ActionSecretItem(
    val name: String,
    val updatedAt: String
)

@Serializable
data class ActionVariableItem(
    val name: String,
    val value: String,
    val updatedAt: String
)

@Serializable
data class ActionCacheItem(
    val id: Long,
    val key: String,
    val sizeInBytes: Long,
    val createdAt: String,
    val lastAccessedAt: String
)

@Serializable
data class NotificationItem(
    val id: String,
    val unread: Boolean,
    val reason: String,
    val title: String,
    val subjectType: String,
    val subjectUrl: String?,
    val repoFullName: String,
    val repoOwnerAvatar: String,
    val updatedAt: String
)

@Serializable
data class ReleaseAssetItem(
    val id: Long,
    val name: String,
    val size: Long,
    val downloadCount: Int,
    val browserDownloadUrl: String
)

@Serializable
data class ReleaseItem(
    val id: Long,
    val tagName: String,
    val name: String,
    val body: String,
    val isDraft: Boolean,
    val isPrerelease: Boolean,
    val authorLogin: String,
    val authorAvatarUrl: String,
    val createdAt: String,
    val publishedAt: String?,
    val assets: List<ReleaseAssetItem>,
    val htmlUrl: String
)

@Serializable
data class GistFileItem(
    val filename: String,
    val language: String?,
    val size: Long,
    val content: String,
    val rawUrl: String?
)

@Serializable
data class GistItem(
    val id: String,
    val description: String,
    val isPublic: Boolean,
    val ownerLogin: String,
    val ownerAvatarUrl: String,
    val commentsCount: Int,
    val createdAt: String,
    val updatedAt: String,
    val files: List<GistFileItem>,
    val htmlUrl: String
)

@Serializable
data class ActivityEvent(
    val id: String,
    val type: String,
    val actorLogin: String,
    val actorAvatarUrl: String,
    val repoName: String,
    val summary: String,
    val createdAt: String
)

@Serializable
data class ContributionDay(
    val date: String,
    val count: Int,
    val level: Int
)

@Serializable
data class ContributionCalendar(
    val totalContributions: Int,
    val weeks: List<List<ContributionDay>>,
    val currentStreak: Int,
    val longestStreak: Int
)

@Serializable
data class DiscussionCategory(
    val id: String,
    val name: String,
    val emoji: String
)

@Serializable
data class DiscussionItem(
    val id: String,
    val number: Int,
    val title: String,
    val body: String,
    val categoryName: String,
    val authorLogin: String,
    val authorAvatarUrl: String,
    val upvoteCount: Int,
    val viewerHasUpvoted: Boolean,
    val commentsCount: Int,
    val createdAt: String
)

@Serializable
data class ProjectV2Column(
    val id: String,
    val name: String
)

@Serializable
data class ProjectV2Card(
    val id: String,
    val title: String,
    val statusName: String,
    val statusOptionId: String?,
    val contentType: String,
    val number: Int?
)

@Serializable
data class ProjectV2Board(
    val id: String,
    val title: String,
    val number: Int,
    val statusFieldId: String?,
    val columns: List<ProjectV2Column>,
    val cards: List<ProjectV2Card>
)

@Serializable
data class TrafficStats(
    val viewsCount: Int,
    val viewsUniques: Int,
    val clonesCount: Int,
    val clonesUniques: Int,
    val referrers: List<Pair<String, Int>>
)

data class RateLimitBucket(
    val limit: Int,
    val remaining: Int,
    val resetEpochSeconds: Long
)

data class RateLimitStatus(
    val core: RateLimitBucket = RateLimitBucket(5000, 5000, 0),
    val search: RateLimitBucket = RateLimitBucket(30, 30, 0),
    val graphql: RateLimitBucket = RateLimitBucket(5000, 5000, 0)
)

@Serializable
data class BlameRangeItem(
    val startingLine: Int,
    val endingLine: Int,
    val commitSha: String,
    val commitMessage: String,
    val authorLogin: String,
    val committedDate: String
)

data class StarredList(
    val id: Long = 0,
    val name: String,
    val description: String = "",
    val repoFullNames: List<String> = emptyList()
)

data class RepoWebhook(
    val id: Long,
    val name: String,
    val active: Boolean,
    val events: List<String>,
    val url: String
)

data class DeployKeyItem(
    val id: Long,
    val title: String,
    val readOnly: Boolean,
    val createdAt: String
)

@Serializable
data class DependabotAlertItem(
    val number: Int,
    val state: String,
    val severity: String,
    val packageName: String,
    val summary: String
)

// --- Offline Repository Mode Models ---

data class OfflineSyncState(
    val repoFullName: String,
    val downloadedFiles: Int,
    val totalFiles: Int,
    val currentPath: String = ""
)

enum class OfflineChangeType {
    ADDED, MODIFIED, DELETED
}

data class OfflineDiffSummary(
    val path: String,
    val changeType: OfflineChangeType,
    val additions: Int,
    val deletions: Int,
    val diffPreview: String
)

sealed interface RemoteConflictStatus {
    data object UpToDate : RemoteConflictStatus
    data class RemoteAhead(val localBaseSha: String, val remoteHeadSha: String) : RemoteConflictStatus
}

sealed interface OfflinePushResult {
    data class Success(val commitSha: String, val pushedFilesCount: Int) : OfflinePushResult
    data class Conflict(val localBaseSha: String, val remoteHeadSha: String) : OfflinePushResult
    data object NothingToPush : OfflinePushResult
}
