package dev.sagor.gitx.ui.screens.repos

import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.MainActivity
import dev.sagor.gitx.domain.model.OfflineChangeType
import dev.sagor.gitx.domain.model.RemoteConflictStatus
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.common.MarkdownRenderer
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.*
import dev.sagor.gitx.util.IntentUtils.openExternalUrl
import dev.sagor.gitx.util.IntentUtils.shareText
import dev.sagor.gitx.util.TimeUtils

@OptIn(ExperimentalMaterial3Api::class)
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
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val offlineRepo by viewModel.offlineRepo.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val pendingDiffs by viewModel.pendingDiffs.collectAsStateWithLifecycle()
    val conflictStatus by viewModel.conflictStatus.collectAsStateWithLifecycle()
    val isCheckingConflict by viewModel.isCheckingConflict.collectAsStateWithLifecycle()
    val isPushingOffline by viewModel.isPushingOffline.collectAsStateWithLifecycle()
    val offlineStatusMessage by viewModel.offlineStatusMessage.collectAsStateWithLifecycle()
    val starredLists by viewModel.starredLists.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val mainScrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showAddToListSheet by remember { mutableStateOf(false) }
    var showPushOfflineSheet by remember { mutableStateOf(false) }
    var showRemoveOfflineConfirm by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val repoFullName = "$owner/$name"
    val activeSync = syncState?.takeIf { it.repoFullName == repoFullName }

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

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.load(owner, name, forceRefresh = true) },
            modifier = Modifier.weight(1f)
        ) {
            when (val s = state) {
                is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
                is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.load(owner, name, forceRefresh = true) })
                is UiState.Success -> {
                    val bundle = s.data
                    val repo = bundle.repo
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(mainScrollState)
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        statusMessage?.let { msg ->
                            GlassCard(variant = GlassVariant.Tinted, onClick = { statusMessage = null }) {
                                Text(msg, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            }
                        }

                        offlineStatusMessage?.let { msg ->
                            GlassCard(variant = GlassVariant.Tinted, onClick = viewModel::clearOfflineStatus) {
                                Text(msg, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = repo.fullName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.textPrimary,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (offlineRepo != null) {
                                            GlassBadge("Offline", GitOpenGreen)
                                        }
                                    }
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

                        // Available Offline Card
                        val currentOffline = offlineRepo
                        GlassCard(
                            variant = GlassVariant.Regular,
                            tintColor = if (currentOffline != null) GitOpenGreen else null
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (currentOffline != null) IconsaxBroken.CloudCheck else IconsaxBroken.CloudDownload,
                                    contentDescription = "Available Offline",
                                    tint = if (currentOffline != null) GitOpenGreen else palette.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Available Offline",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary
                                        )
                                        if (currentOffline != null && currentOffline.pendingCount > 0) {
                                            GlassBadge("${currentOffline.pendingCount} pending", GitWarningAmber)
                                        }
                                    }
                                    Text(
                                        text = if (currentOffline != null) {
                                            "${currentOffline.fileCount} files · ${TimeUtils.formatBytes(currentOffline.sizeBytes)} · Synced ${TimeUtils.relativeTime(currentOffline.syncedAtMillis)}"
                                        } else {
                                            "Download full tree & files for offline browsing and editing"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                                GlassSwitch(
                                    checked = currentOffline != null || activeSync != null,
                                    onCheckedChange = { enable ->
                                        if (enable) {
                                            viewModel.downloadOffline(owner, name, repo.defaultBranch)
                                        } else if (currentOffline != null) {
                                            if (currentOffline.pendingCount > 0) {
                                                showRemoveOfflineConfirm = true
                                            } else {
                                                viewModel.removeOffline(owner, name)
                                            }
                                        }
                                    }
                                )
                            }

                            if (activeSync != null) {
                                Spacer(Modifier.height(10.dp))
                                val frac = if (activeSync.totalFiles > 0) {
                                    activeSync.downloadedFiles.toFloat() / activeSync.totalFiles.toFloat()
                                } else null
                                GlassProgress(progress = frac)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${activeSync.downloadedFiles}/${activeSync.totalFiles} · ${activeSync.currentPath}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent,
                                    maxLines = 1
                                )
                            }

                            if (currentOffline != null && activeSync == null) {
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    GlassButton(
                                        onClick = { viewModel.downloadOffline(owner, name, currentOffline.branch) },
                                        style = GlassButtonStyle.Secondary,
                                        icon = IconsaxBroken.Refresh,
                                        text = "Sync Now",
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (currentOffline.pendingCount > 0) {
                                        GlassButton(
                                            onClick = {
                                                viewModel.preparePushOfflineSheet(owner, name)
                                                showPushOfflineSheet = true
                                            },
                                            style = GlassButtonStyle.Primary,
                                            icon = IconsaxBroken.CloudUpload,
                                            text = "Push (${currentOffline.pendingCount})",
                                            modifier = Modifier.weight(1f).testTag("push_offline_changes_btn")
                                        )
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
    }

    if (showPushOfflineSheet) {
        val currentOffline = offlineRepo
        var commitMsg by remember(pendingDiffs.size) {
            mutableStateOf("Update ${pendingDiffs.size} file(s) from offline mode")
        }
        GlassBottomSheet(
            onDismissRequest = { showPushOfflineSheet = false },
            title = "Pending Offline Changes"
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Remote conflict status banner
                when {
                    isCheckingConflict -> {
                        GlassCard(variant = GlassVariant.Thin) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.accent)
                                Text("Checking remote branch status...", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            }
                        }
                    }
                    conflictStatus is RemoteConflictStatus.UpToDate -> {
                        GlassCard(variant = GlassVariant.Tinted, tintColor = GitOpenGreen) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(IconsaxBroken.CloudCheck, contentDescription = null, tint = GitOpenGreen, modifier = Modifier.size(18.dp))
                                Text("Remote branch is up to date — safe to push cleanly.", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                            }
                        }
                    }
                    conflictStatus is RemoteConflictStatus.RemoteAhead -> {
                        val conflict = conflictStatus as RemoteConflictStatus.RemoteAhead
                        GlassCard(variant = GlassVariant.Tinted, tintColor = GitWarningAmber) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(IconsaxBroken.AlertCircle, contentDescription = null, tint = GitWarningAmber, modifier = Modifier.size(20.dp))
                                Column {
                                    Text("Remote branch has new commits!", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                    Text(
                                        "Local base ${conflict.localBaseSha.take(7)} vs Remote ${conflict.remoteHeadSha.take(7)}. Pushing will overwrite remote changes if forced.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        GlassCard(variant = GlassVariant.Thin) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(IconsaxBroken.CloudOff, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                                Text("Unable to verify remote status (check internet connection before pushing).", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            }
                        }
                    }
                }

                if (pendingDiffs.isEmpty()) {
                    GlassEmptyState(
                        icon = IconsaxBroken.Check,
                        title = "All changes synced",
                        subtitle = "No pending local changes remaining."
                    )
                } else {
                    pendingDiffs.forEach { diff ->
                        val typeColor = when (diff.changeType) {
                            OfflineChangeType.ADDED -> GitOpenGreen
                            OfflineChangeType.MODIFIED -> GitWarningAmber
                            OfflineChangeType.DELETED -> GitClosedRed
                        }
                        GlassCard(variant = GlassVariant.Thin) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GlassBadge(diff.changeType.name, typeColor)
                                Text(
                                    text = diff.path,
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "+${diff.additions} -${diff.deletions}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                                if (currentOffline != null) {
                                    GlassButton(
                                        onClick = {
                                            viewModel.revertPendingFile(owner, name, currentOffline.branch, diff.path)
                                        },
                                        style = GlassButtonStyle.Icon,
                                        icon = IconsaxBroken.Undo,
                                        contentDescription = "Revert ${diff.path}",
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                            if (diff.diffPreview.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = diff.diffPreview,
                                    style = CodeTextStyle,
                                    color = palette.textSecondary,
                                    maxLines = 8
                                )
                            }
                        }
                    }

                    GlassTextField(
                        value = commitMsg,
                        onValueChange = { commitMsg = it },
                        label = "Commit Message",
                        singleLine = false,
                        minLines = 2
                    )

                    val isConflict = conflictStatus is RemoteConflictStatus.RemoteAhead
                    GlassButton(
                        onClick = {
                            viewModel.pushPendingChanges(
                                owner = owner,
                                name = name,
                                commitMessage = commitMsg.trim(),
                                forceOverwrite = isConflict,
                                onPushed = { showPushOfflineSheet = false }
                            )
                        },
                        style = if (isConflict) GlassButtonStyle.Danger else GlassButtonStyle.Primary,
                        loading = isPushingOffline,
                        icon = IconsaxBroken.CloudUpload,
                        text = if (isConflict) "Force Push (Overwrite Remote)" else "Push ${pendingDiffs.size} Change(s)",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showRemoveOfflineConfirm) {
        val pendingCount = offlineRepo?.pendingCount ?: 0
        GlassDialog(
            onDismissRequest = { showRemoveOfflineConfirm = false },
            title = "Remove offline copy?",
            subtitle = "You have $pendingCount unpushed local change(s). Removing offline mode will permanently discard them.",
            confirmText = "Discard & Remove",
            confirmStyle = GlassButtonStyle.Danger,
            onConfirm = {
                showRemoveOfflineConfirm = false
                viewModel.removeOffline(owner, name)
            }
        )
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
