package dev.sagor.gitx.data.remote.api

import dev.sagor.gitx.data.remote.dto.*
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface GitHubRestApi {

    // --- Auth & User ---
    @GET("user")
    suspend fun getAuthenticatedUser(): UserDto

    @PATCH("user")
    suspend fun updateAuthenticatedUser(@Body body: UpdateProfileRequest): UserDto

    @GET("users/{username}")
    suspend fun getUser(@Path("username") username: String): UserDto

    @GET("user/following/{username}")
    suspend fun checkFollowing(@Path("username") username: String): Response<Unit>

    @PUT("user/following/{username}")
    suspend fun followUser(@Path("username") username: String): Response<Unit>

    @DELETE("user/following/{username}")
    suspend fun unfollowUser(@Path("username") username: String): Response<Unit>

    @GET("user/blocks/{username}")
    suspend fun checkBlocked(@Path("username") username: String): Response<Unit>

    @PUT("user/blocks/{username}")
    suspend fun blockUser(@Path("username") username: String): Response<Unit>

    @DELETE("user/blocks/{username}")
    suspend fun unblockUser(@Path("username") username: String): Response<Unit>

    @GET("users/{username}/followers")
    suspend fun getUserFollowers(@Path("username") username: String, @Query("per_page") perPage: Int = 50): List<UserDto>

    @GET("users/{username}/following")
    suspend fun getUserFollowing(@Path("username") username: String, @Query("per_page") perPage: Int = 50): List<UserDto>

    @GET("user/orgs")
    suspend fun getMyOrgs(): List<UserDto>

    @GET("users/{username}/orgs")
    suspend fun getUserOrgs(@Path("username") username: String): List<UserDto>

    @GET("orgs/{org}/members")
    suspend fun getOrgMembers(@Path("org") org: String, @Query("per_page") perPage: Int = 50): List<UserDto>

    @GET("orgs/{org}/repos")
    suspend fun getOrgRepos(@Path("org") org: String, @Query("per_page") perPage: Int = 50): List<RepoDto>

    @GET("users/{username}/received_events")
    suspend fun getReceivedEvents(@Path("username") username: String, @Query("per_page") perPage: Int = 40): List<EventDto>

    @GET("rate_limit")
    suspend fun getRateLimit(): RateLimitResponseDto

    // --- Repositories ---
    @GET("user/repos")
    suspend fun getMyRepos(
        @Query("affiliation") affiliation: String = "owner,collaborator,organization_member",
        @Query("sort") sort: String = "updated",
        @Query("per_page") perPage: Int = 50,
        @Query("page") page: Int = 1
    ): List<RepoDto>

    @GET("user/starred")
    suspend fun getMyStarredRepos(
        @Query("sort") sort: String = "updated",
        @Query("per_page") perPage: Int = 50,
        @Query("page") page: Int = 1
    ): List<RepoDto>

    @GET("user/subscriptions")
    suspend fun getMyWatchedRepos(
        @Query("per_page") perPage: Int = 50,
        @Query("page") page: Int = 1
    ): List<RepoDto>

    @GET("users/{username}/repos")
    suspend fun getUserRepos(
        @Path("username") username: String,
        @Query("sort") sort: String = "updated",
        @Query("per_page") perPage: Int = 50
    ): List<RepoDto>

    @GET("users/{username}/starred")
    suspend fun getUserStarredRepos(@Path("username") username: String, @Query("per_page") perPage: Int = 50): List<RepoDto>

    @POST("user/repos")
    suspend fun createRepo(@Body body: CreateRepoRequest): RepoDto

    @POST("repos/{template_owner}/{template_repo}/generate")
    suspend fun createRepoFromTemplate(
        @Path("template_owner") templateOwner: String,
        @Path("template_repo") templateRepo: String,
        @Body body: CreateRepoFromTemplateRequest
    ): RepoDto

    @GET("repos/{owner}/{repo}")
    suspend fun getRepo(@Path("owner") owner: String, @Path("repo") repo: String): RepoDto

    @PATCH("repos/{owner}/{repo}")
    suspend fun updateRepo(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: UpdateRepoRequest
    ): RepoDto

    @PUT("repos/{owner}/{repo}/topics")
    suspend fun replaceRepoTopics(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: TopicsRequest
    ): Response<Unit>

    @DELETE("repos/{owner}/{repo}")
    suspend fun deleteRepo(@Path("owner") owner: String, @Path("repo") repo: String): Response<Unit>

    @GET("user/starred/{owner}/{repo}")
    suspend fun isRepoStarred(@Path("owner") owner: String, @Path("repo") repo: String): Response<Unit>

    @PUT("user/starred/{owner}/{repo}")
    suspend fun starRepo(@Path("owner") owner: String, @Path("repo") repo: String): Response<Unit>

    @DELETE("user/starred/{owner}/{repo}")
    suspend fun unstarRepo(@Path("owner") owner: String, @Path("repo") repo: String): Response<Unit>

    @GET("repos/{owner}/{repo}/subscription")
    suspend fun getRepoSubscription(@Path("owner") owner: String, @Path("repo") repo: String): Response<ResponseBody>

    @PUT("repos/{owner}/{repo}/subscription")
    suspend fun setRepoSubscription(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: Map<String, Boolean>
    ): Response<ResponseBody>

    @DELETE("repos/{owner}/{repo}/subscription")
    suspend fun deleteRepoSubscription(@Path("owner") owner: String, @Path("repo") repo: String): Response<Unit>

    @POST("repos/{owner}/{repo}/forks")
    suspend fun forkRepo(@Path("owner") owner: String, @Path("repo") repo: String): RepoDto

    @GET("repos/{owner}/{repo}/languages")
    suspend fun getRepoLanguages(@Path("owner") owner: String, @Path("repo") repo: String): Map<String, Long>

    @GET("repos/{owner}/{repo}/contributors")
    suspend fun getRepoContributors(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 30): List<UserDto>

    @GET("repos/{owner}/{repo}/traffic/views")
    suspend fun getTrafficViews(@Path("owner") owner: String, @Path("repo") repo: String): TrafficViewsDto

    @GET("repos/{owner}/{repo}/traffic/clones")
    suspend fun getTrafficClones(@Path("owner") owner: String, @Path("repo") repo: String): TrafficClonesDto

    @GET("repos/{owner}/{repo}/traffic/popular/referrers")
    suspend fun getTrafficReferrers(@Path("owner") owner: String, @Path("repo") repo: String): List<TrafficReferrerDto>

    @GET("repos/{owner}/{repo}/dependabot/alerts")
    suspend fun getDependabotAlerts(@Path("owner") owner: String, @Path("repo") repo: String): List<DependabotAlertDto>

    @GET("repos/{owner}/{repo}/collaborators")
    suspend fun getCollaborators(@Path("owner") owner: String, @Path("repo") repo: String): List<UserDto>

    @PUT("repos/{owner}/{repo}/collaborators/{username}")
    suspend fun addCollaborator(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("username") username: String,
        @Body body: Map<String, String> = mapOf("permission" to "push")
    ): Response<Unit>

    @DELETE("repos/{owner}/{repo}/collaborators/{username}")
    suspend fun removeCollaborator(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("username") username: String
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/hooks")
    suspend fun getWebhooks(@Path("owner") owner: String, @Path("repo") repo: String): List<WebhookDto>

    @POST("repos/{owner}/{repo}/hooks")
    suspend fun createWebhook(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateWebhookRequest
    ): WebhookDto

    @DELETE("repos/{owner}/{repo}/hooks/{hook_id}")
    suspend fun deleteWebhook(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("hook_id") hookId: Long
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/keys")
    suspend fun getDeployKeys(@Path("owner") owner: String, @Path("repo") repo: String): List<DeployKeyDto>

    @POST("repos/{owner}/{repo}/keys")
    suspend fun createDeployKey(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateDeployKeyRequest
    ): DeployKeyDto

    @DELETE("repos/{owner}/{repo}/keys/{key_id}")
    suspend fun deleteDeployKey(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("key_id") keyId: Long
    ): Response<Unit>

    // --- Code, Git Data API, Branches, Commits ---
    @GET("repos/{owner}/{repo}/readme")
    suspend fun getReadme(@Path("owner") owner: String, @Path("repo") repo: String, @Query("ref") ref: String? = null): ContentDto

    @GET("repos/{owner}/{repo}/contents/{path}")
    suspend fun getContentsList(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("path", encoded = true) path: String = "",
        @Query("ref") ref: String? = null
    ): List<ContentDto>

    @GET("repos/{owner}/{repo}/contents/{path}")
    suspend fun getContentFile(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("path", encoded = true) path: String,
        @Query("ref") ref: String? = null
    ): ContentDto

    @GET("repos/{owner}/{repo}/git/blobs/{file_sha}")
    suspend fun getGitBlob(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("file_sha") sha: String
    ): GitBlobDto

    @GET("repos/{owner}/{repo}/git/ref/heads/{branch}")
    suspend fun getBranchRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("branch", encoded = true) branch: String
    ): GitRefDto

    @GET("repos/{owner}/{repo}/git/commits/{commit_sha}")
    suspend fun getGitCommit(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("commit_sha") commitSha: String
    ): GitCommitObjectDto

    @POST("repos/{owner}/{repo}/git/blobs")
    suspend fun createGitBlob(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateBlobRequest
    ): CreateBlobResponse

    @GET("repos/{owner}/{repo}/git/trees/{tree_sha}")
    suspend fun getGitTree(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("tree_sha") treeSha: String,
        @Query("recursive") recursive: Int = 1
    ): GitTreeResponseDto

    @POST("repos/{owner}/{repo}/git/trees")
    suspend fun createGitTree(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateTreeRequest
    ): CreateTreeResponse

    @POST("repos/{owner}/{repo}/git/commits")
    suspend fun createGitCommit(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateGitCommitRequest
    ): CreateGitCommitResponse

    @PATCH("repos/{owner}/{repo}/git/refs/heads/{branch}")
    suspend fun updateBranchRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("branch", encoded = true) branch: String,
        @Body body: UpdateRefRequest
    ): GitRefDto

    @POST("repos/{owner}/{repo}/git/refs")
    suspend fun createRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateRefRequest
    ): GitRefDto

    @DELETE("repos/{owner}/{repo}/git/refs/heads/{branch}")
    suspend fun deleteBranchRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("branch", encoded = true) branch: String
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/branches")
    suspend fun getBranches(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): List<BranchDto>

    @GET("repos/{owner}/{repo}/tags")
    suspend fun getTags(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 50): List<TagDto>

    @GET("repos/{owner}/{repo}/commits")
    suspend fun getCommits(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("sha") sha: String? = null,
        @Query("path") path: String? = null,
        @Query("author") author: String? = null,
        @Query("per_page") perPage: Int = 40
    ): List<CommitDto>

    @GET("repos/{owner}/{repo}/commits/{ref}")
    suspend fun getCommitDetail(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("ref") ref: String
    ): CommitDto

    @GET("repos/{owner}/{repo}/compare/{basehead}")
    suspend fun compareBranches(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("basehead", encoded = true) baseHead: String
    ): CompareResponseDto

    @Streaming
    @GET("repos/{owner}/{repo}/zipball/{ref}")
    suspend fun downloadZipball(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("ref", encoded = true) ref: String
    ): ResponseBody

    // --- Releases ---
    @GET("repos/{owner}/{repo}/releases")
    suspend fun getReleases(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 30): List<ReleaseDto>

    @POST("repos/{owner}/{repo}/releases")
    suspend fun createRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateReleaseRequest
    ): ReleaseDto

    @DELETE("repos/{owner}/{repo}/releases/{release_id}")
    suspend fun deleteRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("release_id") releaseId: Long
    ): Response<Unit>

    // --- Issues ---
    @GET("issues")
    suspend fun getMyAssignedIssues(
        @Query("filter") filter: String = "assigned",
        @Query("state") state: String = "open",
        @Query("per_page") perPage: Int = 30
    ): List<IssueDto>

    @GET("repos/{owner}/{repo}/issues")
    suspend fun getRepoIssues(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("state") state: String = "open",
        @Query("sort") sort: String = "updated",
        @Query("labels") labels: String? = null,
        @Query("per_page") perPage: Int = 40,
        @Query("page") page: Int = 1
    ): List<IssueDto>

    @GET("repos/{owner}/{repo}/issues/{issue_number}")
    suspend fun getIssue(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") number: Int
    ): IssueDto

    @POST("repos/{owner}/{repo}/issues")
    suspend fun createIssue(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateIssueRequest
    ): IssueDto

    @PATCH("repos/{owner}/{repo}/issues/{issue_number}")
    suspend fun updateIssue(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") number: Int,
        @Body body: UpdateIssueRequest
    ): IssueDto

    @PUT("repos/{owner}/{repo}/issues/{issue_number}/lock")
    suspend fun lockIssue(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") number: Int
    ): Response<Unit>

    @DELETE("repos/{owner}/{repo}/issues/{issue_number}/lock")
    suspend fun unlockIssue(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") number: Int
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/issues/{issue_number}/comments")
    suspend fun getIssueComments(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") number: Int,
        @Query("per_page") perPage: Int = 60
    ): List<CommentDto>

    @POST("repos/{owner}/{repo}/issues/{issue_number}/comments")
    suspend fun addIssueComment(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") number: Int,
        @Body body: CommentRequest
    ): CommentDto

    @PATCH("repos/{owner}/{repo}/issues/comments/{comment_id}")
    suspend fun updateIssueComment(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("comment_id") commentId: Long,
        @Body body: CommentRequest
    ): CommentDto

    @DELETE("repos/{owner}/{repo}/issues/comments/{comment_id}")
    suspend fun deleteIssueComment(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("comment_id") commentId: Long
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/issues/{issue_number}/timeline")
    suspend fun getIssueTimeline(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") number: Int
    ): List<TimelineEventDto>

    @POST("repos/{owner}/{repo}/issues/{issue_number}/reactions")
    suspend fun addIssueReaction(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") number: Int,
        @Body body: CreateReactionRequest
    ): Response<ResponseBody>

    @GET("repos/{owner}/{repo}/labels")
    suspend fun getLabels(@Path("owner") owner: String, @Path("repo") repo: String): List<LabelDto>

    @POST("repos/{owner}/{repo}/labels")
    suspend fun createLabel(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateLabelRequest
    ): LabelDto

    @DELETE("repos/{owner}/{repo}/labels/{name}")
    suspend fun deleteLabel(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("name") name: String
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/milestones")
    suspend fun getMilestones(@Path("owner") owner: String, @Path("repo") repo: String): List<MilestoneDto>

    @POST("repos/{owner}/{repo}/milestones")
    suspend fun createMilestone(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateMilestoneRequest
    ): MilestoneDto

    // --- Pull Requests ---
    @GET("repos/{owner}/{repo}/pulls")
    suspend fun getPullRequests(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("state") state: String = "open",
        @Query("per_page") perPage: Int = 40,
        @Query("page") page: Int = 1
    ): List<PullRequestDto>

    @GET("repos/{owner}/{repo}/pulls/{pull_number}")
    suspend fun getPullRequest(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") number: Int
    ): PullRequestDto

    @POST("repos/{owner}/{repo}/pulls")
    suspend fun createPullRequest(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreatePullRequest
    ): PullRequestDto

    @GET("repos/{owner}/{repo}/pulls/{pull_number}/files")
    suspend fun getPullRequestFiles(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") number: Int,
        @Query("per_page") perPage: Int = 100
    ): List<CommitFileDto>

    @GET("repos/{owner}/{repo}/pulls/{pull_number}/commits")
    suspend fun getPullRequestCommits(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") number: Int
    ): List<CommitDto>

    @GET("repos/{owner}/{repo}/pulls/{pull_number}/reviews")
    suspend fun getPullRequestReviews(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") number: Int
    ): List<PrReviewDto>

    @POST("repos/{owner}/{repo}/pulls/{pull_number}/reviews")
    suspend fun submitPullRequestReview(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") number: Int,
        @Body body: CreatePrReviewRequest
    ): PrReviewDto

    @GET("repos/{owner}/{repo}/pulls/{pull_number}/comments")
    suspend fun getPullRequestReviewComments(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") number: Int
    ): List<CommentDto>

    @POST("repos/{owner}/{repo}/pulls/{pull_number}/comments")
    suspend fun addPullRequestInlineComment(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") number: Int,
        @Body body: CreateInlineReviewCommentRequest
    ): CommentDto

    @PUT("repos/{owner}/{repo}/pulls/{pull_number}/merge")
    suspend fun mergePullRequest(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") number: Int,
        @Body body: MergePrRequest
    ): Response<ResponseBody>

    @PUT("repos/{owner}/{repo}/pulls/{pull_number}/update-branch")
    suspend fun updatePullRequestBranch(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") number: Int
    ): Response<ResponseBody>

    @GET("repos/{owner}/{repo}/commits/{ref}/check-runs")
    suspend fun getCheckRuns(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("ref") ref: String
    ): CheckRunsResponseDto

    // --- GitHub Actions ---
    @GET("repos/{owner}/{repo}/actions/workflows")
    suspend fun getWorkflows(@Path("owner") owner: String, @Path("repo") repo: String): WorkflowsResponseDto

    @PUT("repos/{owner}/{repo}/actions/workflows/{workflow_id}/enable")
    suspend fun enableWorkflow(@Path("owner") owner: String, @Path("repo") repo: String, @Path("workflow_id") workflowId: Long): Response<Unit>

    @PUT("repos/{owner}/{repo}/actions/workflows/{workflow_id}/disable")
    suspend fun disableWorkflow(@Path("owner") owner: String, @Path("repo") repo: String, @Path("workflow_id") workflowId: Long): Response<Unit>

    @POST("repos/{owner}/{repo}/actions/workflows/{workflow_id}/dispatches")
    suspend fun dispatchWorkflow(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("workflow_id") workflowId: Long,
        @Body body: WorkflowDispatchRequest
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/actions/runs")
    suspend fun getWorkflowRuns(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("status") status: String? = null,
        @Query("branch") branch: String? = null,
        @Query("per_page") perPage: Int = 30
    ): WorkflowRunsResponseDto

    @GET("repos/{owner}/{repo}/actions/runs/{run_id}")
    suspend fun getWorkflowRun(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("run_id") runId: Long
    ): WorkflowRunDto

    @GET("repos/{owner}/{repo}/actions/runs/{run_id}/jobs")
    suspend fun getWorkflowRunJobs(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("run_id") runId: Long
    ): WorkflowJobsResponseDto

    @GET("repos/{owner}/{repo}/actions/jobs/{job_id}/logs")
    suspend fun getJobLogs(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("job_id") jobId: Long
    ): Response<ResponseBody>

    @Streaming
    @GET("repos/{owner}/{repo}/actions/runs/{run_id}/logs")
    suspend fun downloadRunLogsZip(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("run_id") runId: Long
    ): ResponseBody

    @POST("repos/{owner}/{repo}/actions/runs/{run_id}/rerun")
    suspend fun rerunWorkflow(@Path("owner") owner: String, @Path("repo") repo: String, @Path("run_id") runId: Long): Response<Unit>

    @POST("repos/{owner}/{repo}/actions/runs/{run_id}/rerun-failed-jobs")
    suspend fun rerunFailedJobs(@Path("owner") owner: String, @Path("repo") repo: String, @Path("run_id") runId: Long): Response<Unit>

    @POST("repos/{owner}/{repo}/actions/runs/{run_id}/cancel")
    suspend fun cancelWorkflowRun(@Path("owner") owner: String, @Path("repo") repo: String, @Path("run_id") runId: Long): Response<Unit>

    @POST("repos/{owner}/{repo}/actions/runs/{run_id}/force-cancel")
    suspend fun forceCancelWorkflowRun(@Path("owner") owner: String, @Path("repo") repo: String, @Path("run_id") runId: Long): Response<Unit>

    @DELETE("repos/{owner}/{repo}/actions/runs/{run_id}")
    suspend fun deleteWorkflowRun(@Path("owner") owner: String, @Path("repo") repo: String, @Path("run_id") runId: Long): Response<Unit>

    @GET("repos/{owner}/{repo}/actions/runs/{run_id}/artifacts")
    suspend fun getRunArtifacts(@Path("owner") owner: String, @Path("repo") repo: String, @Path("run_id") runId: Long): ArtifactsResponseDto

    @Streaming
    @GET
    suspend fun downloadFileStreaming(@Url url: String): ResponseBody

    @DELETE("repos/{owner}/{repo}/actions/artifacts/{artifact_id}")
    suspend fun deleteArtifact(@Path("owner") owner: String, @Path("repo") repo: String, @Path("artifact_id") artifactId: Long): Response<Unit>

    @GET("repos/{owner}/{repo}/actions/secrets/public-key")
    suspend fun getRepoPublicKey(@Path("owner") owner: String, @Path("repo") repo: String): PublicKeyDto

    @GET("repos/{owner}/{repo}/actions/secrets")
    suspend fun getRepoSecrets(@Path("owner") owner: String, @Path("repo") repo: String): SecretsResponseDto

    @PUT("repos/{owner}/{repo}/actions/secrets/{secret_name}")
    suspend fun putRepoSecret(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("secret_name") name: String,
        @Body body: CreateSecretRequest
    ): Response<Unit>

    @DELETE("repos/{owner}/{repo}/actions/secrets/{secret_name}")
    suspend fun deleteRepoSecret(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("secret_name") name: String
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/actions/variables")
    suspend fun getRepoVariables(@Path("owner") owner: String, @Path("repo") repo: String): VariablesResponseDto

    @POST("repos/{owner}/{repo}/actions/variables")
    suspend fun createRepoVariable(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body body: CreateVariableRequest
    ): Response<Unit>

    @PATCH("repos/{owner}/{repo}/actions/variables/{name}")
    suspend fun updateRepoVariable(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("name") name: String,
        @Body body: CreateVariableRequest
    ): Response<Unit>

    @DELETE("repos/{owner}/{repo}/actions/variables/{name}")
    suspend fun deleteRepoVariable(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("name") name: String
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/actions/caches")
    suspend fun getActionCaches(@Path("owner") owner: String, @Path("repo") repo: String): ActionCachesResponseDto

    @DELETE("repos/{owner}/{repo}/actions/caches/{cache_id}")
    suspend fun deleteActionCache(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("cache_id") cacheId: Long
    ): Response<Unit>

    // --- Notifications ---
    @GET("notifications")
    suspend fun getNotifications(
        @Query("all") all: Boolean = false,
        @Query("participating") participating: Boolean = false,
        @Query("per_page") perPage: Int = 50
    ): List<NotificationDto>

    @PUT("notifications")
    suspend fun markAllNotificationsRead(): Response<Unit>

    @PATCH("notifications/threads/{thread_id}")
    suspend fun markNotificationRead(@Path("thread_id") threadId: String): Response<Unit>

    @DELETE("notifications/threads/{thread_id}")
    suspend fun markNotificationDone(@Path("thread_id") threadId: String): Response<Unit>

    @DELETE("notifications/threads/{thread_id}/subscription")
    suspend fun unsubscribeThread(@Path("thread_id") threadId: String): Response<Unit>

    // --- Search ---
    @GET("search/repositories")
    suspend fun searchRepositories(
        @Query("q") query: String,
        @Query("sort") sort: String? = null,
        @Query("order") order: String = "desc",
        @Query("per_page") perPage: Int = 30
    ): SearchReposResponse

    @GET("search/issues")
    suspend fun searchIssues(
        @Query("q") query: String,
        @Query("sort") sort: String? = null,
        @Query("per_page") perPage: Int = 30
    ): SearchIssuesResponse

    @GET("search/users")
    suspend fun searchUsers(@Query("q") query: String, @Query("per_page") perPage: Int = 30): SearchUsersResponse

    @GET("search/code")
    suspend fun searchCode(@Query("q") query: String, @Query("per_page") perPage: Int = 30): SearchCodeResponse

    @GET("search/commits")
    suspend fun searchCommits(@Query("q") query: String, @Query("per_page") perPage: Int = 30): SearchCommitsResponse

    // --- Gists ---
    @GET("gists")
    suspend fun getMyGists(@Query("per_page") perPage: Int = 30): List<GistDto>

    @GET("gists/starred")
    suspend fun getStarredGists(@Query("per_page") perPage: Int = 30): List<GistDto>

    @GET("gists/public")
    suspend fun getPublicGists(@Query("per_page") perPage: Int = 30): List<GistDto>

    @GET("users/{username}/gists")
    suspend fun getUserGists(@Path("username") username: String, @Query("per_page") perPage: Int = 30): List<GistDto>

    @GET("gists/{gist_id}")
    suspend fun getGist(@Path("gist_id") gistId: String): GistDto

    @POST("gists")
    suspend fun createGist(@Body body: CreateGistRequest): GistDto

    @PATCH("gists/{gist_id}")
    suspend fun updateGist(@Path("gist_id") gistId: String, @Body body: CreateGistRequest): GistDto

    @DELETE("gists/{gist_id}")
    suspend fun deleteGist(@Path("gist_id") gistId: String): Response<Unit>

    @PUT("gists/{gist_id}/star")
    suspend fun starGist(@Path("gist_id") gistId: String): Response<Unit>

    @DELETE("gists/{gist_id}/star")
    suspend fun unstarGist(@Path("gist_id") gistId: String): Response<Unit>

    @POST("gists/{gist_id}/forks")
    suspend fun forkGist(@Path("gist_id") gistId: String): GistDto

    @GET("gists/{gist_id}/comments")
    suspend fun getGistComments(@Path("gist_id") gistId: String): List<CommentDto>

    @POST("gists/{gist_id}/comments")
    suspend fun addGistComment(@Path("gist_id") gistId: String, @Body body: CommentRequest): CommentDto

    // --- GraphQL ---
    @POST("graphql")
    suspend fun graphql(@Body request: GraphQLRequest): GraphQLResponse
}

interface GitHubOAuthApi {
    @Headers("Accept: application/json")
    @FormUrlEncoded
    @POST("login/device/code")
    suspend fun requestDeviceCode(
        @Field("client_id") clientId: String,
        @Field("scope") scope: String = "repo workflow notifications read:user user:email gist delete_repo read:org project"
    ): DeviceCodeResponse

    @Headers("Accept: application/json")
    @FormUrlEncoded
    @POST("login/oauth/access_token")
    suspend fun pollAccessToken(
        @Field("client_id") clientId: String,
        @Field("device_code") deviceCode: String,
        @Field("grant_type") grantType: String = "urn:ietf:params:oauth:grant-type:device_code"
    ): OAuthTokenResponse
}
