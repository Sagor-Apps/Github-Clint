package dev.sagor.gitx.ui.screens.inbox

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.NotificationItem
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.*
import dev.sagor.gitx.util.TimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    viewModel: InboxViewModel,
    onOpenRepo: (String, String) -> Unit,
    onOpenIssue: (String, String, Int) -> Unit,
    onOpenPr: (String, String, Int) -> Unit,
    onOpenReleases: (String, String) -> Unit,
    onOpenCommit: (String, String, String) -> Unit,
    onOpenActions: (String, String) -> Unit
) {
    val state by viewModel.notificationsState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val reasonFilter by viewModel.reasonFilter.collectAsStateWithLifecycle()
    val groupByRepo by viewModel.groupByRepo.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val pendingQueue by viewModel.pendingQueueCount.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current

    val reasons = listOf(
        "mention" to "Mentions",
        "review_requested" to "Review",
        "assign" to "Assigned",
        "ci_activity" to "CI",
        "author" to "Author"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Inbox",
            subtitle = if (pendingQueue > 0) "$pendingQueue offline action(s) queued" else "GitHub notifications",
            navigationIcon = null,
            actions = {
                GlassButton(
                    onClick = viewModel::toggleGroupByRepo,
                    style = if (groupByRepo) GlassButtonStyle.Tonal else GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Folder,
                    contentDescription = "Group by repository"
                )
                GlassButton(
                    onClick = viewModel::markAllRead,
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Check,
                    contentDescription = "Mark all read",
                    modifier = Modifier.testTag("inbox_mark_all_read")
                )
            }
        )

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassSegmentedControl(
                options = InboxFilterTab.entries.map { it.label },
                selectedIndex = InboxFilterTab.entries.indexOf(selectedTab),
                onSelect = { viewModel.selectTab(InboxFilterTab.entries[it]) }
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                reasons.forEach { (key, label) ->
                    GlassChip(
                        label = label,
                        selected = reasonFilter == key,
                        onClick = { viewModel.selectReason(key) }
                    )
                }
            }

            statusMsg?.let { msg ->
                GlassCard(variant = GlassVariant.Tinted, onClick = viewModel::clearStatus) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.loadNotifications(refresh = true) },
            modifier = Modifier.weight(1f)
        ) {
            when (val s = state) {
                is UiState.Loading -> Column(Modifier.padding(horizontal = 20.dp)) { GlassListSkeleton(count = 6) }
                is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadNotifications() })
                is UiState.Success -> {
                    if (s.data.isEmpty()) {
                        GlassEmptyState(
                            icon = IconsaxBroken.Notification,
                            title = "Inbox zero",
                            subtitle = "You're completely caught up with your notifications.",
                            actionLabel = "Refresh",
                            onAction = { viewModel.loadNotifications(refresh = true) }
                        )
                    } else if (groupByRepo) {
                        val grouped = s.data.groupBy { it.repoFullName }
                        LazyColumn(
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            grouped.forEach { (repoName, itemsList) ->
                                item(key = "hdr_$repoName") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(top = 6.dp)
                                    ) {
                                        GlassAvatar(
                                            url = itemsList.firstOrNull()?.repoOwnerAvatar,
                                            contentDescription = repoName,
                                            size = 24.dp
                                        )
                                        Text(
                                            text = repoName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary
                                        )
                                        GlassBadge("${itemsList.size}")
                                    }
                                }
                                itemsIndexed(itemsList, key = { idx, it -> "grp_${repoName}_${it.id}_$idx" }) { _, item ->
                                    NotificationGlassCard(
                                        item = item,
                                        onOpen = {
                                            viewModel.markRead(item)
                                            routeNotification(
                                                item = item,
                                                onOpenRepo = onOpenRepo,
                                                onOpenIssue = onOpenIssue,
                                                onOpenPr = onOpenPr,
                                                onOpenReleases = onOpenReleases,
                                                onOpenCommit = onOpenCommit,
                                                onOpenActions = onOpenActions
                                            )
                                        },
                                        onMarkRead = { viewModel.markRead(item) },
                                        onMarkDone = { viewModel.markDone(item) },
                                        onUnsubscribe = { viewModel.unsubscribe(item) }
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(s.data, key = { idx, it -> "${it.id}_$idx" }) { _, item ->
                                NotificationGlassCard(
                                    item = item,
                                    onOpen = {
                                        viewModel.markRead(item)
                                        routeNotification(
                                            item = item,
                                            onOpenRepo = onOpenRepo,
                                            onOpenIssue = onOpenIssue,
                                            onOpenPr = onOpenPr,
                                            onOpenReleases = onOpenReleases,
                                            onOpenCommit = onOpenCommit,
                                            onOpenActions = onOpenActions
                                        )
                                    },
                                    onMarkRead = { viewModel.markRead(item) },
                                    onMarkDone = { viewModel.markDone(item) },
                                    onUnsubscribe = { viewModel.unsubscribe(item) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationGlassCard(
    item: NotificationItem,
    onOpen: () -> Unit,
    onMarkRead: () -> Unit,
    onMarkDone: () -> Unit,
    onUnsubscribe: () -> Unit
) {
    val palette = LocalGlassPalette.current
    var showMenu by remember { mutableStateOf(false) }

    val (icon: ImageVector, tint) = when (item.subjectType) {
        "PullRequest" -> IconsaxBroken.GitPullRequest to GitMergedPurple
        "Issue" -> IconsaxBroken.IssueCircle to GitOpenGreen
        "Release" -> IconsaxBroken.Rocket to GitInfoCyan
        "Commit" -> IconsaxBroken.GitCommit to GitWarningAmber
        "CheckSuite" -> IconsaxBroken.Flash to GitClosedRed
        else -> IconsaxBroken.Notification to palette.accent
    }

    GlassCard(
        variant = if (item.unread) GlassVariant.Regular else GlassVariant.Thin,
        tintColor = if (item.unread) palette.accent else null,
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = item.subjectType,
                tint = tint,
                modifier = Modifier.padding(top = 2.dp).size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.repoFullName,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    GlassBadge(item.reason.replace('_', ' '), palette.accent)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (item.unread) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = TimeUtils.relativeTime(item.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
            Box {
                GlassButton(
                    onClick = { showMenu = true },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.MoreVertical,
                    contentDescription = "Notification actions",
                    modifier = Modifier.size(36.dp)
                )
                GlassMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    items = listOf(
                        GlassMenuItem("Mark as read", IconsaxBroken.Check, onClick = onMarkRead),
                        GlassMenuItem("Mark as done", IconsaxBroken.Archive, onClick = onMarkDone),
                        GlassMenuItem("Unsubscribe", IconsaxBroken.BellOff, onClick = onUnsubscribe)
                    )
                )
            }
        }
    }
}

private fun routeNotification(
    item: NotificationItem,
    onOpenRepo: (String, String) -> Unit,
    onOpenIssue: (String, String, Int) -> Unit,
    onOpenPr: (String, String, Int) -> Unit,
    onOpenReleases: (String, String) -> Unit,
    onOpenCommit: (String, String, String) -> Unit,
    onOpenActions: (String, String) -> Unit
) {
    val parts = item.repoFullName.split("/")
    if (parts.size != 2) return
    val (owner, name) = parts
    val tail = item.subjectUrl?.substringAfterLast("/")
    when (item.subjectType) {
        "Issue" -> {
            val num = tail?.toIntOrNull()
            if (num != null) onOpenIssue(owner, name, num) else onOpenRepo(owner, name)
        }
        "PullRequest" -> {
            val num = tail?.toIntOrNull()
            if (num != null) onOpenPr(owner, name, num) else onOpenRepo(owner, name)
        }
        "Release" -> onOpenReleases(owner, name)
        "Commit" -> {
            if (!tail.isNullOrBlank()) onOpenCommit(owner, name, tail) else onOpenRepo(owner, name)
        }
        "CheckSuite" -> onOpenActions(owner, name)
        else -> onOpenRepo(owner, name)
    }
}
