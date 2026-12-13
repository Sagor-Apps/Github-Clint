package dev.sagor.gitx.ui.screens.explore

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.screens.home.RepoCompactGlassCard
import dev.sagor.gitx.ui.theme.*
import dev.sagor.gitx.util.TimeUtils

@Composable
fun ExploreScreen(
    initialQuery: String,
    viewModel: ExploreViewModel,
    onBack: () -> Unit,
    onOpenRepo: (String, String) -> Unit,
    onOpenCodeFile: (String, String, String, String) -> Unit,
    onOpenIssue: (String, String, Int) -> Unit,
    onOpenPr: (String, String, Int) -> Unit,
    onOpenProfile: (String) -> Unit
) {
    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) viewModel.executeSearch(initialQuery)
    }

    val query by viewModel.query.collectAsStateWithLifecycle()
    val tab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()
    val reposState by viewModel.reposState.collectAsStateWithLifecycle()
    val codeState by viewModel.codeState.collectAsStateWithLifecycle()
    val issuesState by viewModel.issuesState.collectAsStateWithLifecycle()
    val usersState by viewModel.usersState.collectAsStateWithLifecycle()
    val commitsState by viewModel.commitsState.collectAsStateWithLifecycle()
    val currentLang by viewModel.languageFilter.collectAsStateWithLifecycle()
    val currentStars by viewModel.minStars.collectAsStateWithLifecycle()
    val currentLicense by viewModel.licenseFilter.collectAsStateWithLifecycle()
    val currentSort by viewModel.sortOption.collectAsStateWithLifecycle()

    val palette = LocalGlassPalette.current
    var showFilterSheet by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Explore & Search",
            onNavigationClick = onBack,
            actions = {
                GlassButton(
                    onClick = { showFilterSheet = true },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Filter,
                    contentDescription = "Search Filters"
                )
            }
        )

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassSearchBar(
                query = query,
                onQueryChange = viewModel::setQuery,
                placeholder = "Search repos, code, users, issues...",
                onSearch = { viewModel.executeSearch() },
                trailingAction = {
                    GlassButton(
                        onClick = { viewModel.executeSearch() },
                        style = GlassButtonStyle.Tonal,
                        text = "Go",
                        modifier = Modifier.testTag("explore_go_button")
                    )
                }
            )

            // Quick shortcuts: Trending & Good first issues
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassChip(
                    label = "Trending Weekly",
                    icon = IconsaxBroken.Sparkles,
                    onClick = { viewModel.selectTab(ExploreTab.REPOS); viewModel.loadTrending(7) }
                )
                GlassChip(
                    label = "Trending Today",
                    icon = IconsaxBroken.Flash,
                    onClick = { viewModel.selectTab(ExploreTab.REPOS); viewModel.loadTrending(1) }
                )
                GlassChip(
                    label = "Good First Issues",
                    icon = IconsaxBroken.IssueCircle,
                    onClick = viewModel::loadGoodFirstIssues
                )
            }

            // 7 Search Tabs
            GlassTabRow(
                tabs = ExploreTab.entries.map { it.label },
                selectedIndex = ExploreTab.entries.indexOf(tab),
                onSelect = { viewModel.selectTab(ExploreTab.entries[it]) }
            )

            if (history.isNotEmpty() && query.isBlank()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recent:", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                    history.take(6).forEach { item ->
                        GlassChip(label = item, onClick = { viewModel.executeSearch(item) })
                    }
                    GlassChip(label = "Clear", icon = IconsaxBroken.Trash, onClick = viewModel::clearHistory)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Box(modifier = Modifier.weight(1f)) {
            when (tab) {
                ExploreTab.REPOS, ExploreTab.TOPICS -> {
                    when (val s = reposState) {
                        is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
                        is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.executeSearch() })
                        is UiState.Success -> {
                            if (s.data.isEmpty()) {
                                GlassEmptyState(IconsaxBroken.Search, "No repositories found", "Try broadening your search terms or filters.")
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 90.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    itemsIndexed(s.data, key = { idx, it -> "${it.id}_$idx" }) { _, repo ->
                                        RepoCompactGlassCard(repo) {
                                            onOpenRepo(repo.ownerLogin, repo.name)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                ExploreTab.CODE -> {
                    when (val s = codeState) {
                        is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
                        is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.executeSearch() })
                        is UiState.Success -> {
                            if (s.data.isEmpty()) {
                                GlassEmptyState(IconsaxBroken.Code, "Search GitHub Code", "Enter a query above and tap Go to find matching source files.")
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 90.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    itemsIndexed(s.data, key = { idx, it -> "${it.repository.fullName}_${it.path}_${it.sha}_$idx" }) { _, code ->
                                        GlassCard(
                                            variant = GlassVariant.Thin,
                                            onClick = {
                                                onOpenCodeFile(
                                                    code.repository.owner.login,
                                                    code.repository.name,
                                                    code.repository.defaultBranch.ifBlank { "main" },
                                                    code.path
                                                )
                                            }
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(IconsaxBroken.FileCode, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                                Text(code.name, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(code.path, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily), color = palette.textSecondary)
                                            Text(code.repository.fullName, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                ExploreTab.ISSUES -> {
                    when (val s = issuesState) {
                        is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
                        is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.executeSearch() })
                        is UiState.Success -> {
                            if (s.data.isEmpty()) {
                                GlassEmptyState(IconsaxBroken.IssueCircle, "No matching issues or PRs", "Try another query or tap Good First Issues.")
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 90.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    itemsIndexed(s.data, key = { idx, it -> "${it.id}_$idx" }) { _, issue ->
                                        GlassCard(
                                            variant = GlassVariant.Thin,
                                            onClick = {
                                                val parts = issue.repoFullName.split("/")
                                                if (parts.size == 2) {
                                                    if (issue.isPullRequest) onOpenPr(parts[0], parts[1], issue.number)
                                                    else onOpenIssue(parts[0], parts[1], issue.number)
                                                }
                                            }
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(
                                                    imageVector = if (issue.isPullRequest) IconsaxBroken.GitPullRequest else IconsaxBroken.IssueCircle,
                                                    contentDescription = null,
                                                    tint = if (issue.state == "open") GitOpenGreen else GitClosedRed,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text("${issue.repoFullName} #${issue.number}", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(issue.title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 2)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                ExploreTab.USERS, ExploreTab.ORGS -> {
                    when (val s = usersState) {
                        is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
                        is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.executeSearch() })
                        is UiState.Success -> {
                            if (s.data.isEmpty()) {
                                GlassEmptyState(IconsaxBroken.Users, "No accounts found", "Try searching a developer handle or organization.")
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 90.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    itemsIndexed(s.data, key = { idx, it -> "${it.id}_$idx" }) { _, u ->
                                        GlassCard(variant = GlassVariant.Thin, onClick = { onOpenProfile(u.login) }) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                GlassAvatar(url = u.avatarUrl, contentDescription = u.login, size = 40.dp)
                                                Spacer(Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("@${u.login}", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                                    if (u.type.isNotBlank()) {
                                                        Text(u.type, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                                    }
                                                }
                                                Icon(IconsaxBroken.ChevronRight, contentDescription = null, tint = palette.textMuted)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                ExploreTab.COMMITS -> {
                    when (val s = commitsState) {
                        is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
                        is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.executeSearch() })
                        is UiState.Success -> {
                            if (s.data.isEmpty()) {
                                GlassEmptyState(IconsaxBroken.GitCommit, "Search Commits", "Enter commit keywords above and tap Go.")
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 90.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    itemsIndexed(s.data, key = { idx, it -> "${it.sha}_$idx" }) { _, commit ->
                                        GlassCard(variant = GlassVariant.Thin) {
                                            Text(
                                                text = commit.message.lines().firstOrNull().orEmpty(),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = palette.textPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                GlassBadge(commit.shortSha, palette.accent)
                                                Text("${commit.authorName} · ${TimeUtils.relativeTime(commit.date)}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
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

    if (showFilterSheet) {
        var lang by remember { mutableStateOf(currentLang) }
        var stars by remember { mutableStateOf(currentStars.toString()) }
        var license by remember { mutableStateOf(currentLicense) }
        var sort by remember { mutableStateOf(currentSort) }
        GlassBottomSheet(onDismissRequest = { showFilterSheet = false }, title = "Advanced Search Filters") {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                GlassTextField(value = lang, onValueChange = { lang = it }, label = "Language (e.g. Kotlin, Rust)", placeholder = "Any")
                Spacer(Modifier.height(10.dp))
                GlassTextField(value = stars, onValueChange = { stars = it.filter(Char::isDigit) }, label = "Minimum Stars", placeholder = "0")
                Spacer(Modifier.height(10.dp))
                GlassTextField(value = license, onValueChange = { license = it }, label = "License (e.g. mit, apache-2.0)", placeholder = "Any")
                Spacer(Modifier.height(10.dp))
                Text("Sort By", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("stars" to "Stars", "forks" to "Forks", "updated" to "Updated").forEach { (k, l) ->
                        GlassChip(label = l, selected = sort == k, onClick = { sort = k })
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton(
                        onClick = {
                            viewModel.applyFilters("", 0, "", "stars")
                            showFilterSheet = false
                        },
                        style = GlassButtonStyle.Secondary,
                        text = "Reset",
                        modifier = Modifier.weight(1f)
                    )
                    GlassButton(
                        onClick = {
                            viewModel.applyFilters(lang.trim(), stars.toIntOrNull() ?: 0, license.trim(), sort)
                            showFilterSheet = false
                        },
                        style = GlassButtonStyle.Primary,
                        text = "Apply",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
