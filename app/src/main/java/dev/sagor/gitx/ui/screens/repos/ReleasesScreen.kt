package dev.sagor.gitx.ui.screens.repos

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.common.MarkdownRenderer
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.GitDraftGray
import dev.sagor.gitx.ui.theme.GitOpenGreen
import dev.sagor.gitx.ui.theme.GitWarningAmber
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.LocalGlassPalette
import dev.sagor.gitx.util.TimeUtils

@Composable
fun ReleasesScreen(
    owner: String,
    name: String,
    isAdmin: Boolean,
    viewModel: RepoExtraViewModel,
    onBack: () -> Unit
) {
    LaunchedEffect(owner, name) { viewModel.loadReleases(owner, name) }
    val state by viewModel.releasesState.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    var showCreateSheet by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Releases",
            subtitle = "$owner/$name",
            onNavigationClick = onBack,
            actions = {
                if (isAdmin) {
                    GlassButton(
                        onClick = { showCreateSheet = true },
                        style = GlassButtonStyle.Icon,
                        icon = IconsaxBroken.Add,
                        contentDescription = "New Release"
                    )
                }
            }
        )

        statusMsg?.let { msg ->
            GlassCard(
                variant = GlassVariant.Tinted,
                onClick = viewModel::clearStatus,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Text(msg, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
            }
        }

        when (val s = state) {
            is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 4) }
            is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadReleases(owner, name, forceRefresh = true) })
            is UiState.Success -> {
                if (s.data.isEmpty()) {
                    GlassEmptyState(
                        icon = IconsaxBroken.Rocket,
                        title = "No releases yet",
                        subtitle = "Tag and publish software versions for your users.",
                        actionLabel = if (isAdmin) "Create Release" else null,
                        onAction = if (isAdmin) { { showCreateSheet = true } } else null
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 60.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(s.data, key = { idx, it -> "${it.id}_$idx" }) { _, rel ->
                            GlassCard(variant = GlassVariant.Regular) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassBadge(rel.tagName, palette.accent)
                                    if (rel.isDraft) GlassBadge("Draft", GitDraftGray)
                                    if (rel.isPrerelease) GlassBadge("Pre-release", GitWarningAmber)
                                    if (!rel.isDraft && !rel.isPrerelease) GlassBadge("Latest", GitOpenGreen)
                                    Spacer(Modifier.weight(1f))
                                    if (isAdmin) {
                                        GlassButton(
                                            onClick = { viewModel.deleteRelease(owner, name, rel.id) },
                                            style = GlassButtonStyle.Icon,
                                            icon = IconsaxBroken.Trash,
                                            contentDescription = "Delete Release",
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(rel.name.ifBlank { rel.tagName }, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Text(
                                    text = "by @${rel.authorLogin} · ${TimeUtils.relativeTime(rel.publishedAt ?: rel.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                                if (rel.body.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    MarkdownRenderer(markdown = rel.body)
                                }
                                if (rel.assets.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text("Assets (${rel.assets.size})", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                                    Spacer(Modifier.height(6.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        rel.assets.forEach { asset ->
                                            GlassListItem(
                                                title = asset.name,
                                                subtitle = "${TimeUtils.formatBytes(asset.size)} · ${asset.downloadCount} downloads",
                                                trailing = {
                                                    GlassButton(
                                                        onClick = { viewModel.downloadAsset(context, asset) },
                                                        style = GlassButtonStyle.Tonal,
                                                        icon = IconsaxBroken.Download,
                                                        contentDescription = "Download ${asset.name}"
                                                    )
                                                }
                                            )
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

    if (showCreateSheet) {
        var tag by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("main") }
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var draft by remember { mutableStateOf(false) }
        var prerelease by remember { mutableStateOf(false) }
        GlassBottomSheet(onDismissRequest = { showCreateSheet = false }, title = "Publish Release") {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassTextField(value = tag, onValueChange = { tag = it }, label = "Tag Name", placeholder = "v1.0.0")
                GlassTextField(value = target, onValueChange = { target = it }, label = "Target Branch/Commit")
                GlassTextField(value = title, onValueChange = { title = it }, label = "Release Title", placeholder = "Version 1.0.0")
                GlassTextField(value = body, onValueChange = { body = it }, label = "Release Notes (Markdown)", singleLine = false, minLines = 3, maxLines = 6)
                GlassListItem(title = "Save as Draft", trailing = { GlassSwitch(draft, { draft = it }) })
                GlassListItem(title = "Pre-release", trailing = { GlassSwitch(prerelease, { prerelease = it }) })
                GlassButton(
                    onClick = {
                        if (tag.isNotBlank()) {
                            viewModel.createRelease(owner, name, tag.trim(), target.trim().ifBlank { null }, title.ifBlank { tag }, body, draft, prerelease) {
                                showCreateSheet = false
                            }
                        }
                    },
                    style = GlassButtonStyle.Primary,
                    text = "Publish Release",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
