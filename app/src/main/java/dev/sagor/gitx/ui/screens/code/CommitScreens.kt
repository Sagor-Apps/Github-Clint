package dev.sagor.gitx.ui.screens.code

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.common.DiffViewer
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.GitClosedRed
import dev.sagor.gitx.ui.theme.GitOpenGreen
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.JetBrainsMonoFontFamily
import dev.sagor.gitx.ui.theme.LocalGlassPalette
import dev.sagor.gitx.util.TimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommitHistoryScreen(
    owner: String,
    name: String,
    branch: String,
    path: String?,
    viewModel: CodeViewModel,
    onBack: () -> Unit,
    onOpenCommit: (String) -> Unit,
    onCreatePrFromCompare: (String, String) -> Unit
) {
    LaunchedEffect(owner, name, branch, path) {
        viewModel.loadCommits(owner, name, branch, path)
    }

    val state by viewModel.commitsState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val branches by viewModel.branches.collectAsStateWithLifecycle()
    val compare by viewModel.compareState.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    var authorFilter by rememberSaveable { mutableStateOf("") }
    var showCompareDialog by rememberSaveable { mutableStateOf(false) }
    var compareBase by rememberSaveable { mutableStateOf(branch) }
    var compareHead by rememberSaveable { mutableStateOf(branch) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Commits",
            subtitle = path ?: branch,
            onNavigationClick = onBack,
            actions = {
                GlassButton(
                    onClick = { showCompareDialog = true },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.GitMerge,
                    contentDescription = "Compare branches"
                )
            }
        )

        Box(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
            GlassSearchBar(
                query = authorFilter,
                onQueryChange = { authorFilter = it },
                placeholder = "Filter commits by message or author..."
            )
        }

        compare?.let { cmp ->
            GlassCard(
                variant = GlassVariant.Tinted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("$compareBase...$compareHead", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Text("Ahead ${cmp.aheadBy} · Behind ${cmp.behindBy} · ${cmp.files.size} files", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                    if (cmp.aheadBy > 0) {
                        GlassButton(
                            onClick = { onCreatePrFromCompare(compareHead, compareBase) },
                            style = GlassButtonStyle.Primary,
                            text = "Open PR"
                        )
                    }
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.loadCommits(owner, name, branch, path, forceRefresh = true) },
            modifier = Modifier.weight(1f)
        ) {
            when (val s = state) {
                is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 6) }
                is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadCommits(owner, name, branch, path, forceRefresh = true) })
                is UiState.Success -> {
                    val filtered = s.data.filter {
                        authorFilter.isBlank() || it.message.contains(authorFilter, true) || it.authorName.contains(authorFilter, true)
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 100.dp, top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(filtered, key = { idx, it -> "${it.sha}_$idx" }) { _, commit ->
                            GlassCard(variant = GlassVariant.Thin, onClick = { onOpenCommit(commit.sha) }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    GlassAvatar(url = commit.authorAvatarUrl, contentDescription = commit.authorName, size = 32.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = commit.message.lines().firstOrNull().orEmpty(),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.textPrimary,
                                            maxLines = 2
                                        )
                                        Text(
                                            text = "${commit.authorName} · ${TimeUtils.relativeTime(commit.date)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textMuted
                                        )
                                    }
                                    GlassBadge(commit.shortSha)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCompareDialog) {
        GlassDialog(
            onDismissRequest = { showCompareDialog = false },
            title = "Compare Branches",
            confirmText = "Compare",
            onConfirm = {
                viewModel.compareBranches(owner, name, compareBase, compareHead)
                showCompareDialog = false
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassTextField(value = compareBase, onValueChange = { compareBase = it }, label = "Base Branch")
                GlassTextField(value = compareHead, onValueChange = { compareHead = it }, label = "Head Branch")
                if (branches.isNotEmpty()) {
                    Text("Available: ${branches.take(6).joinToString { it.name }}", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                }
            }
        }
    }
}

@Composable
fun CommitDetailScreen(
    owner: String,
    name: String,
    sha: String,
    viewModel: CodeViewModel,
    onBack: () -> Unit
) {
    LaunchedEffect(owner, name, sha) { viewModel.loadCommitDetail(owner, name, sha) }
    val state by viewModel.commitDetailState.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    var splitMode by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Commit ${sha.take(7)}",
            onNavigationClick = onBack,
            actions = {
                GlassButton(
                    onClick = { splitMode = !splitMode },
                    style = if (splitMode) GlassButtonStyle.Tonal else GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Grid,
                    contentDescription = "Toggle split diff"
                )
                GlassButton(
                    onClick = { clipboard.setText(AnnotatedString(sha)) },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Copy,
                    contentDescription = "Copy SHA"
                )
            }
        )

        when (val s = state) {
            is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
            is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadCommitDetail(owner, name, sha, forceRefresh = true) })
            is UiState.Success -> {
                val detail = s.data
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        GlassCard(variant = GlassVariant.Regular) {
                            Text(detail.message, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${detail.authorName} · ${TimeUtils.relativeTime(detail.date)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassBadge("+${detail.additions}", GitOpenGreen)
                                GlassBadge("-${detail.deletions}", GitClosedRed)
                                GlassBadge("${detail.files.size} files")
                            }
                        }
                    }

                    itemsIndexed(detail.files, key = { idx, it -> "${it.filename}_$idx" }) { _, file ->
                        GlassCard(variant = GlassVariant.Regular) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = file.filename,
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text("+${file.additions} -${file.deletions}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                            Spacer(Modifier.height(8.dp))
                            DiffViewer(patch = file.patch, splitMode = splitMode)
                        }
                    }
                }
            }
        }
    }
}
