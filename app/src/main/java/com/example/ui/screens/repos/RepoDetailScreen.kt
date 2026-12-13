package com.example.ui.screens.repos

import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.domain.model.UiState
import com.example.ui.components.common.MarkdownRenderer
import com.example.ui.components.glass.*
import com.example.ui.components.icons.*
import com.example.ui.theme.*
import com.example.util.IntentUtils.openExternalUrl
import com.example.util.IntentUtils.shareText
import com.example.util.TimeUtils

@Composable
fun RepoDetailScreen(
    owner: String,
    name: String,
    viewModel: RepoDetailViewModel,
    onBack: () -> Unit,
    onOpenCode: (String) -> Unit,
    onOpenIssues: () -> Unit,
    onOpenPrs: () -> Unit,
    onOpenActions: () -> Unit,
    onOpenReleases: (Boolean) -> Unit,
    onOpenInsights: () -> Unit,
    onOpenDiscussions: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenRepoSettings: () -> Unit,
    onOpenCommits: (String) -> Unit,
    onOpenOwnerProfile: (String) -> Unit
) {
    LaunchedEffect(owner, name) { viewModel.load(owner, name) }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val starredLists by viewModel.starredLists.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var showMoreMenu by remember { mutableStateOf(false) }
    var showAddToListSheet by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = name,
            subtitle = owner,
            onNavigationClick = onBack,
            actions = {
                val bundle = (state as? UiState.Success)?.data
                GlassButton(
                    onClick = { viewModel.toggleStar(owner, name) },
                    style = if (bundle?.isStarred == true) GlassButtonStyle.Tonal else GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Star,
                    contentDescription = "Star repository"
                )
                Box {
                    GlassButton(
                        onClick = { showMoreMenu = true },
                        style = GlassButtonStyle.Icon,
                        icon = IconsaxBroken.MoreVertical,
                        contentDescription = "Repository actions"
                    )
                    if (bundle != null) {
                        GlassMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            items = listOf(
                                GlassMenuItem(if (bundle.isWatched) "Unwatch" else "Watch", IconsaxBroken.Eye) {
                                    viewModel.toggleWatch(owner, name)
                                },
                                GlassMenuItem("Fork Repository", IconsaxBroken.GitFork) {
                                    viewModel.fork(owner, name) { statusMessage = "Forked to ${it.fullName}" }
                                },
                                GlassMenuItem("Copy HTTPS Clone URL", IconsaxBroken.Copy) {
                                    clipboard.setText(AnnotatedString(bundle.repo.cloneUrl))
                                    statusMessage = "Copied HTTPS URL"
                                },
                                GlassMenuItem("Copy SSH Clone URL", IconsaxBroken.Terminal) {
                                    clipboard.setText(AnnotatedString(bundle.repo.sshUrl))
                                    statusMessage = "Copied SSH URL"
                                },
                                GlassMenuItem("Add to Starred List", IconsaxBroken.Bookmark) {
                                    showAddToListSheet = true
                                },
                                GlassMenuItem("Pin Shortcut to Home Screen", IconsaxBroken.Pin) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        runCatching {
                                            val sm = context.getSystemService(ShortcutManager::class.java)
                                            val label = bundle.repo.name.ifBlank { bundle.repo.fullName.ifBlank { "Repository" } }
                                            val targetUrl = bundle.repo.htmlUrl.ifBlank { "https://github.com/$owner/$name" }
                                            if (sm?.isRequestPinShortcutSupported == true) {
                                                val info = ShortcutInfo.Builder(context, "repo_${bundle.repo.id}")
                                                    .setShortLabel(label)
                                                    .setIntent(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl), context, MainActivity::class.java)
                                                    )
                                                    .build()
                                                sm.requestPinShortcut(info, null)
                                            }
                                        }
                                    }
                                },
                                GlassMenuItem("Share Repository", IconsaxBroken.Share) {
                                    context.shareText(
                                        bundle.repo.htmlUrl.ifBlank { "https://github.com/$owner/$name" },
                                        "Share"
                                    )
                                },
                                GlassMenuItem("Open in Browser", IconsaxBroken.ExternalLink) {
                                    context.openExternalUrl(bundle.repo.htmlUrl.ifBlank { "https://github.com/$owner/$name" })
                                }
                            )
                        )
                    }
                }
            }
        )

        when (val s = state) {
            is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
            is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.load(owner, name) })
            is UiState.Success -> {
                val bundle = s.data
                val repo = bundle.repo
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    statusMessage?.let { msg ->
                        GlassCard(variant = GlassVariant.Tinted) {
                            Text(msg, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        }
                    }

                    // Overview Header Card
                    GlassCard(variant = GlassVariant.Regular) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GlassAvatar(url = repo.ownerAvatarUrl, contentDescription = repo.ownerLogin, size = 40.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = repo.fullName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "${if (repo.isPrivate) "Private" else "Public"} · Branch: ${repo.defaultBranch} · ${TimeUtils.formatBytes(repo.sizeKb * 1024)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            GlassChip(label = "@$owner", onClick = { onOpenOwnerProfile(owner) })
                        }
                        if (repo.description.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(repo.description, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                        }
                        if (repo.topics.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                repo.topics.forEach { topic ->
                                    GlassChip(label = "#$topic")
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StatPill("Stars", repo.stargazersCount.toString())
                            StatPill("Forks", repo.forksCount.toString())
                            StatPill("Issues", repo.openIssuesCount.toString())
                            StatPill("License", repo.licenseName ?: "None")
                        }

                        // Language breakdown bar
                        if (bundle.languages.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            val total = bundle.languages.values.sum().coerceAtLeast(1L).toFloat()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(100.dp))
                            ) {
                                bundle.languages.entries.take(6).forEach { (lang, bytes) ->
                                    val w = (bytes / total).coerceAtLeast(0.03f)
                                    Box(
                                        modifier = Modifier
                                            .weight(w)
                                            .fillMaxHeight()
                                            .background(languageColor(lang))
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                bundle.languages.entries.take(5).forEach { (lang, bytes) ->
                                    val pct = ((bytes / total) * 100).toInt()
                                    Text("$lang $pct%", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                }
                            }
                        }
                    }

                    // Feature Navigation Grid
                    GlassCard(variant = GlassVariant.Regular) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            GlassListItem(
                                title = "Browse Code",
                                subtitle = "${bundle.branches.size} branches · ${repo.defaultBranch}",
                                leading = { GlassChip(label = "", icon = IconsaxBroken.Code) },
                                trailing = { GlassChip(label = "Files") },
                                onClick = { onOpenCode(repo.defaultBranch) },
                                modifier = Modifier.testTag("repo_browse_code_btn")
                            )
                            GlassDivider()
                            GlassListItem(
                                title = "Commits",
                                subtitle = "History, diffs & branch compare",
                                leading = { GlassChip(label = "", icon = IconsaxBroken.GitCommit) },
                                onClick = { onOpenCommits(repo.defaultBranch) }
                            )
                            GlassDivider()
                            GlassListItem(
                                title = "Issues",
                                subtitle = "${repo.openIssuesCount} open",
                                leading = { GlassChip(label = "", icon = IconsaxBroken.IssueCircle) },
                                onClick = onOpenIssues
                            )
                            GlassDivider()
                            GlassListItem(
                                title = "Pull Requests",
                                subtitle = "Reviews, diffs & merge",
                                leading = { GlassChip(label = "", icon = IconsaxBroken.GitPullRequest) },
                                onClick = onOpenPrs
                            )
                            GlassDivider()
                            GlassListItem(
                                title = "GitHub Actions",
                                subtitle = "Workflows, live logs & APK artifacts",
                                leading = { GlassChip(label = "", icon = IconsaxBroken.Flash) },
                                onClick = onOpenActions
                            )
                            GlassDivider()
                            GlassListItem(
                                title = "Releases & Tags",
                                subtitle = "Assets & release notes",
                                leading = { GlassChip(label = "", icon = IconsaxBroken.Rocket) },
                                onClick = { onOpenReleases(repo.isOwnerAdmin) }
                            )
                            GlassDivider()
                            GlassListItem(
                                title = "Insights & Traffic",
                                subtitle = "Views, clones, contributors & Dependabot",
                                leading = { GlassChip(label = "", icon = IconsaxBroken.Chart) },
                                onClick = onOpenInsights
                            )
                            GlassDivider()
                            GlassListItem(
                                title = "Discussions & Projects",
                                subtitle = "Community Q&A and Kanban boards",
                                leading = { GlassChip(label = "", icon = IconsaxBroken.Kanban) },
                                onClick = onOpenDiscussions
                            )
                            GlassDivider()
                            GlassListItem(
                                title = "Projects v2 Board",
                                subtitle = "Move items across columns",
                                leading = { GlassChip(label = "", icon = IconsaxBroken.Grid) },
                                onClick = onOpenProjects
                            )
                            if (repo.isOwnerAdmin) {
                                GlassDivider()
                                GlassListItem(
                                    title = "Repository Settings",
                                    subtitle = "Visibility, secrets, variables, webhooks",
                                    leading = { GlassChip(label = "", icon = IconsaxBroken.Settings) },
                                    onClick = onOpenRepoSettings
                                )
                            }
                        }
                    }

                    // README Card
                    if (!bundle.readme.isNullOrBlank()) {
                        GlassCard(variant = GlassVariant.Regular) {
                            Text("README.md", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Spacer(Modifier.height(10.dp))
                            MarkdownRenderer(markdown = bundle.readme)
                        }
                    }

                    Spacer(Modifier.height(40.dp))
                }
            }
        }
    }

    if (showAddToListSheet) {
        GlassBottomSheet(
            onDismissRequest = { showAddToListSheet = false },
            title = "Add to Starred List"
        ) {
            if (starredLists.isEmpty()) {
                Text("Create a Starred List in Repositories -> Bookmark first.", style = MaterialTheme.typography.bodyMedium)
            } else {
                starredLists.forEach { list ->
                    GlassListItem(
                        title = list.name,
                        subtitle = "${list.repoFullNames.size} repos",
                        onClick = {
                            viewModel.addToStarredList(list, "$owner/$name")
                            showAddToListSheet = false
                            statusMessage = "Added to ${list.name}"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    val palette = LocalGlassPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
    }
}
