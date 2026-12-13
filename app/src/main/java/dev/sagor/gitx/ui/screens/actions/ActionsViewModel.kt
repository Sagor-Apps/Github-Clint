package dev.sagor.gitx.ui.screens.actions

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.gitx.data.repository.GitHubOpsRepository
import dev.sagor.gitx.data.repository.GitHubRepository
import dev.sagor.gitx.data.repository.RepoEventBus
import dev.sagor.gitx.data.repository.RepoMutationEvent
import dev.sagor.gitx.data.repository.RunDetailBundle
import dev.sagor.gitx.domain.model.*
import dev.sagor.gitx.worker.WorkScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

data class WorkflowDispatchInputDef(
    val name: String,
    val description: String,
    val defaultValue: String,
    val type: String,
    val options: List<String>
)

class ActionsViewModel(
    private val opsRepository: GitHubOpsRepository,
    private val gitHubRepository: GitHubRepository,
    private val eventBus: RepoEventBus? = null
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _statusFilter = MutableStateFlow<String?>(null)
    val statusFilter: StateFlow<String?> = _statusFilter.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _globalRunsState = MutableStateFlow<UiState<List<WorkflowRunItem>>>(UiState.Loading)
    val globalRunsState: StateFlow<UiState<List<WorkflowRunItem>>> = _globalRunsState.asStateFlow()

    private val _workflowsState = MutableStateFlow<List<WorkflowItem>>(emptyList())
    val workflowsState: StateFlow<List<WorkflowItem>> = _workflowsState.asStateFlow()

    private val _repoRunsState = MutableStateFlow<UiState<List<WorkflowRunItem>>>(UiState.Loading)
    val repoRunsState: StateFlow<UiState<List<WorkflowRunItem>>> = _repoRunsState.asStateFlow()

    private val _cachesState = MutableStateFlow<List<ActionCacheItem>>(emptyList())
    val cachesState: StateFlow<List<ActionCacheItem>> = _cachesState.asStateFlow()

    private val _runDetailState = MutableStateFlow<UiState<RunDetailBundle>>(UiState.Loading)
    val runDetailState: StateFlow<UiState<RunDetailBundle>> = _runDetailState.asStateFlow()

    private val _jobLogsMap = MutableStateFlow<Map<Long, String>>(emptyMap())
    val jobLogsMap: StateFlow<Map<Long, String>> = _jobLogsMap.asStateFlow()

    private val _dispatchInputs = MutableStateFlow<List<WorkflowDispatchInputDef>>(emptyList())
    val dispatchInputs: StateFlow<List<WorkflowDispatchInputDef>> = _dispatchInputs.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _downloadProgress = MutableStateFlow<Float?>(null)
    val downloadProgress: StateFlow<Float?> = _downloadProgress.asStateFlow()

    private var globalLoaded = false
    private var loadedRepoKey: String? = null
    private var loadedRunKey: String? = null
    private var dirtyGlobal = false
    private var dirtyRepo = false
    private var dirtyRun = false
    private var observedRepo: String? = null
    private var eventJob: Job? = null

    init {
        viewModelScope.launch {
            eventBus?.events?.collect { ev ->
                if (ev is RepoMutationEvent.ActionsChanged) {
                    dirtyGlobal = true
                    if (observedRepo == ev.repoFullName) {
                        dirtyRepo = true
                        dirtyRun = true
                    }
                }
            }
        }
    }

    fun selectTab(tab: Int) { _selectedTab.value = tab }
    fun setStatusFilter(filter: String?) { _statusFilter.value = filter }

    fun loadGlobalRuns(forceRefresh: Boolean = false) {
        if (!forceRefresh && !dirtyGlobal && globalLoaded && _globalRunsState.value is UiState.Success) {
            return
        }
        viewModelScope.launch {
            val hasExisting = globalLoaded && _globalRunsState.value is UiState.Success
            if (forceRefresh || hasExisting) _isRefreshing.value = true else _globalRunsState.value = UiState.Loading
            opsRepository.getRecentActionsAcrossRepos(forceRefresh = forceRefresh || dirtyGlobal)
                .onSuccess {
                    globalLoaded = true
                    dirtyGlobal = false
                    _globalRunsState.value = UiState.Success(it)
                }
                .onFailure {
                    if (!hasExisting) {
                        _globalRunsState.value = UiState.Error(it.message ?: "Failed to load Actions")
                    }
                }
            _isRefreshing.value = false
        }
    }

    fun loadRepoActions(
        owner: String,
        repo: String,
        statusFilter: String? = _statusFilter.value,
        branchFilter: String? = null,
        forceRefresh: Boolean = false
    ) {
        observedRepo = "$owner/$repo"
        val key = "$owner/$repo:${statusFilter.orEmpty()}:${branchFilter.orEmpty()}"
        if (!forceRefresh && !dirtyRepo && loadedRepoKey == key && _repoRunsState.value is UiState.Success) {
            return
        }
        viewModelScope.launch {
            val hasExisting = loadedRepoKey == key && _repoRunsState.value is UiState.Success
            if (forceRefresh || hasExisting) _isRefreshing.value = true else _repoRunsState.value = UiState.Loading
            opsRepository.getWorkflows(owner, repo).onSuccess { _workflowsState.value = it }
            opsRepository.getActionCaches(owner, repo).onSuccess { _cachesState.value = it }
            opsRepository.getWorkflowRuns(owner, repo, statusFilter, branchFilter, forceRefresh = forceRefresh || dirtyRepo)
                .onSuccess {
                    loadedRepoKey = key
                    dirtyRepo = false
                    _repoRunsState.value = UiState.Success(it)
                }
                .onFailure {
                    if (!hasExisting) {
                        _repoRunsState.value = UiState.Error(it.message ?: "Failed to load workflow runs")
                    }
                }
            _isRefreshing.value = false
        }
    }

    fun toggleWorkflow(owner: String, repo: String, workflowId: Long, enable: Boolean) {
        viewModelScope.launch {
            opsRepository.toggleWorkflow(owner, repo, workflowId, enable)
            loadRepoActions(owner, repo, forceRefresh = true)
        }
    }

    fun loadDispatchInputsFromYaml(owner: String, repo: String, workflowPath: String) {
        viewModelScope.launch {
            _dispatchInputs.value = emptyList()
            gitHubRepository.getFileContent(owner, repo, workflowPath, "HEAD").onSuccess { file ->
                _dispatchInputs.value = parseWorkflowDispatchInputs(file.text)
            }
        }
    }

    fun triggerDispatch(context: Context, owner: String, repo: String, workflowId: Long, ref: String, inputs: Map<String, String>) {
        viewModelScope.launch {
            opsRepository.dispatchWorkflow(owner, repo, workflowId, ref, inputs)
                .onSuccess {
                    _statusMessage.value = "Workflow dispatched on $ref!"
                    loadRepoActions(owner, repo, forceRefresh = true)
                }
                .onFailure { _statusMessage.value = it.message ?: "Dispatch failed" }
        }
    }

    fun deleteCache(owner: String, repo: String, cacheId: Long) {
        viewModelScope.launch {
            opsRepository.deleteActionCache(owner, repo, cacheId)
            opsRepository.getActionCaches(owner, repo).onSuccess { _cachesState.value = it }
        }
    }

    fun loadRunDetail(owner: String, repo: String, runId: Long, forceRefresh: Boolean = false) {
        observedRepo = "$owner/$repo"
        val key = "$owner/$repo#$runId"
        if (!forceRefresh && !dirtyRun && loadedRunKey == key && _runDetailState.value is UiState.Success) {
            return
        }
        viewModelScope.launch {
            val hasExisting = loadedRunKey == key && _runDetailState.value is UiState.Success
            if (forceRefresh || hasExisting) _isRefreshing.value = true else _runDetailState.value = UiState.Loading
            opsRepository.getRunDetail(owner, repo, runId)
                .onSuccess {
                    loadedRunKey = key
                    dirtyRun = false
                    _runDetailState.value = UiState.Success(it)
                }
                .onFailure {
                    if (!hasExisting) {
                        _runDetailState.value = UiState.Error(it.message ?: "Failed to load run")
                    }
                }
            _isRefreshing.value = false
        }
    }

    fun loadJobLogs(owner: String, repo: String, jobId: Long) {
        viewModelScope.launch {
            opsRepository.getJobLogs(owner, repo, jobId).onSuccess { logs ->
                _jobLogsMap.value = _jobLogsMap.value + (jobId to logs)
            }
        }
    }

    fun rerun(owner: String, repo: String, runId: Long, failedOnly: Boolean) {
        viewModelScope.launch {
            opsRepository.rerunRun(owner, repo, runId, failedOnly).onSuccess {
                _statusMessage.value = "Re-run queued"
                loadRunDetail(owner, repo, runId, forceRefresh = true)
            }
        }
    }

    fun cancel(owner: String, repo: String, runId: Long, force: Boolean = false) {
        viewModelScope.launch {
            opsRepository.cancelRun(owner, repo, runId, force).onSuccess {
                _statusMessage.value = "Cancel requested"
                loadRunDetail(owner, repo, runId, forceRefresh = true)
            }
        }
    }

    fun deleteRun(owner: String, repo: String, runId: Long, onDeleted: () -> Unit) {
        viewModelScope.launch {
            opsRepository.deleteRun(owner, repo, runId).onSuccess { onDeleted() }
        }
    }

    fun startRunMonitor(context: Context, owner: String, repo: String, runId: Long) {
        WorkScheduler.monitorActionRun(context, owner, repo, runId)
        _statusMessage.value = "Monitoring run #$runId in background — you'll get a notification when finished."
    }

    fun downloadAndUnzipArtifact(context: Context, artifact: ArtifactItem) {
        viewModelScope.launch {
            _downloadProgress.value = 0.05f
            opsRepository.downloadStreaming(artifact.archiveDownloadUrl)
                .onSuccess { body ->
                    val resultMsg = withContext(Dispatchers.IO) {
                        val baseDir = File(context.filesDir, "artifacts/${artifact.id}").apply { mkdirs() }
                        val zipFile = File(baseDir, "${artifact.name}.zip")
                        val total = body.contentLength().coerceAtLeast(1L)
                        var copied = 0L
                        body.byteStream().use { input ->
                            FileOutputStream(zipFile).use { output ->
                                val buf = ByteArray(8192)
                                while (true) {
                                    val read = input.read(buf)
                                    if (read <= 0) break
                                    output.write(buf, 0, read)
                                    copied += read
                                    _downloadProgress.value = (copied.toFloat() / total.toFloat()).coerceIn(0.05f, 0.9f)
                                }
                            }
                        }
                        val extractedApks = mutableListOf<File>()
                        ZipInputStream(zipFile.inputStream()).use { zis ->
                            while (true) {
                                val entry = zis.nextEntry ?: break
                                if (!entry.isDirectory) {
                                    val safeName = File(entry.name).name
                                    val outFile = File(baseDir, safeName)
                                    FileOutputStream(outFile).use { zos -> zis.copyTo(zos) }
                                    if (safeName.endsWith(".apk", ignoreCase = true)) {
                                        extractedApks.add(outFile)
                                    }
                                }
                                zis.closeEntry()
                            }
                        }
                        _downloadProgress.value = null
                        if (extractedApks.isNotEmpty()) {
                            extractedApks.first()
                        } else {
                            zipFile
                        }
                    }
                    if (resultMsg.name.endsWith(".apk", ignoreCase = true)) {
                        installApk(context, resultMsg)
                    } else {
                        _statusMessage.value = "Downloaded & extracted to ${resultMsg.parentFile?.name}"
                    }
                }
                .onFailure {
                    _downloadProgress.value = null
                    _statusMessage.value = "Download failed: ${it.message}"
                }
        }
    }

    private fun installApk(context: Context, apkFile: File) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                _statusMessage.value = "Allow install unknown apps, then tap artifact again."
                return
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        }.onFailure {
            _statusMessage.value = it.message ?: "Unable to launch package installer"
        }
    }

    private fun parseWorkflowDispatchInputs(yaml: String): List<WorkflowDispatchInputDef> {
        val lines = yaml.lines()
        val inputs = mutableListOf<WorkflowDispatchInputDef>()
        var inInputs = false
        var currentName: String? = null
        var desc = ""
        var defVal = ""
        var type = "string"
        var options = listOf<String>()

        fun flush() {
            currentName?.let {
                inputs.add(WorkflowDispatchInputDef(it, desc, defVal, type, options))
            }
            currentName = null; desc = ""; defVal = ""; type = "string"; options = emptyList()
        }

        for (line in lines) {
            val t = line.trim()
            if (t.startsWith("inputs:")) {
                inInputs = true
                continue
            }
            if (inInputs) {
                if (t.isNotEmpty() && !line.startsWith(" ") && !line.startsWith("\t")) {
                    flush()
                    break
                }
                if (line.startsWith("      ") && t.endsWith(":") && !t.startsWith("options:") && !line.startsWith("-")) {
                    flush()
                    currentName = t.removeSuffix(":")
                } else if (t.startsWith("description:")) {
                    desc = t.removePrefix("description:").trim().trim('"', '\'')
                } else if (t.startsWith("default:")) {
                    defVal = t.removePrefix("default:").trim().trim('"', '\'')
                } else if (t.startsWith("type:")) {
                    type = t.removePrefix("type:").trim().trim('"', '\'')
                } else if (t.startsWith("- ") && currentName != null) {
                    options = options + t.removePrefix("- ").trim().trim('"', '\'')
                }
            }
        }
        flush()
        return inputs
    }
}
