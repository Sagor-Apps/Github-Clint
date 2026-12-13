package dev.sagor.gitx.ui.screens.profile

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.AccountSession
import dev.sagor.gitx.domain.model.GitUser
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.common.ContributionHeatmap
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.screens.home.RepoCompactGlassCard
import dev.sagor.gitx.ui.theme.GitClosedRed
import dev.sagor.gitx.ui.theme.GitWarningAmber
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.LocalGlassPalette
import dev.sagor.gitx.util.IntentUtils.openExternalUrl
import dev.sagor.gitx.util.IntentUtils.shareText
import dev.sagor.gitx.util.TimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    username: String?,
    viewModel: ProfileViewModel,
    activeAccount: AccountSession?,
    isRootTab: Boolean,
    onBack: (() -> Unit)? = null,
    onOpenRepo: (String, String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenGist: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchAccount: () -> Unit
) {
    val targetUsername = username?.takeIf { it.isNotBlank() } ?: activeAccount?.login
    LaunchedEffect(targetUsername) {
        if (!targetUsername.isNullOrBlank()) viewModel.load(targetUsername)
    }

    val state by viewModel.state.collectAsStateWithLifecycle()
    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    var showEditSheet by rememberSaveable { mutableStateOf(false) }

    val tabs = listOf("Overview", "Repos", "Stars", "Followers", "Following", "Orgs", "Gists")

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = targetUsername ?: "Profile",
            navigationIcon = if (!isRootTab) IconsaxBroken.ArrowLeft else null,
            onNavigationClick = if (!isRootTab) onBack else null,
            actions = {
                if (isRootTab) {
                    GlassButton(
                        onClick = onSwitchAccount,
                        style = GlassButtonStyle.Icon,
                        icon = IconsaxBroken.Users,
                        contentDescription = "Switch Account"
                    )
                    GlassButton(
                        onClick = onOpenSettings,
                        style = GlassButtonStyle.Icon,
                        icon = IconsaxBroken.Settings,
                        contentDescription = "Settings",
                        modifier = Modifier.testTag("profile_settings_btn")
                    )
                }
            }
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.load(targetUsername, forceRefresh = true) },
            modifier = Modifier.weight(1f)
        ) {
            when (val s = state) {
                is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
                is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.load(targetUsername, forceRefresh = true) })
                is UiState.Success -> {
                    val bundle = s.data
                    val user = bundle.user
                    val isMe = viewModel.isOwnProfile(user.login)

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = if (isRootTab) 120.dp else 40.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                    statusMsg?.let { msg ->
                        item {
                            GlassCard(variant = GlassVariant.Tinted, onClick = viewModel::clearStatus) {
                                Text(msg, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                            }
                        }
                    }

                    // Banner Glass Header Card
                    item {
                        GlassCard(variant = GlassVariant.Regular) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassAvatar(url = user.avatarUrl, contentDescription = user.login, size = 72.dp)
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user.name.ifBlank { user.login },
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "@${user.login} · ${user.type}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary
                                    )
                                    if (user.statusMessage.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        GlassBadge("${user.statusEmoji} ${user.statusMessage}".trim())
                                    }
                                }
                            }

                            if (user.bio.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Text(user.bio, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                            }

                            Spacer(Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (user.company.isNotBlank()) {
                                    MetaLine(IconsaxBroken.Building, user.company)
                                }
                                if (user.location.isNotBlank()) {
                                    MetaLine(IconsaxBroken.Globe, user.location)
                                }
                                if (user.blog.isNotBlank()) {
                                    MetaLine(IconsaxBroken.Link, user.blog) {
                                        val url = if (user.blog.startsWith("http")) user.blog else "https://${user.blog}"
                                        context.openExternalUrl(url)
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                ProfileStat("Followers", user.followers) { viewModel.selectTab(3) }
                                ProfileStat("Following", user.following) { viewModel.selectTab(4) }
                                ProfileStat("Repos", user.publicRepos) { viewModel.selectTab(1) }
                                ProfileStat("Gists", user.publicGists) { viewModel.selectTab(6) }
                            }

                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isMe) {
                                    GlassButton(
                                        onClick = { showEditSheet = true },
                                        style = GlassButtonStyle.Tonal,
                                        icon = IconsaxBroken.Edit,
                                        text = "Edit Profile",
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    GlassButton(
                                        onClick = viewModel::toggleFollow,
                                        style = if (bundle.isFollowing) GlassButtonStyle.Secondary else GlassButtonStyle.Primary,
                                        icon = IconsaxBroken.User,
                                        text = if (bundle.isFollowing) "Unfollow" else "Follow",
                                        modifier = Modifier.weight(1f)
                                    )
                                    GlassButton(
                                        onClick = viewModel::toggleBlock,
                                        style = if (bundle.isBlocked) GlassButtonStyle.Danger else GlassButtonStyle.Icon,
                                        icon = IconsaxBroken.Slash,
                                        contentDescription = if (bundle.isBlocked) "Unblock" else "Block"
                                    )
                                }
                                GlassButton(
                                    onClick = {
                                        val url = user.htmlUrl.ifBlank { "https://github.com/${user.login}" }
                                        context.shareText(url, "Share Profile")
                                    },
                                    style = GlassButtonStyle.Icon,
                                    icon = IconsaxBroken.Share,
                                    contentDescription = "Share Profile"
                                )
                            }
                        }
                    }

                    // Tabs
                    item {
                        GlassTabRow(
                            tabs = tabs,
                            selectedIndex = selectedTab,
                            onSelect = viewModel::selectTab
                        )
                    }

                    when (selectedTab) {
                        0 -> { // Overview
                            item {
                                ContributionHeatmap(
                                    totalContributions = bundle.contributionCalendar.totalContributions,
                                    weeks = bundle.contributionCalendar.weeks,
                                    currentStreak = bundle.contributionCalendar.currentStreak,
                                    longestStreak = bundle.contributionCalendar.longestStreak,
                                    selectedYear = selectedYear,
                                    availableYears = viewModel.availableYears,
                                    onYearChange = viewModel::selectYear
                                )
                            }
                            if (bundle.pinnedRepos.isNotEmpty()) {
                                item {
                                    Text(
                                        "Pinned Repositories",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary
                                    )
                                }
                                itemsIndexed(bundle.pinnedRepos, key = { idx, it -> "pin_${it.id}_$idx" }) { _, repo ->
                                    RepoCompactGlassCard(repo) { onOpenRepo(repo.ownerLogin, repo.name) }
                                }
                            } else {
                                item {
                                    Text("Popular Repositories", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                }
                                itemsIndexed(bundle.repos.take(5), key = { idx, it -> "pop_${it.id}_$idx" }) { _, repo ->
                                    RepoCompactGlassCard(repo) { onOpenRepo(repo.ownerLogin, repo.name) }
                                }
                            }
                        }
                        1 -> { // Repos
                            if (bundle.repos.isEmpty()) {
                                item { GlassEmptyState(IconsaxBroken.Folder, "No repositories", "This account has no public repositories.") }
                            } else {
                                itemsIndexed(bundle.repos, key = { idx, it -> "r_${it.id}_$idx" }) { _, repo ->
                                    RepoCompactGlassCard(repo) { onOpenRepo(repo.ownerLogin, repo.name) }
                                }
                            }
                        }
                        2 -> { // Stars
                            if (bundle.starred.isEmpty()) {
                                item { GlassEmptyState(IconsaxBroken.Star, "No starred repositories", "Starred repositories will appear here.") }
                            } else {
                                itemsIndexed(bundle.starred, key = { idx, it -> "s_${it.id}_$idx" }) { _, repo ->
                                    RepoCompactGlassCard(repo) { onOpenRepo(repo.ownerLogin, repo.name) }
                                }
                            }
                        }
                        3 -> { // Followers
                            if (bundle.followers.isEmpty()) {
                                item { GlassEmptyState(IconsaxBroken.Users, "No followers yet", "Followers will appear here.") }
                            } else {
                                itemsIndexed(bundle.followers, key = { idx, it -> "flr_${it.id}_$idx" }) { _, u ->
                                    UserGlassCard(u) { onOpenProfile(u.login) }
                                }
                            }
                        }
                        4 -> { // Following
                            if (bundle.following.isEmpty()) {
                                item { GlassEmptyState(IconsaxBroken.Users, "Not following anyone", "Accounts followed will appear here.") }
                            } else {
                                itemsIndexed(bundle.following, key = { idx, it -> "flg_${it.id}_$idx" }) { _, u ->
                                    UserGlassCard(u) { onOpenProfile(u.login) }
                                }
                            }
                        }
                        5 -> { // Orgs
                            if (bundle.orgs.isEmpty()) {
                                item { GlassEmptyState(IconsaxBroken.Building, "No organizations", "Public organization memberships appear here.") }
                            } else {
                                itemsIndexed(bundle.orgs, key = { idx, it -> "org_${it.id}_$idx" }) { _, org ->
                                    UserGlassCard(org) { onOpenProfile(org.login) }
                                }
                            }
                        }
                        6 -> { // Gists
                            if (bundle.gists.isEmpty()) {
                                item { GlassEmptyState(IconsaxBroken.Code, "No public gists", "Shared code snippets appear here.") }
                            } else {
                                itemsIndexed(bundle.gists, key = { idx, it -> "g_${it.id}_$idx" }) { _, gist ->
                                    GlassCard(variant = GlassVariant.Thin, onClick = { onOpenGist(gist.id) }) {
                                        Text(
                                            text = gist.files.firstOrNull()?.filename ?: gist.id,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.textPrimary
                                        )
                                        if (gist.description.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(gist.description, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 2)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "${gist.files.size} file(s) · ${TimeUtils.relativeTime(gist.updatedAt)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showEditSheet) {
                    var name by remember { mutableStateOf(user.name) }
                    var bio by remember { mutableStateOf(user.bio) }
                    var company by remember { mutableStateOf(user.company) }
                    var location by remember { mutableStateOf(user.location) }
                    var blog by remember { mutableStateOf(user.blog) }
                    GlassBottomSheet(onDismissRequest = { showEditSheet = false }, title = "Edit Profile") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 480.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            GlassTextField(value = name, onValueChange = { name = it }, label = "Display Name")
                            Spacer(Modifier.height(8.dp))
                            GlassTextField(value = bio, onValueChange = { bio = it }, label = "Bio", singleLine = false, minLines = 2, maxLines = 4)
                            Spacer(Modifier.height(8.dp))
                            GlassTextField(value = company, onValueChange = { company = it }, label = "Company")
                            Spacer(Modifier.height(8.dp))
                            GlassTextField(value = location, onValueChange = { location = it }, label = "Location")
                            Spacer(Modifier.height(8.dp))
                            GlassTextField(value = blog, onValueChange = { blog = it }, label = "Website / Blog")
                            Spacer(Modifier.height(14.dp))
                            GlassButton(
                                onClick = {
                                    viewModel.updateOwnProfile(name, bio, company, location, blog) {
                                        showEditSheet = false
                                    }
                                },
                                style = GlassButtonStyle.Primary,
                                text = "Save Profile",
                                modifier = Modifier.fillMaxWidth()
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
private fun MetaLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    onClick: (() -> Unit)? = null
) {
    val palette = LocalGlassPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    ) {
        Icon(icon, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = if (onClick != null) palette.accent else palette.textSecondary)
    }
}

@Composable
private fun ProfileStat(label: String, value: Int, onClick: () -> Unit) {
    val palette = LocalGlassPalette.current
    GlassCard(variant = GlassVariant.Thin, onClick = onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value.toString(), style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        }
    }
}

@Composable
private fun UserGlassCard(user: GitUser, onClick: () -> Unit) {
    val palette = LocalGlassPalette.current
    GlassCard(variant = GlassVariant.Thin, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassAvatar(url = user.avatarUrl, contentDescription = user.login, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("@${user.login}", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                if (user.type.isNotBlank()) {
                    Text(user.type, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                }
            }
            Icon(IconsaxBroken.ChevronRight, contentDescription = null, tint = palette.textMuted)
        }
    }
}
