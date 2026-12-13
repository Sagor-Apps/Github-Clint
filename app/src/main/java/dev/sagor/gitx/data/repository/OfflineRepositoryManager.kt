package dev.sagor.gitx.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Base64
import dev.sagor.gitx.data.local.room.OfflineFileEntity
import dev.sagor.gitx.data.local.room.OfflineRepoDao
import dev.sagor.gitx.data.local.room.OfflineRepoEntity
import dev.sagor.gitx.data.remote.api.GitHubRestApi
import dev.sagor.gitx.data.remote.dto.CreateBlobRequest
import dev.sagor.gitx.data.remote.dto.CreateGitCommitRequest
import dev.sagor.gitx.data.remote.dto.CreateTreeRequest
import dev.sagor.gitx.data.remote.dto.TreeItemRequest
import dev.sagor.gitx.data.remote.dto.UpdateRefRequest
import dev.sagor.gitx.domain.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

class OfflineRepositoryManager(
    private val context: Context,
    private val api: GitHubRestApi,
    private val dao: OfflineRepoDao,
    private val json: Json,
    private val eventBus: RepoEventBus,
    private val swrCache: SwrCacheHelper
) {
    private val _syncState = MutableStateFlow<OfflineSyncState?>(null)
    val syncState: StateFlow<OfflineSyncState?> = _syncState.asStateFlow()

    private val offlineRootDir: File
        get() = File(context.filesDir, "offline_repos").apply { mkdirs() }

    private fun repoDir(owner: String, name: String): File =
        File(offlineRootDir, "${owner}__${name}").apply { mkdirs() }

    private fun fileKey(repoFullName: String, branch: String, path: String): String =
        "$repoFullName@$branch:$path"

    fun observeAllOfflineRepos(): Flow<List<OfflineRepoEntity>> = dao.observeAllRepos()

    fun observeOfflineRepo(owner: String, name: String): Flow<OfflineRepoEntity?> =
        dao.observeRepo("$owner/$name")

    fun observePendingFiles(owner: String, name: String): Flow<List<OfflineFileEntity>> =
        dao.observePendingFiles("$owner/$name")

    suspend fun getOfflineRepo(owner: String, name: String): OfflineRepoEntity? =
        dao.getRepo("$owner/$name")

    fun isNetworkAvailable(): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    suspend fun downloadRepoOffline(
        owner: String,
        name: String,
        branch: String
    ): Result<OfflineRepoEntity> = withContext(Dispatchers.IO) {
        val fullName = "$owner/$name"
        runCatching {
            val repoDto = api.getRepo(owner, name)
            val domainRepo = repoDto.toDomain()
            val refDto = api.getBranchRef(owner, name, branch)
            val commitSha = refDto.obj.sha
            val commitObj = api.getGitCommit(owner, name, commitSha)
            val treeSha = commitObj.tree.sha
            val treeResp = api.getGitTree(owner, name, treeSha, recursive = 1)

            // Filter blobs up to 1.5 MB per file and cap at 350 files for mobile safety
            val blobEntries = treeResp.tree
                .filter { it.type == "blob" && it.size <= 1_500_000L }
                .take(350)

            val total = blobEntries.size
            val doneCounter = AtomicInteger(0)
            _syncState.value = OfflineSyncState(fullName, 0, total, "Fetching repository tree...")

            val targetDir = repoDir(owner, name)
            targetDir.deleteRecursively()
            targetDir.mkdirs()

            val downloadedEntities = mutableListOf<OfflineFileEntity>()
            // Preserve any existing local edits if re-syncing
            val existingPending = dao.getPendingFiles(fullName).associateBy { it.path }

            val chunks = blobEntries.chunked(6)
            for (chunk in chunks) {
                val batchResults = coroutineScope {
                    chunk.map { entry ->
                        async {
                            runCatching {
                                val blob = api.getGitBlob(owner, name, entry.sha)
                                val rawBytes = Base64.decode(
                                    blob.content.replace("\n", ""),
                                    Base64.DEFAULT
                                )
                                val isBinary = isLikelyBinary(entry.path, rawBytes)
                                val text = if (isBinary) "" else String(rawBytes, Charsets.UTF_8)

                                // Mirror to app-private file storage
                                val localFile = File(targetDir, entry.path)
                                localFile.parentFile?.mkdirs()
                                localFile.writeBytes(rawBytes)

                                val done = doneCounter.incrementAndGet()
                                _syncState.value = OfflineSyncState(fullName, done, total, entry.path)

                                val prevPending = existingPending[entry.path]
                                if (prevPending != null && (prevPending.isModified || prevPending.isDeleted)) {
                                    // Keep local user edits on top
                                    prevPending.copy(sha = entry.sha, baseContent = text)
                                } else {
                                    OfflineFileEntity(
                                        key = fileKey(fullName, branch, entry.path),
                                        repoFullName = fullName,
                                        branch = branch,
                                        path = entry.path,
                                        sha = entry.sha,
                                        sizeBytes = entry.size.coerceAtLeast(rawBytes.size.toLong()),
                                        isBinary = isBinary,
                                        baseContent = text,
                                        localContent = text
                                    )
                                }
                            }.getOrNull()
                        }
                    }.awaitAll()
                }.filterNotNull()
                downloadedEntities.addAll(batchResults)
            }

            // Retain any newly created offline files that don't exist remotely yet
            val remotePaths = downloadedEntities.map { it.path }.toSet()
            val localOnlyNew = existingPending.values.filter { it.isNew && it.path !in remotePaths }

            dao.deleteFilesForRepo(fullName)
            val allFiles = downloadedEntities + localOnlyNew
            dao.insertFiles(allFiles)

            val totalBytes = allFiles.sumOf { it.sizeBytes }
            val pendingCount = allFiles.count { it.isNew || it.isModified || it.isDeleted }
            val repoEntity = OfflineRepoEntity(
                repoFullName = fullName,
                owner = owner,
                name = name,
                branch = branch,
                baseCommitSha = commitSha,
                baseTreeSha = treeSha,
                sizeBytes = totalBytes,
                fileCount = allFiles.size,
                syncedAtMillis = System.currentTimeMillis(),
                pendingCount = pendingCount,
                repoJson = json.encodeToString(domainRepo)
            )
            dao.upsertRepo(repoEntity)
            _syncState.value = null
            eventBus.emit(RepoMutationEvent.RepoUpdated(fullName))
            repoEntity
        }.onFailure {
            _syncState.value = null
        }
    }

    suspend fun removeOfflineRepo(owner: String, name: String) = withContext(Dispatchers.IO) {
        val fullName = "$owner/$name"
        dao.deleteFilesForRepo(fullName)
        dao.deleteRepo(fullName)
        repoDir(owner, name).deleteRecursively()
        eventBus.emit(RepoMutationEvent.RepoUpdated(fullName))
    }

    suspend fun getOfflineRepoDetail(owner: String, name: String): RepoDetailBundle? =
        withContext(Dispatchers.IO) {
            val fullName = "$owner/$name"
            val offlineRepo = dao.getRepo(fullName) ?: return@withContext null
            val domainRepo = runCatching { json.decodeFromString<Repository>(offlineRepo.repoJson) }
                .getOrElse {
                    Repository(
                        id = fullName.hashCode().toLong(),
                        name = name,
                        fullName = fullName,
                        ownerLogin = owner,
                        ownerAvatarUrl = "",
                        description = "Available offline",
                        isPrivate = false,
                        isFork = false,
                        isArchived = false,
                        language = null,
                        stargazersCount = 0,
                        forksCount = 0,
                        watchersCount = 0,
                        openIssuesCount = 0,
                        defaultBranch = offlineRepo.branch,
                        topics = emptyList(),
                        licenseName = null,
                        homepage = "",
                        sizeKb = offlineRepo.sizeBytes / 1024L,
                        updatedAt = "",
                        pushedAt = "",
                        htmlUrl = "https://github.com/$fullName",
                        cloneUrl = "https://github.com/$fullName.git",
                        sshUrl = "git@github.com:$fullName.git"
                    )
                }
            val files = dao.getActiveFiles(fullName, offlineRepo.branch)
            val readmeFile = files.firstOrNull {
                it.path.equals("README.md", ignoreCase = true) ||
                    it.path.equals("readme.txt", ignoreCase = true)
            }
            RepoDetailBundle(
                repo = domainRepo,
                isStarred = false,
                isWatched = false,
                languages = emptyMap(),
                readme = readmeFile?.localContent,
                branches = listOf(RepoBranch(offlineRepo.branch, offlineRepo.baseCommitSha, false))
            )
        }

    suspend fun getOfflineDirectory(
        owner: String,
        name: String,
        branch: String,
        path: String
    ): List<RepoContent>? = withContext(Dispatchers.IO) {
        val fullName = "$owner/$name"
        val offlineRepo = dao.getRepo(fullName) ?: return@withContext null
        val targetBranch = branch.ifBlank { offlineRepo.branch }
        val files = dao.getActiveFiles(fullName, targetBranch)
        if (files.isEmpty() && targetBranch != offlineRepo.branch) return@withContext null

        val prefix = path.trim('/').let { if (it.isEmpty()) "" else "$it/" }
        val seenDirs = linkedSetOf<String>()
        val result = mutableListOf<RepoContent>()

        for (file in files) {
            if (!file.path.startsWith(prefix)) continue
            val remainder = file.path.removePrefix(prefix)
            if (remainder.isEmpty()) continue
            val slashIdx = remainder.indexOf('/')
            if (slashIdx >= 0) {
                val dirName = remainder.substring(0, slashIdx)
                if (seenDirs.add(dirName)) {
                    val dirPath = prefix + dirName
                    val hasPendingInside = files.any {
                        it.path.startsWith("$dirPath/") && (it.isModified || it.isNew)
                    }
                    result.add(
                        RepoContent(
                            name = dirName,
                            path = dirPath,
                            sha = "",
                            size = 0,
                            type = "dir",
                            downloadUrl = null,
                            htmlUrl = null,
                            isLocallyModified = hasPendingInside
                        )
                    )
                }
            } else {
                result.add(
                    RepoContent(
                        name = remainder,
                        path = file.path,
                        sha = file.sha,
                        size = file.localContent.length.toLong().coerceAtLeast(file.sizeBytes),
                        type = "file",
                        downloadUrl = null,
                        htmlUrl = null,
                        isLocallyModified = file.isModified,
                        isLocallyCreated = file.isNew
                    )
                )
            }
        }
        result.sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
    }

    suspend fun getOfflineFile(
        owner: String,
        name: String,
        branch: String,
        path: String
    ): FileViewData? = withContext(Dispatchers.IO) {
        val fullName = "$owner/$name"
        val offlineRepo = dao.getRepo(fullName) ?: return@withContext null
        val targetBranch = branch.ifBlank { offlineRepo.branch }
        val file = dao.getFile(fileKey(fullName, targetBranch, path))
            ?: dao.getFile(fileKey(fullName, offlineRepo.branch, path))
            ?: return@withContext null
        if (file.isDeleted) return@withContext null

        val text = if (!file.isBinary && file.localContent.isEmpty()) {
            val mirrored = File(repoDir(owner, name), path)
            if (mirrored.exists()) mirrored.readText(Charsets.UTF_8) else file.localContent
        } else {
            file.localContent
        }

        FileViewData(
            contentMeta = RepoContent(
                name = path.substringAfterLast('/'),
                path = path,
                sha = file.sha,
                size = text.length.toLong().coerceAtLeast(file.sizeBytes),
                type = "file",
                downloadUrl = null,
                htmlUrl = null,
                isLocallyModified = file.isModified,
                isLocallyCreated = file.isNew
            ),
            text = text,
            fromCache = true
        )
    }

    suspend fun saveLocalEdit(
        owner: String,
        name: String,
        branch: String,
        path: String,
        newContent: String,
        isNew: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val fullName = "$owner/$name"
            val offlineRepo = dao.getRepo(fullName)
                ?: throw IllegalStateException("Repository is not downloaded for offline use")
            val targetBranch = branch.ifBlank { offlineRepo.branch }
            val key = fileKey(fullName, targetBranch, path)
            val existing = dao.getFile(key)

            val localFile = File(repoDir(owner, name), path)
            localFile.parentFile?.mkdirs()
            localFile.writeText(newContent, Charsets.UTF_8)

            val nextEntity = if (existing != null) {
                val modified = !existing.isNew && newContent != existing.baseContent
                existing.copy(
                    localContent = newContent,
                    sizeBytes = newContent.toByteArray(Charsets.UTF_8).size.toLong(),
                    isModified = modified,
                    isDeleted = false,
                    updatedAtMillis = System.currentTimeMillis()
                )
            } else {
                OfflineFileEntity(
                    key = key,
                    repoFullName = fullName,
                    branch = targetBranch,
                    path = path,
                    sha = "",
                    sizeBytes = newContent.toByteArray(Charsets.UTF_8).size.toLong(),
                    isBinary = false,
                    baseContent = "",
                    localContent = newContent,
                    isNew = isNew || true,
                    isModified = false,
                    isDeleted = false
                )
            }
            dao.upsertFile(nextEntity)
            refreshPendingCount(fullName)
            swrCache.invalidatePrefix("contents:$fullName")
            eventBus.emit(RepoMutationEvent.CodeChanged(fullName, targetBranch))
        }
    }

    suspend fun deleteLocalFile(
        owner: String,
        name: String,
        branch: String,
        path: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val fullName = "$owner/$name"
            val offlineRepo = dao.getRepo(fullName)
                ?: throw IllegalStateException("Repository is not downloaded for offline use")
            val targetBranch = branch.ifBlank { offlineRepo.branch }
            val key = fileKey(fullName, targetBranch, path)
            val existing = dao.getFile(key) ?: return@runCatching

            File(repoDir(owner, name), path).delete()

            if (existing.isNew) {
                dao.deleteFileByKey(key)
            } else {
                dao.upsertFile(
                    existing.copy(
                        isDeleted = true,
                        isModified = false,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            }
            refreshPendingCount(fullName)
            swrCache.invalidatePrefix("contents:$fullName")
            eventBus.emit(RepoMutationEvent.CodeChanged(fullName, targetBranch))
        }
    }

    suspend fun revertLocalChange(owner: String, name: String, key: String) = withContext(Dispatchers.IO) {
        val fullName = "$owner/$name"
        val file = dao.getFile(key) ?: return@withContext
        val localFile = File(repoDir(owner, name), file.path)
        if (file.isNew) {
            localFile.delete()
            dao.deleteFileByKey(key)
        } else {
            localFile.parentFile?.mkdirs()
            localFile.writeText(file.baseContent, Charsets.UTF_8)
            dao.upsertFile(
                file.copy(
                    localContent = file.baseContent,
                    isModified = false,
                    isDeleted = false,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
        refreshPendingCount(fullName)
        eventBus.emit(RepoMutationEvent.CodeChanged(fullName, file.branch))
    }

    suspend fun getPendingDiffs(owner: String, name: String): List<OfflineDiffSummary> =
        withContext(Dispatchers.IO) {
            val pending = dao.getPendingFiles("$owner/$name")
            pending.map { file ->
                val type = when {
                    file.isDeleted -> OfflineChangeType.DELETED
                    file.isNew -> OfflineChangeType.ADDED
                    else -> OfflineChangeType.MODIFIED
                }
                buildLineDiffSummary(file.path, type, file.baseContent, file.localContent)
            }
        }

    suspend fun checkRemoteAhead(owner: String, name: String): Result<RemoteConflictStatus> =
        withContext(Dispatchers.IO) {
            runCatching {
                val repoEntity = dao.getRepo("$owner/$name")
                    ?: throw IllegalStateException("Offline repository not found")
                val remoteRef = api.getBranchRef(owner, name, repoEntity.branch)
                val remoteSha = remoteRef.obj.sha
                if (remoteSha.isNotBlank() && remoteSha != repoEntity.baseCommitSha) {
                    RemoteConflictStatus.RemoteAhead(repoEntity.baseCommitSha, remoteSha)
                } else {
                    RemoteConflictStatus.UpToDate
                }
            }
        }

    suspend fun pushPendingChanges(
        owner: String,
        name: String,
        commitMessage: String,
        forceOverwrite: Boolean = false
    ): Result<OfflinePushResult> = withContext(Dispatchers.IO) {
        runCatching {
            val fullName = "$owner/$name"
            val repoEntity = dao.getRepo(fullName)
                ?: throw IllegalStateException("Offline repository not found")
            val pending = dao.getPendingFiles(fullName)
            if (pending.isEmpty()) return@runCatching OfflinePushResult.NothingToPush

            val branch = repoEntity.branch
            val remoteRef = api.getBranchRef(owner, name, branch)
            val remoteHeadSha = remoteRef.obj.sha
            if (!forceOverwrite && remoteHeadSha != repoEntity.baseCommitSha) {
                return@runCatching OfflinePushResult.Conflict(
                    localBaseSha = repoEntity.baseCommitSha,
                    remoteHeadSha = remoteHeadSha
                )
            }

            val targetCommit = api.getGitCommit(owner, name, remoteHeadSha)
            val targetTreeSha = targetCommit.tree.sha

            val treeItems = pending.map { file ->
                if (file.isDeleted) {
                    TreeItemRequest(path = file.path, sha = null)
                } else {
                    val bytes = file.localContent.toByteArray(Charsets.UTF_8)
                    val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    val blobSha = api.createGitBlob(owner, name, CreateBlobRequest(encoded, "base64")).sha
                    TreeItemRequest(path = file.path, sha = blobSha)
                }
            }

            val newTreeSha = api.createGitTree(owner, name, CreateTreeRequest(targetTreeSha, treeItems)).sha
            val newCommitSha = api.createGitCommit(
                owner,
                name,
                CreateGitCommitRequest(
                    message = commitMessage.ifBlank { "Push offline changes (${pending.size} file${if (pending.size == 1) "" else "s"})" },
                    tree = newTreeSha,
                    parents = listOf(remoteHeadSha)
                )
            ).sha

            api.updateBranchRef(owner, name, branch, UpdateRefRequest(sha = newCommitSha, force = forceOverwrite))

            // Mark all pushed changes clean locally
            pending.forEach { file ->
                if (file.isDeleted) {
                    dao.deleteFileByKey(file.key)
                } else {
                    dao.upsertFile(
                        file.copy(
                            baseContent = file.localContent,
                            isNew = false,
                            isModified = false,
                            isDeleted = false,
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    )
                }
            }

            val activeFiles = dao.getActiveFiles(fullName, branch)
            dao.upsertRepo(
                repoEntity.copy(
                    baseCommitSha = newCommitSha,
                    baseTreeSha = newTreeSha,
                    fileCount = activeFiles.size,
                    sizeBytes = activeFiles.sumOf { it.sizeBytes },
                    pendingCount = 0,
                    syncedAtMillis = System.currentTimeMillis()
                )
            )
            swrCache.invalidatePrefix("contents:$fullName")
            eventBus.emit(RepoMutationEvent.CodeChanged(fullName, branch))
            eventBus.emit(RepoMutationEvent.RepoUpdated(fullName))
            OfflinePushResult.Success(newCommitSha, pending.size)
        }
    }

    private suspend fun refreshPendingCount(fullName: String) {
        val count = dao.countPendingFiles(fullName)
        dao.updatePendingCount(fullName, count)
    }

    private fun isLikelyBinary(path: String, bytes: ByteArray): Boolean {
        val ext = path.substringAfterLast('.', "").lowercase()
        val binaryExts = setOf(
            "png", "jpg", "jpeg", "gif", "webp", "ico", "bmp", "pdf", "zip", "jar",
            "apk", "aab", "so", "dex", "class", "woff", "woff2", "ttf", "otf", "mp3",
            "mp4", "wav", "ogg", "keystore", "jks", "exe", "bin"
        )
        if (ext in binaryExts) return true
        val sample = bytes.take(512)
        return sample.any { it == 0.toByte() }
    }

    companion object {
        fun buildLineDiffSummary(
            path: String,
            changeType: OfflineChangeType,
            baseContent: String,
            localContent: String
        ): OfflineDiffSummary {
            val oldLines = if (changeType == OfflineChangeType.ADDED || baseContent.isEmpty()) emptyList() else baseContent.lines()
            val newLines = if (changeType == OfflineChangeType.DELETED) emptyList() else localContent.lines()

            val oldSet = oldLines.toMutableList()
            val addedLines = mutableListOf<String>()
            val removedLines = mutableListOf<String>()

            if (changeType == OfflineChangeType.ADDED) {
                addedLines.addAll(newLines)
            } else if (changeType == OfflineChangeType.DELETED) {
                removedLines.addAll(oldLines)
            } else {
                // Simple readable line diff
                val maxLen = maxOf(oldLines.size, newLines.size)
                val preview = StringBuilder()
                var adds = 0
                var dels = 0
                var i = 0
                var j = 0
                while (i < oldLines.size || j < newLines.size) {
                    val o = oldLines.getOrNull(i)
                    val n = newLines.getOrNull(j)
                    when {
                        o == n -> {
                            i++; j++
                        }
                        n != null && o != null && j + 1 < newLines.size && newLines[j + 1] == o -> {
                            adds++
                            if (preview.length < 1800) preview.append("+ ").append(n).append('\n')
                            j++
                        }
                        o != null && n != null && i + 1 < oldLines.size && oldLines[i + 1] == n -> {
                            dels++
                            if (preview.length < 1800) preview.append("- ").append(o).append('\n')
                            i++
                        }
                        else -> {
                            if (o != null) {
                                dels++
                                if (preview.length < 1800) preview.append("- ").append(o).append('\n')
                                i++
                            }
                            if (n != null) {
                                adds++
                                if (preview.length < 1800) preview.append("+ ").append(n).append('\n')
                                j++
                            }
                        }
                    }
                    if (i + j > maxLen * 2 + 10) break
                }
                return OfflineDiffSummary(
                    path = path,
                    changeType = changeType,
                    additions = adds,
                    deletions = dels,
                    diffPreview = preview.toString().trimEnd()
                )
            }

            val previewStr = buildString {
                removedLines.take(25).forEach { append("- ").append(it).append('\n') }
                addedLines.take(25).forEach { append("+ ").append(it).append('\n') }
                if (removedLines.size > 25 || addedLines.size > 25) append("... (truncated)")
            }.trimEnd()

            return OfflineDiffSummary(
                path = path,
                changeType = changeType,
                additions = addedLines.size,
                deletions = removedLines.size,
                diffPreview = previewStr
            )
        }
    }
}
