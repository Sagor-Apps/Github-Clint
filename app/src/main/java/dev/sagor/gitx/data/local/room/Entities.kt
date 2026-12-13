package dev.sagor.gitx.data.local.room

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_repos")
data class CachedRepoEntity(
    @PrimaryKey val id: Long,
    val fullName: String,
    val name: String,
    val ownerLogin: String,
    val ownerAvatarUrl: String,
    val description: String,
    val isPrivate: Boolean,
    val isFork: Boolean,
    val isArchived: Boolean,
    val language: String?,
    val stargazersCount: Int,
    val forksCount: Int,
    val watchersCount: Int,
    val openIssuesCount: Int,
    val defaultBranch: String,
    val updatedAt: String,
    val htmlUrl: String,
    val cloneUrl: String,
    val sshUrl: String,
    val category: String, // "mine", "starred", "watching"
    val cachedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_files")
data class CachedFileEntity(
    @PrimaryKey val key: String, // "owner/repo@branch:path"
    val content: String,
    val sha: String,
    val cachedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_notifications")
data class CachedNotificationEntity(
    @PrimaryKey val id: String,
    val unread: Boolean,
    val reason: String,
    val title: String,
    val subjectType: String,
    val subjectUrl: String?,
    val repoFullName: String,
    val repoOwnerAvatar: String,
    val updatedAt: String
)

@Entity(tableName = "pending_actions")
data class PendingActionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actionType: String, // "STAR_REPO", "UNSTAR_REPO", "ISSUE_COMMENT", "MARK_NOTIF_READ"
    val targetOwner: String,
    val targetRepo: String,
    val targetNumber: Int = 0,
    val targetId: String = "",
    val payload: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "starred_lists")
data class StarredListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val repoFullNamesCsv: String
)

@Entity(tableName = "api_cache")
data class ApiCacheEntity(
    @PrimaryKey val cacheKey: String,
    val category: String,
    val payloadJson: String,
    val cachedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "offline_repos")
data class OfflineRepoEntity(
    @PrimaryKey val repoFullName: String,
    val owner: String,
    val name: String,
    val branch: String,
    val baseCommitSha: String,
    val baseTreeSha: String,
    val sizeBytes: Long,
    val fileCount: Int,
    val syncedAtMillis: Long,
    val pendingCount: Int = 0,
    val repoJson: String = ""
)

@Entity(tableName = "offline_files")
data class OfflineFileEntity(
    @PrimaryKey val key: String, // "owner/repo@branch:path"
    val repoFullName: String,
    val branch: String,
    val path: String,
    val sha: String,
    val sizeBytes: Long,
    val isBinary: Boolean,
    val baseContent: String,
    val localContent: String,
    val isNew: Boolean = false,
    val isModified: Boolean = false,
    val isDeleted: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
