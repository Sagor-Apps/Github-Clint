package dev.sagor.gitx.ui.screens.actions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.common.AnsiLogViewer
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.*
import dev.sagor.gitx.util.TimeUtils
import dev.sagor.gitx.util.IntentUtils.shareText

@Composable
fun RunDetailScreen(
    owner: String,
    name: String,
    runId: Long,
    viewModel: ActionsViewModel,
    onBack: () -> Unit
) {
    LaunchedEffect(owner, name, runId) { viewModel.loadRunDetail(owner, name, runId) }

    val state by viewModel.runDetailState.collectAsStateWithLifecycle()
    val logsMap by viewModel.jobLogsMap.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val progress by viewModel.downloadProgress.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    var expandedJobId by rememberSaveable { mutableStateOf<Long?>(null) }
    var logSearch by rememberSaveable { mutableStateOf("") }
    var autoScroll by rememberSaveable { mutableStateOf(true) }
    var menuOpen by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Run #$runId",
            subtitle = "$owner/$name",
            onNavigationClick = onBack,
            actions = {
                GlassButton(
                    onClick = { viewModel.startRunMonitor(context, owner, name, runId) },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Notification,
                    contentDescription = "Notify when run finishes"
                )
                Box {
                    GlassButton(
                        onClick = { menuOpen = true },
                        style = GlassButtonStyle.Icon,
                        icon = IconsaxBroken.MoreVertical,
                        contentDescription = "Run controls"
                    )
                    GlassMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        items = listOf(
                            GlassMenuItem("Re-run All Jobs", IconsaxBroken.Refresh) {
                                viewModel.rerun(owner, name, runId, failedOnly = false)
                            },
                            GlassMenuItem("Re-run Failed Jobs", IconsaxBroken.Play) {
                                viewModel.rerun(owner, name, runId, failedOnly = true)
                            },
                            GlassMenuItem("Cancel Run", IconsaxBroken.Stop, GitWarningAmber) {
                                viewModel.cancel(owner, name, runId, force = false)
                            },
                            GlassMenuItem("Force Cancel", IconsaxBroken.AlertCircle, GitClosedRed) {
                                viewModel.cancel(owner, name, runId, force = true)
                            },
                            GlassMenuItem("Delete Run", IconsaxBroken.Trash, GitClosedRed) {
                                viewModel.deleteRun(owner, name, runId, onBack)
                            }
                        )
                    )
                }
            }
        )

        statusMsg?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = palette.accent, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        }
        progress?.let { p ->
            Box(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                GlassProgress(progress = p)
            }
        }

        when (val s = state) {
            is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
            is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadRunDetail(owner, name, runId) })
            is UiState.Success -> {
                val bundle = s.data
                val run = bundle.run

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 100.dp, top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        GlassCard(variant = GlassVariant.Regular) {
                            Text("${run.name} #${run.runNumber}", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${run.headBranch} · ${run.event} · @${run.actorLogin} · ${TimeUtils.formatDuration(run.createdAt, run.updatedAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }

                    // Artifacts Section (with Download + Auto-Unzip + Install APK)
                    if (bundle.artifacts.isNotEmpty()) {
                        item {
                            Text("Artifacts (${bundle.artifacts.size})", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        }
                        itemsIndexed(bundle.artifacts, key = { idx, it -> "${it.id}_$idx" }) { _, art ->
                            GlassCard(variant = GlassVariant.Tinted) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(IconsaxBroken.Archive, contentDescription = null, tint = palette.accent)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(art.name, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                        Text(
                                            text = "${TimeUtils.formatBytes(art.sizeInBytes)}${if (art.expired) " · Expired" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                    if (!art.expired) {
                                        GlassButton(
                                            onClick = { viewModel.downloadAndUnzipArtifact(context, art) },
                                            style = GlassButtonStyle.Primary,
                                            icon = IconsaxBroken.Download,
                                            text = "Get / Install"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Jobs & Steps Tree + Expandable ANSI Logs
                    item {
                        Text("Jobs & Logs (${bundle.jobs.size})", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    }
                    itemsIndexed(bundle.jobs, key = { idx, it -> "${it.id}_$idx" }) { _, job ->
                        val isExpanded = expandedJobId == job.id
                        val jobColor = when (job.conclusion) {
                            "success" -> GitOpenGreen
                            "failure", "cancelled" -> GitClosedRed
                            else -> GitWarningAmber
                        }
                        GlassCard(variant = GlassVariant.Regular) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedJobId = if (isExpanded) null else job.id
                                        if (!isExpanded && logsMap[job.id] == null) {
                                            viewModel.loadJobLogs(owner, name, job.id)
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (job.conclusion == "success") IconsaxBroken.Check else IconsaxBroken.Terminal,
                                    contentDescription = null,
                                    tint = jobColor
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(job.name, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                    Text(
                                        text = "${job.steps.size} steps · ${TimeUtils.formatDuration(job.startedAt, job.completedAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted
                                    )
                                }
                                GlassBadge(job.conclusion ?: job.status, jobColor)
                            }

                            if (isExpanded) {
                                Spacer(Modifier.height(10.dp))
                                job.steps.forEach { step ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${step.number}. ${step.name}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, modifier = Modifier.weight(1f))
                                        Text(TimeUtils.formatDuration(step.startedAt, step.completedAt), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                val rawLogs = logsMap[job.id]
                                if (rawLogs == null) {
                                    ShimmerGlass(height = 140.dp)
                                } else {
                                    GlassSearchBar(query = logSearch, onQueryChange = { logSearch = it }, placeholder = "Search logs...")
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassChip(label = "Auto-scroll", selected = autoScroll, onClick = { autoScroll = !autoScroll })
                                        GlassChip(label = "Copy", icon = IconsaxBroken.Copy, onClick = {
                                            clipboard.setText(AnnotatedString(rawLogs))
                                        })
                                        GlassChip(label = "Share", icon = IconsaxBroken.Share, onClick = {
                                            context.shareText(rawLogs.take(50_000), "Share Logs")
                                        })
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Box(Modifier.height(320.dp)) {
                                        AnsiLogViewer(rawLogs = rawLogs, searchQuery = logSearch, autoScroll = autoScroll)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
