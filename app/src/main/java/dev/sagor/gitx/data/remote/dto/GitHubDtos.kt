package dev.sagor.gitx.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class UserDto(
    val id: Long = 0,
    val login: String = "",
    val name: String? = null,
    @SerialName("avatar_url") val avatarUrl: String = "",
    val bio: String? = null,
    val company: String? = null,
    val location: String? = null,
    val blog: String? = null,
    val email: String? = null,
    @SerialName("twitter_username") val twitterUsername: String? = null,
    val followers: Int = 0,
    val following: Int = 0,
    @SerialName("public_repos") val publicRepos: Int = 0,
    @SerialName("public_gists") val publicGists: Int = 0,
    @SerialName("html_url") val htmlUrl: String = "",
    val type: String = "User"
)

@Serializable
data class UpdateProfileRequest(
    val name: String? = null,
    val bio: String? = null,
    val company: String? = null,
    val location: String? = null,
    val blog: String? = null
)

@Serializable
data class LicenseDto(
    val key: String = "",
    val name: String = "",
    @SerialName("spdx_id") val spdxId: String? = null
)

@Serializable
data class PermissionsDto(
    val admin: Boolean = false,
    val push: Boolean = false,
    val pull: Boolean = false
)

@Serializable
data class RepoDto(
    val id: Long = 0,
    val name: String = "",
    @SerialName("full_name") val fullName: String = "",
    val owner: UserDto = UserDto(),
    val description: String? = null,
    @SerialName("private") val isPrivate: Boolean = false,
    val fork: Boolean = false,
    val archived: Boolean = false,
    @SerialName("is_template") val isTemplate: Boolean = false,
    val language: String? = null,
    @SerialName("stargazers_count") val stargazersCount: Int = 0,
    @SerialName("forks_count") val forksCount: Int = 0,
    @SerialName("watchers_count") val watchersCount: Int = 0,
    @SerialName("open_issues_count") val openIssuesCount: Int = 0,
    @SerialName("default_branch") val defaultBranch: String = "main",
    val topics: List<String> = emptyList(),
    val license: LicenseDto? = null,
    val homepage: String? = null,
    val size: Long = 0,
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("pushed_at") val pushedAt: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("clone_url") val cloneUrl: String = "",
    @SerialName("ssh_url") val sshUrl: String = "",
    @SerialName("has_issues") val hasIssues: Boolean = true,
    @SerialName("has_wiki") val hasWiki: Boolean = true,
    @SerialName("has_projects") val hasProjects: Boolean = true,
    @SerialName("has_discussions") val hasDiscussions: Boolean = false,
    @SerialName("allow_squash_merge") val allowSquashMerge: Boolean = true,
    @SerialName("allow_merge_commit") val allowMergeCommit: Boolean = true,
    @SerialName("allow_rebase_merge") val allowRebaseMerge: Boolean = true,
    val permissions: PermissionsDto? = null
)

@Serializable
data class CreateRepoRequest(
    val name: String,
    val description: String = "",
    @SerialName("private") val isPrivate: Boolean = false,
    @SerialName("auto_init") val autoInit: Boolean = true,
    @SerialName("gitignore_template") val gitignoreTemplate: String? = null,
    @SerialName("license_template") val licenseTemplate: String? = null
)

@Serializable
data class CreateRepoFromTemplateRequest(
    val owner: String? = null,
    val name: String,
    val description: String = "",
    @SerialName("private") val isPrivate: Boolean = false
)

@Serializable
data class UpdateRepoRequest(
    val name: String? = null,
    val description: String? = null,
    val homepage: String? = null,
    @SerialName("private") val isPrivate: Boolean? = null,
    @SerialName("default_branch") val defaultBranch: String? = null,
    @SerialName("has_issues") val hasIssues: Boolean? = null,
    @SerialName("has_wiki") val hasWiki: Boolean? = null,
    @SerialName("has_projects") val hasProjects: Boolean? = null,
    @SerialName("has_discussions") val hasDiscussions: Boolean? = null,
    val archived: Boolean? = null
)

@Serializable
data class TopicsRequest(val names: List<String>)

@Serializable
data class ContentDto(
    val name: String = "",
    val path: String = "",
    val sha: String = "",
    val size: Long = 0,
    val type: String = "file",
    @SerialName("download_url") val downloadUrl: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null,
    val content: String? = null,
    val encoding: String? = null
)

@Serializable
data class GitBlobDto(
    val sha: String = "",
    val size: Long = 0,
    val content: String = "",
    val encoding: String = "base64"
)

@Serializable
data class CreateBlobRequest(
    val content: String,
    val encoding: String = "base64"
)

@Serializable
data class CreateBlobResponse(val sha: String = "")

@Serializable
data class TreeItemRequest(
    val path: String,
    val mode: String = "100644",
    val type: String = "blob",
    val sha: String? = null
)

@Serializable
data class CreateTreeRequest(
    @SerialName("base_tree") val baseTree: String,
    val tree: List<TreeItemRequest>
)

@Serializable
data class CreateTreeResponse(val sha: String = "")

@Serializable
data class GitTreeEntryDto(
    val path: String = "",
    val mode: String = "100644",
    val type: String = "blob",
    val sha: String = "",
    val size: Long = 0
)

@Serializable
data class GitTreeResponseDto(
    val sha: String = "",
    val tree: List<GitTreeEntryDto> = emptyList(),
    val truncated: Boolean = false
)

@Serializable
data class CreateGitCommitRequest(
    val message: String,
    val tree: String,
    val parents: List<String>
)

@Serializable
data class CreateGitCommitResponse(val sha: String = "")

@Serializable
data class UpdateRefRequest(val sha: String, val force: Boolean = false)

@Serializable
data class CreateRefRequest(val ref: String, val sha: String)

@Serializable
data class RefObjectDto(val sha: String = "", val type: String = "")

@Serializable
data class GitRefDto(val ref: String = "", @SerialName("object") val obj: RefObjectDto = RefObjectDto())

@Serializable
data class GitCommitObjectDto(
    val sha: String = "",
    val tree: RefObjectDto = RefObjectDto()
)

@Serializable
data class BranchDto(
    val name: String = "",
    val commit: RefObjectDto = RefObjectDto(),
    @SerialName("protected") val isProtected: Boolean = false
)

@Serializable
data class TagDto(
    val name: String = "",
    val commit: RefObjectDto = RefObjectDto(),
    @SerialName("zipball_url") val zipballUrl: String = ""
)

@Serializable
data class CommitAuthorDto(
    val name: String = "",
    val email: String = "",
    val date: String = ""
)

@Serializable
data class CommitCoreDto(
    val message: String = "",
    val author: CommitAuthorDto = CommitAuthorDto(),
    val tree: RefObjectDto = RefObjectDto()
)

@Serializable
data class CommitStatsDto(
    val additions: Int = 0,
    val deletions: Int = 0,
    val total: Int = 0
)

@Serializable
data class CommitFileDto(
    val filename: String = "",
    val status: String = "modified",
    val additions: Int = 0,
    val deletions: Int = 0,
    val changes: Int = 0,
    val patch: String? = null,
    @SerialName("blob_url") val blobUrl: String? = null
)

@Serializable
data class CommitDto(
    val sha: String = "",
    val commit: CommitCoreDto = CommitCoreDto(),
    val author: UserDto? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val stats: CommitStatsDto? = null,
    val files: List<CommitFileDto> = emptyList()
)

@Serializable
data class CompareResponseDto(
    val status: String = "",
    @SerialName("ahead_by") val aheadBy: Int = 0,
    @SerialName("behind_by") val behindBy: Int = 0,
    val commits: List<CommitDto> = emptyList(),
    val files: List<CommitFileDto> = emptyList()
)

@Serializable
data class LabelDto(
    val id: Long = 0,
    val name: String = "",
    val color: String = "3D7BFF",
    val description: String? = null
)

@Serializable
data class CreateLabelRequest(
    val name: String,
    val color: String,
    val description: String = ""
)

@Serializable
data class MilestoneDto(
    val id: Long = 0,
    val number: Int = 0,
    val title: String = "",
    val description: String? = null,
    val state: String = "open",
    @SerialName("open_issues") val openIssues: Int = 0,
    @SerialName("closed_issues") val closedIssues: Int = 0,
    @SerialName("due_on") val dueOn: String? = null
)

@Serializable
data class CreateMilestoneRequest(
    val title: String,
    val description: String = "",
    val state: String = "open"
)

@Serializable
data class ReactionRollupDto(
    @SerialName("+1") val plusOne: Int = 0,
    @SerialName("-1") val minusOne: Int = 0,
    val laugh: Int = 0,
    val hooray: Int = 0,
    val confused: Int = 0,
    val heart: Int = 0,
    val rocket: Int = 0,
    val eyes: Int = 0
)

@Serializable
data class CreateReactionRequest(val content: String)

@Serializable
data class IssueDto(
    val id: Long = 0,
    val number: Int = 0,
    val title: String = "",
    val body: String? = null,
    val state: String = "open",
    @SerialName("state_reason") val stateReason: String? = null,
    val user: UserDto = UserDto(),
    val labels: List<LabelDto> = emptyList(),
    val assignees: List<UserDto> = emptyList(),
    val milestone: MilestoneDto? = null,
    val comments: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("pull_request") val pullRequest: JsonElement? = null,
    val locked: Boolean = false,
    @SerialName("repository_url") val repositoryUrl: String = "",
    val reactions: ReactionRollupDto? = null
)

@Serializable
data class CreateIssueRequest(
    val title: String,
    val body: String = "",
    val labels: List<String> = emptyList(),
    val assignees: List<String> = emptyList()
)

@Serializable
data class UpdateIssueRequest(
    val title: String? = null,
    val body: String? = null,
    val state: String? = null,
    @SerialName("state_reason") val stateReason: String? = null,
    val labels: List<String>? = null,
    val assignees: List<String>? = null
)

@Serializable
data class CommentDto(
    val id: Long = 0,
    val body: String? = null,
    val user: UserDto = UserDto(),
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val path: String? = null,
    val line: Int? = null,
    val reactions: ReactionRollupDto? = null
)

@Serializable
data class CommentRequest(val body: String)

@Serializable
data class TimelineEventDto(
    val id: Long = 0,
    val event: String = "",
    val actor: UserDto? = null,
    @SerialName("created_at") val createdAt: String? = null,
    val label: LabelDto? = null,
    @SerialName("commit_id") val commitId: String? = null
)

@Serializable
data class PrBranchRefDto(
    val ref: String = "",
    val sha: String = "",
    val label: String = ""
)

@Serializable
data class PullRequestDto(
    val id: Long = 0,
    val number: Int = 0,
    val title: String = "",
    val body: String? = null,
    val state: String = "open",
    val draft: Boolean = false,
    val merged: Boolean = false,
    @SerialName("mergeable_state") val mergeableState: String? = null,
    val user: UserDto = UserDto(),
    val head: PrBranchRefDto = PrBranchRefDto(),
    val base: PrBranchRefDto = PrBranchRefDto(),
    val additions: Int = 0,
    val deletions: Int = 0,
    @SerialName("changed_files") val changedFiles: Int = 0,
    val commits: Int = 0,
    val comments: Int = 0,
    val labels: List<LabelDto> = emptyList(),
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("html_url") val htmlUrl: String = ""
)

@Serializable
data class CreatePullRequest(
    val title: String,
    val body: String = "",
    val head: String,
    val base: String,
    val draft: Boolean = false
)

@Serializable
data class MergePrRequest(
    @SerialName("commit_title") val commitTitle: String? = null,
    @SerialName("commit_message") val commitMessage: String? = null,
    @SerialName("merge_method") val mergeMethod: String = "merge"
)

@Serializable
data class PrReviewDto(
    val id: Long = 0,
    val user: UserDto = UserDto(),
    val state: String = "",
    val body: String? = null,
    @SerialName("submitted_at") val submittedAt: String? = null
)

@Serializable
data class CreatePrReviewRequest(
    val body: String = "",
    val event: String = "COMMENT" // APPROVE, REQUEST_CHANGES, COMMENT
)

@Serializable
data class CreateInlineReviewCommentRequest(
    val body: String,
    @SerialName("commit_id") val commitId: String,
    val path: String,
    val line: Int,
    val side: String = "RIGHT"
)

@Serializable
data class CheckRunDto(
    val id: Long = 0,
    val name: String = "",
    val status: String = "",
    val conclusion: String? = null,
    @SerialName("details_url") val detailsUrl: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null
)

@Serializable
data class CheckRunsResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    @SerialName("check_runs") val checkRuns: List<CheckRunDto> = emptyList()
)

@Serializable
data class WorkflowDto(
    val id: Long = 0,
    val name: String = "",
    val path: String = "",
    val state: String = "active",
    @SerialName("html_url") val htmlUrl: String = ""
)

@Serializable
data class WorkflowsResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val workflows: List<WorkflowDto> = emptyList()
)

@Serializable
data class WorkflowRunDto(
    val id: Long = 0,
    val name: String? = null,
    @SerialName("run_number") val runNumber: Int = 0,
    val event: String = "",
    val status: String = "",
    val conclusion: String? = null,
    @SerialName("head_branch") val headBranch: String? = null,
    @SerialName("head_sha") val headSha: String = "",
    val actor: UserDto? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("workflow_id") val workflowId: Long = 0
)

@Serializable
data class WorkflowRunsResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    @SerialName("workflow_runs") val workflowRuns: List<WorkflowRunDto> = emptyList()
)

@Serializable
data class WorkflowStepDto(
    val number: Int = 0,
    val name: String = "",
    val status: String = "",
    val conclusion: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null
)

@Serializable
data class WorkflowJobDto(
    val id: Long = 0,
    val name: String = "",
    val status: String = "",
    val conclusion: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    val steps: List<WorkflowStepDto> = emptyList()
)

@Serializable
data class WorkflowJobsResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val jobs: List<WorkflowJobDto> = emptyList()
)

@Serializable
data class WorkflowDispatchRequest(
    val ref: String,
    val inputs: Map<String, String> = emptyMap()
)

@Serializable
data class ArtifactDto(
    val id: Long = 0,
    val name: String = "",
    @SerialName("size_in_bytes") val sizeInBytes: Long = 0,
    val expired: Boolean = false,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("archive_download_url") val archiveDownloadUrl: String = ""
)

@Serializable
data class ArtifactsResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val artifacts: List<ArtifactDto> = emptyList()
)

@Serializable
data class PublicKeyDto(
    @SerialName("key_id") val keyId: String = "",
    val key: String = ""
)

@Serializable
data class SecretDto(
    val name: String = "",
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class SecretsResponseDto(val secrets: List<SecretDto> = emptyList())

@Serializable
data class CreateSecretRequest(
    @SerialName("encrypted_value") val encryptedValue: String,
    @SerialName("key_id") val keyId: String
)

@Serializable
data class VariableDto(
    val name: String = "",
    val value: String = "",
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class VariablesResponseDto(val variables: List<VariableDto> = emptyList())

@Serializable
data class CreateVariableRequest(val name: String, val value: String)

@Serializable
data class ActionCacheDto(
    val id: Long = 0,
    val key: String = "",
    @SerialName("size_in_bytes") val sizeInBytes: Long = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("last_accessed_at") val lastAccessedAt: String = ""
)

@Serializable
data class ActionCachesResponseDto(
    @SerialName("actions_caches") val actionsCaches: List<ActionCacheDto> = emptyList()
)

@Serializable
data class NotificationSubjectDto(
    val title: String = "",
    val url: String? = null,
    val type: String = ""
)

@Serializable
data class NotificationDto(
    val id: String = "",
    val unread: Boolean = true,
    val reason: String = "",
    val subject: NotificationSubjectDto = NotificationSubjectDto(),
    val repository: RepoDto = RepoDto(),
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class ReleaseAssetDto(
    val id: Long = 0,
    val name: String = "",
    val size: Long = 0,
    @SerialName("download_count") val downloadCount: Int = 0,
    @SerialName("browser_download_url") val browserDownloadUrl: String = ""
)

@Serializable
data class ReleaseDto(
    val id: Long = 0,
    @SerialName("tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val author: UserDto = UserDto(),
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("published_at") val publishedAt: String? = null,
    val assets: List<ReleaseAssetDto> = emptyList(),
    @SerialName("html_url") val htmlUrl: String = ""
)

@Serializable
data class CreateReleaseRequest(
    @SerialName("tag_name") val tagName: String,
    @SerialName("target_commitish") val targetCommitish: String? = null,
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false
)

@Serializable
data class GistFileDto(
    val filename: String = "",
    val language: String? = null,
    val size: Long = 0,
    val content: String? = null,
    @SerialName("raw_url") val rawUrl: String? = null
)

@Serializable
data class GistDto(
    val id: String = "",
    val description: String? = null,
    @SerialName("public") val isPublic: Boolean = true,
    val owner: UserDto? = null,
    val comments: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val files: Map<String, GistFileDto> = emptyMap(),
    @SerialName("html_url") val htmlUrl: String = ""
)

@Serializable
data class GistFileInput(val content: String)

@Serializable
data class CreateGistRequest(
    val description: String = "",
    @SerialName("public") val isPublic: Boolean = true,
    val files: Map<String, GistFileInput>
)

@Serializable
data class EventDto(
    val id: String = "",
    val type: String = "",
    val actor: UserDto = UserDto(),
    val repo: EventRepoDto = EventRepoDto(),
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class EventRepoDto(val name: String = "")

@Serializable
data class SearchReposResponse(val items: List<RepoDto> = emptyList())

@Serializable
data class SearchIssuesResponse(val items: List<IssueDto> = emptyList())

@Serializable
data class SearchUsersResponse(val items: List<UserDto> = emptyList())

@Serializable
data class CodeSearchItemDto(
    val name: String = "",
    val path: String = "",
    val sha: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val repository: RepoDto = RepoDto()
)

@Serializable
data class SearchCodeResponse(val items: List<CodeSearchItemDto> = emptyList())

@Serializable
data class SearchCommitsResponse(val items: List<CommitDto> = emptyList())

@Serializable
data class TrafficViewsDto(val count: Int = 0, val uniques: Int = 0)

@Serializable
data class TrafficClonesDto(val count: Int = 0, val uniques: Int = 0)

@Serializable
data class TrafficReferrerDto(val referrer: String = "", val count: Int = 0, val uniques: Int = 0)

@Serializable
data class WebhookConfigDto(val url: String = "", @SerialName("content_type") val contentType: String = "json")

@Serializable
data class WebhookDto(
    val id: Long = 0,
    val name: String = "web",
    val active: Boolean = true,
    val events: List<String> = emptyList(),
    val config: WebhookConfigDto = WebhookConfigDto()
)

@Serializable
data class CreateWebhookRequest(
    val name: String = "web",
    val active: Boolean = true,
    val events: List<String> = listOf("push", "pull_request"),
    val config: WebhookConfigDto
)

@Serializable
data class DeployKeyDto(
    val id: Long = 0,
    val title: String = "",
    @SerialName("read_only") val readOnly: Boolean = true,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class CreateDeployKeyRequest(val title: String, val key: String, @SerialName("read_only") val readOnly: Boolean = true)

@Serializable
data class DependabotAdvisoryDto(val severity: String = "medium", val summary: String = "")

@Serializable
data class DependabotDependencyDto(@SerialName("package") val pkg: DependabotPackageDto = DependabotPackageDto())

@Serializable
data class DependabotPackageDto(val name: String = "")

@Serializable
data class DependabotAlertDto(
    val number: Int = 0,
    val state: String = "open",
    @SerialName("security_advisory") val advisory: DependabotAdvisoryDto = DependabotAdvisoryDto(),
    val dependency: DependabotDependencyDto = DependabotDependencyDto()
)

@Serializable
data class DeviceCodeResponse(
    @SerialName("device_code") val deviceCode: String = "",
    @SerialName("user_code") val userCode: String = "",
    @SerialName("verification_uri") val verificationUri: String = "",
    @SerialName("expires_in") val expiresIn: Int = 900,
    val interval: Int = 5
)

@Serializable
data class OAuthTokenResponse(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("token_type") val tokenType: String? = null,
    val scope: String? = null,
    val error: String? = null,
    @SerialName("error_description") val errorDescription: String? = null
)

@Serializable
data class RateLimitResourceDto(val limit: Int = 0, val remaining: Int = 0, val reset: Long = 0)

@Serializable
data class RateLimitResourcesDto(
    val core: RateLimitResourceDto = RateLimitResourceDto(5000, 5000, 0),
    val search: RateLimitResourceDto = RateLimitResourceDto(30, 30, 0),
    val graphql: RateLimitResourceDto = RateLimitResourceDto(5000, 5000, 0)
)

@Serializable
data class RateLimitResponseDto(val resources: RateLimitResourcesDto = RateLimitResourcesDto())

@Serializable
data class GraphQLRequest(
    val query: String,
    val variables: Map<String, JsonElement> = emptyMap()
)

@Serializable
data class GraphQLResponse(
    val data: JsonElement? = null,
    val errors: List<GraphQLErrorDto> = emptyList()
)

@Serializable
data class GraphQLErrorDto(val message: String = "")
