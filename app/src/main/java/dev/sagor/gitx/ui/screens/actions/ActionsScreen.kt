package dev.sagor.gitx.ui.screens.actions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.domain.model.WorkflowItem
import dev.sagor.gitx.domain.model.WorkflowRunItem
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.*
import dev.sagor.gitx.util.TimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalActionsScreen(
    viewModel: ActionsViewModel,
    onOpenRun: (String, String, Long) -> Unit
) {
    LaunchedEffect(Unit) { viewModel.loadGlobalRuns() }
    val state by viewModel.globalRunsState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "GitHub Actions",
            subtitle = "Recent workflow runs across your repositories",
            navigationIcon = null,
            actions = {
                GlassButton(
                    onClick = { viewModel.loadGlobalRuns(forceRefresh = true) },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Refresh,
                    contentDescription = "Refresh runs"
                )
            }
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.loadGlobalRuns(forceRefresh = true) },
            modifier = Modifier.weight(1f)
        ) {
            when (val s = state) {
                is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 6) }
                is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadGlobalRuns(forceRefresh = true) })
                is UiState.Success -> {
                    if (s.data.isEmpty()) {
                        GlassEmptyState(
                            icon = IconsaxBroken.Flash,
                            title = "No workflow runs yet",
                            subtitle = "Trigger or push to a repository with GitHub Actions configured."
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp, top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(s.data, key = { idx, it -> "${it.id}_$idx" }) { _, run ->
                                WorkflowRunGlassCard(run = run, showRepoName = true) {
                                    val parts = run.repoFullName.split("/")
                                    if (parts.size == 2) onOpenRun(parts[0], parts[1], run.id)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoActionsScreen(
    owner: String,
    name: String,
    viewModel: ActionsViewModel,
    onBack: () -> Unit,
    onOpenRun: (Long) -> Unit,
    onEditWorkflowFile: (String) -> Unit
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val statusFilter by viewModel.statusFilter.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

    LaunchedEffect(owner, name, statusFilter) {
        viewModel.loadRepoActions(owner, name, statusFilter)
    }

    val runsState by viewModel.repoRunsState.collectAsStateWithLifecycle()
    val workflows by viewModel.workflowsState.collectAsStateWithLifecycle()
    val caches by viewModel.cachesState.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val dispatchInputs by viewModel.dispatchInputs.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val runsListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val workflowsListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val cachesListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    var dispatchTarget by remember { mutableStateOf<WorkflowItem?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Actions",
            subtitle = "$owner/$name",
            onNavigationClick = onBack,
            actions = {
                GlassButton(
                    onClick = { viewModel.loadRepoActions(owner, name, statusFilter, forceRefresh = true) },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Refresh,
                    contentDescription = "Refresh"
                )
            }
        )

        Box(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
            GlassSegmentedControl(
                options = listOf("Runs", "Workflows (${workflows.size})", "Caches (${caches.size})"),
                selectedIndex = selectedTab,
                onSelect = viewModel::selectTab
            )
        }

        statusMsg?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = palette.accent, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        }

        when (selectedTab) {
            0 -> {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(null to "All", "in_progress" to "Running", "completed" to "Completed", "queued" to "Queued").forEach { (k, l) ->
                        GlassChip(label = l, selected = statusFilter == k, onClick = { viewModel.setStatusFilter(k) })
                    }
                }
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = { viewModel.loadRepoActions(owner, name, statusFilter, forceRefresh = true) },
                    modifier = Modifier.weight(1f)
                ) {
                    when (val s = runsState) {
                        is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
                        is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadRepoActions(owner, name, statusFilter, forceRefresh = true) })
                        is UiState.Success -> {
                            LazyColumn(
                                state = runsListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 100.dp, top = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                itemsIndexed(s.data, key = { idx, it -> "${it.id}_$idx" }) { _, run ->
                                    WorkflowRunGlassCard(run = run, showRepoName = false) {
                                        onOpenRun(run.id)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                LazyColumn(
                    state = workflowsListState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(workflows, key = { idx, it -> "${it.id}_$idx" }) { _, wf ->
                        val active = wf.state == "active"
                        GlassCard(variant = GlassVariant.Regular) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(wf.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                    Text(wf.path, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                                }
                                GlassSwitch(checked = active, onCheckedChange = {
                                    viewModel.toggleWorkflow(owner, name, wf.id, it)
                                })
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassButton(
                                    onClick = {
                                        viewModel.loadDispatchInputsFromYaml(owner, name, wf.path)
                                        dispatchTarget = wf
                                    },
                                    style = GlassButtonStyle.Primary,
                                    icon = IconsaxBroken.Play,
                                    text = "Run Workflow"
                                )
                                GlassButton(
                                    onClick = { onEditWorkflowFile(wf.path) },
                                    style = GlassButtonStyle.Secondary,
                                    icon = IconsaxBroken.Edit,
                                    text = "Edit YAML"
                                )
                            }
                        }
                    }
                }
            }
            2 -> {
                LazyColumn(
                    state = cachesListState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (caches.isEmpty()) {
                        item {
                            GlassEmptyState(icon = IconsaxBroken.Archive, title = "No Actions caches", subtitle = "Caches created by workflows appear here.")
                        }
                    } else {
                        itemsIndexed(caches, key = { idx, it -> "${it.id}_$idx" }) { _, c ->
                            GlassCard(variant = GlassVariant.Thin) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(c.key, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                        Text("${TimeUtils.formatBytes(c.sizeInBytes)} · Used ${TimeUtils.relativeTime(c.lastAccessedAt)}", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                                    }
                                    GlassButton(
                                        onClick = { viewModel.deleteCache(owner, name, c.id) },
                                        style = GlassButtonStyle.Icon,
                                        icon = IconsaxBroken.Trash,
                                        contentDescription = "Delete cache"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    dispatchTarget?.let { wf ->
        var branch by remember { mutableStateOf("main") }
        val inputValues = remember(dispatchInputs) {
            mutableStateMapOf<String, String>().apply {
                dispatchInputs.forEach { put(it.name, it.defaultValue) }
            }
        }
        GlassBottomSheet(
            onDismissRequest = { dispatchTarget = null },
            title = "Trigger ${wf.name}"
        ) {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                GlassTextField(value = branch, onValueChange = { branch = it }, label = "Branch or Tag")
                Spacer(Modifier.height(10.dp))
                dispatchInputs.forEach { inp ->
                    if (inp.type == "boolean") {
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(inp.name, style = MaterialTheme.typography.bodyMedium)
                            GlassSwitch(
                                checked = inputValues[inp.name]?.toBooleanStrictOrNull() ?: false,
                                onCheckedChange = { inputValues[inp.name] = it.toString() }
                            )
                        }
                    } else {
                        GlassTextField(
                            value = inputValues[inp.name].orEmpty(),
                            onValueChange = { inputValues[inp.name] = it },
                            label = inp.name,
                            placeholder = inp.description.ifBlank { inp.defaultValue }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                GlassButton(
                    onClick = {
                        viewModel.triggerDispatch(context, owner, name, wf.id, branch.trim(), inputValues.toMap())
                        dispatchTarget = null
                    },
                    style = GlassButtonStyle.Primary,
                    icon = IconsaxBroken.Play,
                    text = "Dispatch Workflow",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun WorkflowRunGlassCard(
    run: WorkflowRunItem,
    showRepoName: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalGlassPalette.current
    val statusColor = when {
        run.status != "completed" -> GitWarningAmber
        run.conclusion == "success" -> GitOpenGreen
        run.conclusion == "failure" -> GitClosedRed
        else -> GitDraftGray
    }
    val statusIcon = when {
        run.status != "completed" -> IconsaxBroken.Clock
        run.conclusion == "success" -> IconsaxBroken.Check
        else -> IconsaxBroken.AlertCircle
    }

    GlassCard(variant = GlassVariant.Thin, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(statusIcon, contentDescription = run.conclusion ?: run.status, tint = statusColor, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                if (showRepoName && run.repoFullName.isNotBlank()) {
                    Text(run.repoFullName, style = MaterialTheme.typography.labelSmall, color = palette.accent)
                }
                Text("${run.name} #${run.runNumber}", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                Text("${run.headBranch} · ${run.event} · ${TimeUtils.relativeTime(run.createdAt)}", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
            }
            GlassBadge(run.conclusion ?: run.status, statusColor)
        }
    }
}
