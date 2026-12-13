package dev.sagor.gitx.data.repository

import dev.sagor.gitx.data.local.room.CachedNotificationEntity
import dev.sagor.gitx.data.local.room.CachedRepoEntity
import dev.sagor.gitx.data.remote.dto.*
import dev.sagor.gitx.domain.model.*

fun UserDto.toDomain() = GitUser(
    id = id,
    login = login,
    name = name.orEmpty().ifBlank { login },
    avatarUrl = avatarUrl,
    bio = bio.orEmpty(),
    company = company.orEmpty(),
    location = location.orEmpty(),
    blog = blog.orEmpty(),
    email = email.orEmpty(),
    twitterUsername = twitterUsername.orEmpty(),
    followers = followers,
    following = following,
    publicRepos = publicRepos,
    publicGists = publicGists,
    htmlUrl = htmlUrl,
    type = type
)

fun RepoDto.toDomain() = Repository(
    id = id,
    name = name,
    fullName = fullName,
    ownerLogin = owner.login,
    ownerAvatarUrl = owner.avatarUrl,
    description = description.orEmpty(),
    isPrivate = isPrivate,
    isFork = fork,
    isArchived = archived,
    isTemplate = isTemplate,
    language = language,
    stargazersCount = stargazersCount,
    forksCount = forksCount,
    watchersCount = watchersCount,
    openIssuesCount = openIssuesCount,
    defaultBranch = defaultBranch.ifBlank { "main" },
    topics = topics,
    licenseName = license?.spdxId ?: license?.name,
    homepage = homepage.orEmpty(),
    sizeKb = size,
    updatedAt = updatedAt,
    pushedAt = pushedAt.orEmpty(),
    htmlUrl = htmlUrl,
    cloneUrl = cloneUrl,
    sshUrl = sshUrl,
    hasIssues = hasIssues,
    hasWiki = hasWiki,
    hasProjects = hasProjects,
    hasDiscussions = hasDiscussions,
    allowSquashMerge = allowSquashMerge,
    allowMergeCommit = allowMergeCommit,
    allowRebaseMerge = allowRebaseMerge,
    isOwnerAdmin = permissions?.admin == true
)

fun RepoDto.toEntity(category: String) = CachedRepoEntity(
    id = id,
    fullName = fullName,
    name = name,
    ownerLogin = owner.login,
    ownerAvatarUrl = owner.avatarUrl,
    description = description.orEmpty(),
    isPrivate = isPrivate,
    isFork = fork,
    isArchived = archived,
    language = language,
    stargazersCount = stargazersCount,
    forksCount = forksCount,
    watchersCount = watchersCount,
    openIssuesCount = openIssuesCount,
    defaultBranch = defaultBranch.ifBlank { "main" },
    updatedAt = updatedAt,
    htmlUrl = htmlUrl,
    cloneUrl = cloneUrl,
    sshUrl = sshUrl,
    category = category
)

fun CachedRepoEntity.toDomain() = Repository(
    id = id,
    name = name,
    fullName = fullName,
    ownerLogin = ownerLogin,
    ownerAvatarUrl = ownerAvatarUrl,
    description = description,
    isPrivate = isPrivate,
    isFork = isFork,
    isArchived = isArchived,
    language = language,
    stargazersCount = stargazersCount,
    forksCount = forksCount,
    watchersCount = watchersCount,
    openIssuesCount = openIssuesCount,
    defaultBranch = defaultBranch,
    topics = emptyList(),
    licenseName = null,
    homepage = "",
    sizeKb = 0,
    updatedAt = updatedAt,
    pushedAt = updatedAt,
    htmlUrl = htmlUrl,
    cloneUrl = cloneUrl,
    sshUrl = sshUrl
)

fun ContentDto.toDomain() = RepoContent(
    name = name,
    path = path,
    sha = sha,
    size = size,
    type = type,
    downloadUrl = downloadUrl,
    htmlUrl = htmlUrl,
    contentBase64 = content
)

fun CommitDto.toDomain() = CommitItem(
    sha = sha,
    shortSha = sha.take(7),
    message = commit.message,
    authorName = commit.author.name,
    authorLogin = author?.login,
    authorAvatarUrl = author?.avatarUrl,
    date = commit.author.date,
    htmlUrl = htmlUrl
)

fun CommitFileDto.toDomain() = CommitFileChange(
    filename = filename,
    status = status,
    additions = additions,
    deletions = deletions,
    changes = changes,
    patch = patch,
    blobUrl = blobUrl
)

fun LabelDto.toDomain() = LabelItem(id, name, color, description.orEmpty())

fun MilestoneDto.toDomain() = MilestoneItem(id, number, title, description.orEmpty(), state, openIssues, closedIssues, dueOn)

fun ReactionRollupDto?.toList(): List<ReactionSummary> {
    if (this == null) return emptyList()
    return listOf(
        ReactionSummary("+1", plusOne),
        ReactionSummary("-1", minusOne),
        ReactionSummary("laugh", laugh),
        ReactionSummary("hooray", hooray),
        ReactionSummary("confused", confused),
        ReactionSummary("heart", heart),
        ReactionSummary("rocket", rocket),
        ReactionSummary("eyes", eyes)
    ).filter { it.count > 0 }
}

fun IssueDto.toDomain(): IssueItem {
    val repoName = repositoryUrl.substringAfter("/repos/", "")
    return IssueItem(
        id = id,
        number = number,
        title = title,
        body = body.orEmpty(),
        state = state,
        stateReason = stateReason,
        authorLogin = user.login,
        authorAvatarUrl = user.avatarUrl,
        labels = labels.map { it.toDomain() },
        assignees = assignees.map { it.toDomain() },
        milestone = milestone?.toDomain(),
        commentsCount = comments,
        createdAt = createdAt,
        updatedAt = updatedAt,
        htmlUrl = htmlUrl,
        isPullRequest = pullRequest != null,
        isLocked = locked,
        repoFullName = repoName,
        reactions = reactions.toList()
    )
}

fun CommentDto.toDomain() = IssueComment(
    id = id,
    body = body.orEmpty(),
    authorLogin = user.login,
    authorAvatarUrl = user.avatarUrl,
    createdAt = createdAt,
    updatedAt = updatedAt,
    path = path,
    line = line,
    reactions = reactions.toList()
)

fun PullRequestDto.toDomain() = PullRequestItem(
    id = id,
    number = number,
    title = title,
    body = body.orEmpty(),
    state = state,
    isDraft = draft,
    isMerged = merged,
    mergeableState = mergeableState.orEmpty(),
    authorLogin = user.login,
    authorAvatarUrl = user.avatarUrl,
    headRef = head.ref,
    headSha = head.sha,
    baseRef = base.ref,
    additions = additions,
    deletions = deletions,
    changedFiles = changedFiles,
    commitsCount = commits,
    commentsCount = comments,
    labels = labels.map { it.toDomain() },
    createdAt = createdAt,
    updatedAt = updatedAt,
    htmlUrl = htmlUrl
)

fun WorkflowRunDto.toDomain() = WorkflowRunItem(
    id = id,
    name = name.orEmpty().ifBlank { "Workflow #$runNumber" },
    runNumber = runNumber,
    event = event,
    status = status,
    conclusion = conclusion,
    headBranch = headBranch.orEmpty(),
    headSha = headSha,
    actorLogin = actor?.login.orEmpty(),
    actorAvatarUrl = actor?.avatarUrl.orEmpty(),
    createdAt = createdAt,
    updatedAt = updatedAt,
    htmlUrl = htmlUrl,
    workflowId = workflowId
)

fun WorkflowJobDto.toDomain() = WorkflowJobItem(
    id = id,
    name = name,
    status = status,
    conclusion = conclusion,
    startedAt = startedAt,
    completedAt = completedAt,
    steps = steps.map { WorkflowStepItem(it.number, it.name, it.status, it.conclusion, it.startedAt, it.completedAt) }
)

fun NotificationDto.toDomain() = NotificationItem(
    id = id,
    unread = unread,
    reason = reason,
    title = subject.title,
    subjectType = subject.type,
    subjectUrl = subject.url,
    repoFullName = repository.fullName,
    repoOwnerAvatar = repository.owner.avatarUrl,
    updatedAt = updatedAt
)

fun NotificationDto.toEntity() = CachedNotificationEntity(
    id = id,
    unread = unread,
    reason = reason,
    title = subject.title,
    subjectType = subject.type,
    subjectUrl = subject.url,
    repoFullName = repository.fullName,
    repoOwnerAvatar = repository.owner.avatarUrl,
    updatedAt = updatedAt
)

fun CachedNotificationEntity.toDomain() = NotificationItem(
    id = id,
    unread = unread,
    reason = reason,
    title = title,
    subjectType = subjectType,
    subjectUrl = subjectUrl,
    repoFullName = repoFullName,
    repoOwnerAvatar = repoOwnerAvatar,
    updatedAt = updatedAt
)

fun ReleaseDto.toDomain() = ReleaseItem(
    id = id,
    tagName = tagName,
    name = name.orEmpty().ifBlank { tagName },
    body = body.orEmpty(),
    isDraft = draft,
    isPrerelease = prerelease,
    authorLogin = author.login,
    authorAvatarUrl = author.avatarUrl,
    createdAt = createdAt,
    publishedAt = publishedAt,
    assets = assets.map { ReleaseAssetItem(it.id, it.name, it.size, it.downloadCount, it.browserDownloadUrl) },
    htmlUrl = htmlUrl
)

fun GistDto.toDomain() = GistItem(
    id = id,
    description = description.orEmpty(),
    isPublic = isPublic,
    ownerLogin = owner?.login ?: "anonymous",
    ownerAvatarUrl = owner?.avatarUrl.orEmpty(),
    commentsCount = comments,
    createdAt = createdAt,
    updatedAt = updatedAt,
    files = files.values.map { GistFileItem(it.filename, it.language, it.size, it.content.orEmpty(), it.rawUrl) },
    htmlUrl = htmlUrl
)
