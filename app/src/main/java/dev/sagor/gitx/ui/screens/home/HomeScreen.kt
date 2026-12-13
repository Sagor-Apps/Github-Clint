package dev.sagor.gitx.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.data.local.room.OfflineRepoEntity
import dev.sagor.gitx.domain.model.AccountSession
import dev.sagor.gitx.domain.model.Repository
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.common.ContributionHeatmap
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.*
import dev.sagor.gitx.util.TimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    activeAccount: AccountSession?,
    onOpenRepo: (String, String) -> Unit,
    onOpenIssue: (String, String, Int) -> Unit,
    onOpenPr: (String, String, Int) -> Unit,
    onOpenExplore: () -> Unit,
    onOpenGists: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchAccount: () -> Unit,
    onCreateRepoClick: () -> Unit
) {
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val sectionOrder by viewModel.sectionOrder.collectAsStateWithLifecycle()
    val offlineReposMap by viewModel.offlineReposMap.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    var showCustomizeSheet by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Greeting Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassAvatar(
                url = activeAccount?.avatarUrl,
                contentDescription = activeAccount?.login,
                size = 46.dp,
                modifier = Modifier.clickable(onClick = onSwitchAccount)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Welcome back,",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Text(
                    text = activeAccount?.name?.ifBlank { activeAccount.login } ?: "Developer",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            GlassButton(
                onClick = onOpenExplore,
                style = GlassButtonStyle.Icon,
                icon = IconsaxBroken.Search,
                contentDescription = "Explore & Search",
                modifier = Modifier.testTag("home_search_btn")
            )
            Spacer(Modifier.width(8.dp))
            GlassButton(
                onClick = { showCustomizeSheet = true },
                style = GlassButtonStyle.Icon,
                icon = IconsaxBroken.Sort,
                contentDescription = "Customize Home"
            )
            Spacer(Modifier.width(8.dp))
            GlassButton(
                onClick = onOpenSettings,
                style = GlassButtonStyle.Icon,
                icon = IconsaxBroken.Settings,
                contentDescription = "Settings",
                modifier = Modifier.testTag("home_settings_btn")
            )
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.loadDashboard(refresh = true) },
            modifier = Modifier.weight(1f)
        ) {
            when (val s = uiState) {
                is UiState.Loading -> {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        GlassListSkeleton(count = 5, itemHeight = 110.dp)
                    }
                }
                is UiState.Error -> {
                    GlassErrorState(
                        message = s.message,
                        onRetry = { viewModel.loadDashboard() }
                    )
                }
                is UiState.Success -> {
                    val data = s.data
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        sectionOrder.forEach { section ->
                            when (section) {
                                "contrib" -> item(key = "contrib") {
                                    ContributionHeatmap(
                                        totalContributions = data.contributionCalendar.totalContributions,
                                        weeks = data.contributionCalendar.weeks,
                                        currentStreak = data.contributionCalendar.currentStreak,
                                        longestStreak = data.contributionCalendar.longestStreak,
                                        selectedYear = selectedYear,
                                        availableYears = viewModel.availableYears,
                                        onYearChange = viewModel::selectYear
                                    )
                                }
                                "quick" -> item(key = "quick") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        GlassChip(
                                            label = "New Repo",
                                            icon = IconsaxBroken.Add,
                                            selected = true,
                                            onClick = onCreateRepoClick
                                        )
                                        GlassChip(
                                            label = "Explore",
                                            icon = IconsaxBroken.Globe,
                                            onClick = onOpenExplore
                                        )
                                        GlassChip(
                                            label = "Gists",
                                            icon = IconsaxBroken.Code,
                                            onClick = onOpenGists
                                        )
                                        GlassChip(
                                            label = "Settings",
                                            icon = IconsaxBroken.Settings,
                                            onClick = onOpenSettings
                                        )
                                    }
                                }
                                "pinned" -> if (data.pinnedRepos.isNotEmpty()) {
                                    item(key = "pinned") {
                                        SectionHeader("Pinned Repositories")
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            data.pinnedRepos.forEach { repo ->
                                                PinnedRepoGlassCard(
                                                    repo = repo,
                                                    offlineRepo = offlineReposMap[repo.fullName],
                                                    onClick = { onOpenRepo(repo.ownerLogin, repo.name) }
                                                )
                                            }
                                        }
                                    }
                                }
                                "recent" -> if (data.recentRepos.isNotEmpty()) {
                                    item(key = "recent_hdr") { SectionHeader("Recent Repositories") }
                                    itemsIndexed(data.recentRepos.take(4), key = { idx, it -> "rec_${it.id}_$idx" }) { _, repo ->
                                        RepoCompactGlassCard(
                                            repo = repo,
                                            offlineRepo = offlineReposMap[repo.fullName]
                                        ) {
                                            onOpenRepo(repo.ownerLogin, repo.name)
                                        }
                                    }
                                }
                                "assigned" -> if (data.assignedIssues.isNotEmpty()) {
                                    item(key = "assigned_hdr") { SectionHeader("Assigned Issues") }
                                    itemsIndexed(data.assignedIssues.take(5), key = { idx, it -> "iss_${it.id}_$idx" }) { _, issue ->
                                        GlassCard(
                                            variant = GlassVariant.Thin,
                                            onClick = {
                                                val parts = issue.repoFullName.split("/")
                                                if (parts.size == 2) onOpenIssue(parts[0], parts[1], issue.number)
                                            }
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = IconsaxBroken.IssueCircle,
                                                    contentDescription = null,
                                                    tint = GitOpenGreen,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "${issue.repoFullName} #${issue.number}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = palette.textSecondary
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = issue.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = palette.textPrimary,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                }
                                "reviews" -> if (data.reviewRequests.isNotEmpty()) {
                                    item(key = "reviews_hdr") { SectionHeader("PRs Awaiting Your Review") }
                                    itemsIndexed(data.reviewRequests.take(5), key = { idx, it -> "rev_${it.id}_$idx" }) { _, pr ->
                                        GlassCard(
                                            variant = GlassVariant.Thin,
                                            onClick = {
                                                val parts = pr.repoFullName.split("/")
                                                if (parts.size == 2) onOpenPr(parts[0], parts[1], pr.number)
                                            }
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = IconsaxBroken.GitPullRequest,
                                                    contentDescription = null,
                                                    tint = GitMergedPurple,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "${pr.repoFullName} #${pr.number}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = palette.textSecondary
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = pr.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = palette.textPrimary,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                }
                                "activity" -> if (data.activityFeed.isNotEmpty()) {
                                    item(key = "activity_hdr") { SectionHeader("Recent Activity") }
                                    itemsIndexed(data.activityFeed.take(10), key = { idx, it -> "act_${it.id}_$idx" }) { _, ev ->
                                        GlassCard(
                                            variant = GlassVariant.Thin,
                                            onClick = {
                                                val parts = ev.repoName.split("/")
                                                if (parts.size == 2) onOpenRepo(parts[0], parts[1])
                                            }
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                GlassAvatar(url = ev.actorAvatarUrl, contentDescription = ev.actorLogin, size = 32.dp)
                                                Spacer(Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "@${ev.actorLogin} · ${ev.summary}",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = palette.textPrimary,
                                                        maxLines = 2
                                                    )
                                                    Text(
                                                        text = TimeUtils.relativeTime(ev.createdAt),
                                                        style = MaterialTheme.typography.bodySmall,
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
                }
            }
        }
    }

    if (showCustomizeSheet) {
        val allSections = listOf(
            "contrib" to "Contribution Graph",
            "quick" to "Quick Actions",
            "pinned" to "Pinned Repos",
            "recent" to "Recent Repos",
            "assigned" to "Assigned Issues",
            "reviews" to "PR Review Requests",
            "activity" to "Activity Feed"
        )
        GlassBottomSheet(
            onDismissRequest = { showCustomizeSheet = false },
            title = "Customize Dashboard Sections"
        ) {
            allSections.forEach { (key, label) ->
                val enabled = key in sectionOrder
                GlassListItem(
                    title = label,
                    trailing = {
                        GlassSwitch(
                            checked = enabled,
                            onCheckedChange = { check ->
                                val next = if (check) sectionOrder + key else sectionOrder - key
                                viewModel.updateSectionOrder(next)
                            }
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    val palette = LocalGlassPalette.current
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        color = palette.textPrimary
    )
}

@Composable
private fun PinnedRepoGlassCard(
    repo: Repository,
    offlineRepo: OfflineRepoEntity? = null,
    onClick: () -> Unit
) {
    val palette = LocalGlassPalette.current
    GlassCard(
        variant = GlassVariant.Regular,
        onClick = onClick,
        modifier = Modifier.width(240.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GlassAvatar(url = repo.ownerAvatarUrl, contentDescription = repo.ownerLogin, size = 24.dp)
            Text(
                text = repo.fullName,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (offlineRepo != null) {
                GlassBadge("Offline", GitOpenGreen)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = repo.name,
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (repo.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = repo.description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repo.language?.let { lang ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(languageColor(lang))
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(lang, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(IconsaxBroken.Star, contentDescription = null, tint = GitWarningAmber, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text(repo.stargazersCount.toString(), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            }
            if (offlineRepo != null && offlineRepo.pendingCount > 0) {
                GlassBadge("${offlineRepo.pendingCount} pending", GitWarningAmber)
            }
        }
    }
}

@Composable
fun RepoCompactGlassCard(
    repo: Repository,
    offlineRepo: OfflineRepoEntity? = null,
    onClick: () -> Unit
) {
    val palette = LocalGlassPalette.current
    GlassCard(
        variant = GlassVariant.Thin,
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassAvatar(url = repo.ownerAvatarUrl, contentDescription = repo.ownerLogin, size = 34.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = repo.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (repo.isPrivate) {
                        GlassBadge("Private", GitWarningAmber)
                    }
                    if (repo.isArchived) {
                        GlassBadge("Archived", GitDraftGray)
                    }
                    if (offlineRepo != null) {
                        GlassBadge("Offline", GitOpenGreen)
                    }
                    if (offlineRepo != null && offlineRepo.pendingCount > 0) {
                        GlassBadge("${offlineRepo.pendingCount} pending", GitWarningAmber)
                    }
                }
                if (repo.description.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = repo.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            repo.language?.let { lang ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(languageColor(lang)))
                    Spacer(Modifier.width(5.dp))
                    Text(lang, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(IconsaxBroken.Star, contentDescription = null, tint = GitWarningAmber, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("${repo.stargazersCount}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(IconsaxBroken.GitFork, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("${repo.forksCount}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            }
            if (repo.updatedAt.isNotBlank()) {
                Text(
                    text = TimeUtils.relativeTime(repo.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
        }
    }
}
