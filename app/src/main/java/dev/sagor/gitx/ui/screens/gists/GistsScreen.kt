package dev.sagor.gitx.ui.screens.gists

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.common.CodeHighlighterView
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.GitDraftGray
import dev.sagor.gitx.ui.theme.GitOpenGreen
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.LocalGlassPalette
import dev.sagor.gitx.util.TimeUtils
import dev.sagor.gitx.util.IntentUtils.shareText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GistsScreen(
    createInitialText: String,
    viewModel: GistsViewModel,
    onBack: () -> Unit,
    onOpenGist: (String) -> Unit
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val state by viewModel.listState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    var showCreateSheet by rememberSaveable(createInitialText) { mutableStateOf(createInitialText.isNotBlank()) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Gists",
            onNavigationClick = onBack,
            actions = {
                GlassButton(
                    onClick = { showCreateSheet = true },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Add,
                    contentDescription = "New Gist"
                )
            }
        )

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassSegmentedControl(
                options = listOf("Mine", "Starred", "Public"),
                selectedIndex = when (selectedTab) {
                    "starred" -> 1
                    "public" -> 2
                    else -> 0
                },
                onSelect = { idx ->
                    viewModel.selectTab(listOf("mine", "starred", "public")[idx])
                }
            )
            statusMsg?.let { msg ->
                GlassCard(variant = GlassVariant.Tinted, onClick = viewModel::clearStatus) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.loadGists(forceRefresh = true) },
            modifier = Modifier.weight(1f)
        ) {
            when (val s = state) {
                is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
                is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadGists(forceRefresh = true) })
                is UiState.Success -> {
                    if (s.data.isEmpty()) {
                        GlassEmptyState(
                            icon = IconsaxBroken.Code,
                            title = "No gists yet",
                            subtitle = "Create a snippet to share code quickly.",
                            actionLabel = "Create Gist",
                            onAction = { showCreateSheet = true }
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 90.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(s.data, key = { idx, it -> "${it.id}_$idx" }) { _, gist ->
                                GlassCard(variant = GlassVariant.Thin, onClick = { onOpenGist(gist.id) }) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassAvatar(url = gist.ownerAvatarUrl, contentDescription = gist.ownerLogin, size = 28.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = gist.files.firstOrNull()?.filename ?: gist.id,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "@${gist.ownerLogin} · ${gist.files.size} file(s)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary
                                            )
                                        }
                                        GlassBadge(
                                            text = if (gist.isPublic) "Public" else "Secret",
                                            color = if (gist.isPublic) GitOpenGreen else GitDraftGray
                                        )
                                    }
                                    if (gist.description.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(gist.description, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 2)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "${gist.commentsCount} comments · ${TimeUtils.relativeTime(gist.updatedAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        var description by remember { mutableStateOf("") }
        var isPublic by remember { mutableStateOf(false) }
        var filesList by remember {
            mutableStateOf(listOf("snippet.kt" to createInitialText))
        }
        GlassBottomSheet(onDismissRequest = { showCreateSheet = false }, title = "Create Gist") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = "Description",
                    placeholder = "What is this gist for?"
                )
                GlassListItem(
                    title = "Public Gist",
                    subtitle = if (isPublic) "Visible on your public profile" else "Secret (link-only)",
                    trailing = { GlassSwitch(checked = isPublic, onCheckedChange = { isPublic = it }) }
                )
                filesList.forEachIndexed { idx, (fname, content) ->
                    GlassCard(variant = GlassVariant.Thin) {
                        GlassTextField(
                            value = fname,
                            onValueChange = { nextName ->
                                filesList = filesList.toMutableList().also { it[idx] = nextName to content }
                            },
                            label = "Filename #${idx + 1}"
                        )
                        Spacer(Modifier.height(6.dp))
                        GlassTextField(
                            value = content,
                            onValueChange = { nextBody ->
                                filesList = filesList.toMutableList().also { it[idx] = fname to nextBody }
                            },
                            label = "Content",
                            singleLine = false,
                            minLines = 4,
                            maxLines = 8
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton(
                        onClick = { filesList = filesList + ("file_${filesList.size + 1}.txt" to "") },
                        style = GlassButtonStyle.Secondary,
                        icon = IconsaxBroken.Add,
                        text = "Add File"
                    )
                    GlassButton(
                        onClick = {
                            val map = filesList.filter { it.first.isNotBlank() && it.second.isNotBlank() }.toMap()
                            if (map.isNotEmpty()) {
                                viewModel.createGist(description, isPublic, map) { created ->
                                    showCreateSheet = false
                                    onOpenGist(created.id)
                                }
                            }
                        },
                        style = GlassButtonStyle.Primary,
                        text = "Publish Gist",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun GistDetailScreen(
    gistId: String,
    viewModel: GistsViewModel,
    onBack: () -> Unit
) {
    LaunchedEffect(gistId) { viewModel.loadDetail(gistId) }
    val state by viewModel.detailState.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val detailScrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }

    var commentDraft by rememberSaveable { mutableStateOf("") }
    var starred by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Gist",
            subtitle = gistId.take(10),
            onNavigationClick = onBack,
            actions = {
                val gist = (state as? UiState.Success)?.data?.first
                if (gist != null) {
                    GlassButton(
                        onClick = {
                            starred = !starred
                            viewModel.starGist(gistId, starred)
                        },
                        style = if (starred) GlassButtonStyle.Tonal else GlassButtonStyle.Icon,
                        icon = IconsaxBroken.Star,
                        contentDescription = "Star Gist"
                    )
                    GlassButton(
                        onClick = { viewModel.forkGist(gistId) },
                        style = GlassButtonStyle.Icon,
                        icon = IconsaxBroken.GitFork,
                        contentDescription = "Fork Gist"
                    )
                    GlassButton(
                        onClick = {
                            context.shareText(gist.htmlUrl, "Share Gist")
                        },
                        style = GlassButtonStyle.Icon,
                        icon = IconsaxBroken.Share,
                        contentDescription = "Share Gist"
                    )
                    GlassButton(
                        onClick = { viewModel.deleteGist(gistId, onBack) },
                        style = GlassButtonStyle.Icon,
                        icon = IconsaxBroken.Trash,
                        contentDescription = "Delete Gist"
                    )
                }
            }
        )

        when (val s = state) {
            is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 4) }
            is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadDetail(gistId, forceRefresh = true) })
            is UiState.Success -> {
                val (gist, comments) = s.data
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(detailScrollState)
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    statusMsg?.let { msg ->
                        GlassCard(variant = GlassVariant.Tinted, onClick = viewModel::clearStatus) {
                            Text(msg, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                        }
                    }

                    GlassCard(variant = GlassVariant.Regular) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassAvatar(url = gist.ownerAvatarUrl, contentDescription = gist.ownerLogin, size = 36.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("@${gist.ownerLogin}", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                Text(TimeUtils.relativeTime(gist.updatedAt), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            }
                            GlassBadge(if (gist.isPublic) "Public" else "Secret")
                        }
                        if (gist.description.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(gist.description, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        }
                    }

                    gist.files.forEach { file ->
                        GlassCard(variant = GlassVariant.Regular) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(file.filename, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                GlassBadge(file.language ?: "Text")
                            }
                            Spacer(Modifier.height(8.dp))
                            CodeHighlighterView(
                                code = file.content,
                                filename = file.filename,
                                fontSizeSp = 12,
                                showLineNumbers = true,
                                wordWrap = true
                            )
                        }
                    }

                    Text("Comments (${comments.size})", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    comments.forEach { c ->
                        GlassCard(variant = GlassVariant.Thin) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassAvatar(url = c.authorAvatarUrl, contentDescription = c.authorLogin, size = 24.dp)
                                Text("@${c.authorLogin}", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                                Text(TimeUtils.relativeTime(c.createdAt), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(c.body, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        }
                    }

                    GlassCard(variant = GlassVariant.Thin) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassTextField(
                                value = commentDraft,
                                onValueChange = { commentDraft = it },
                                placeholder = "Write a comment...",
                                modifier = Modifier.weight(1f)
                            )
                            GlassButton(
                                onClick = {
                                    viewModel.addComment(gistId, commentDraft)
                                    commentDraft = ""
                                },
                                style = GlassButtonStyle.Primary,
                                icon = IconsaxBroken.Send,
                                contentDescription = "Send Comment"
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}
