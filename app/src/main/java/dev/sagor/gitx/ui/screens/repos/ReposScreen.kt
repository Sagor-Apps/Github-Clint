package dev.sagor.gitx.ui.screens.repos

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.Repository
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.screens.home.RepoCompactGlassCard
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.LocalGlassPalette
import dev.sagor.gitx.util.IntentUtils.shareText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReposScreen(
    viewModel: ReposViewModel,
    onOpenRepo: (String, String) -> Unit
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val sort by viewModel.sortOption.collectAsStateWithLifecycle()
    val visibility by viewModel.visibilityFilter.collectAsStateWithLifecycle()
    val langFilter by viewModel.languageFilter.collectAsStateWithLifecycle()
    val isGrid by viewModel.isGridView.collectAsStateWithLifecycle()
    val reposState by viewModel.reposState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val starredLists by viewModel.starredLists.collectAsStateWithLifecycle()
    val offlineRepoMetaMap by viewModel.offlineRepoMetaMap.collectAsStateWithLifecycle()

    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val gridState = rememberSaveable(saver = LazyGridState.Saver) { LazyGridState() }

    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var showListsSheet by rememberSaveable { mutableStateOf(false) }

    val offlineCount = offlineRepoMetaMap.size
    val tabs = listOf(
        "mine" to "Mine",
        "starred" to "Starred",
        "offline" to if (offlineCount > 0) "Offline ($offlineCount)" else "Offline",
        "watching" to "Watching",
        "orgs" to "Orgs",
        "forks" to "Forks",
        "archived" to "Archived"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Repositories",
            navigationIcon = null,
            actions = {
                GlassButton(
                    onClick = { showListsSheet = true },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Bookmark,
                    contentDescription = "Starred Lists"
                )
                GlassButton(
                    onClick = viewModel::toggleGridView,
                    style = GlassButtonStyle.Icon,
                    icon = if (isGrid) IconsaxBroken.ListView else IconsaxBroken.Grid,
                    contentDescription = "Toggle Grid/List"
                )
                GlassButton(
                    onClick = { showCreateDialog = true },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Add,
                    contentDescription = "Create Repository",
                    modifier = Modifier.testTag("create_repo_button")
                )
            }
        )

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassSearchBar(
                query = query,
                onQueryChange = viewModel::updateSearch,
                placeholder = "Filter repositories...",
                trailingAction = {
                    GlassButton(
                        onClick = { showFilterSheet = true },
                        style = GlassButtonStyle.Icon,
                        icon = IconsaxBroken.Filter,
                        contentDescription = "Sort and filter",
                        modifier = Modifier.size(36.dp)
                    )
                }
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEach { (key, label) ->
                    GlassChip(
                        label = label,
                        icon = if (key == "offline") IconsaxBroken.CloudCheck else null,
                        selected = selectedTab == key,
                        onClick = { viewModel.selectTab(key) }
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.loadRepos(refresh = true) },
            modifier = Modifier.weight(1f)
        ) {
            when (val s = reposState) {
                is UiState.Loading -> Column(Modifier.padding(horizontal = 20.dp)) {
                    GlassListSkeleton(count = 6)
                }
                is UiState.Error -> GlassErrorState(
                    message = s.message,
                    onRetry = { viewModel.loadRepos() }
                )
                is UiState.Success -> {
                    val filtered = remember(s.data, query, sort, visibility, langFilter) {
                        s.data
                            .filter { r ->
                                (query.isBlank() || r.fullName.contains(query, true) || r.description.contains(query, true)) &&
                                    (visibility == "all" || (visibility == "private" && r.isPrivate) || (visibility == "public" && !r.isPrivate)) &&
                                    (langFilter == null || r.language.equals(langFilter, true))
                            }
                            .let { list ->
                                when (sort) {
                                    "stars" -> list.sortedByDescending { it.stargazersCount }
                                    "name" -> list.sortedBy { it.name.lowercase() }
                                    "size" -> list.sortedByDescending { it.sizeKb }
                                    else -> list.sortedByDescending { it.updatedAt }
                                }
                            }
                    }

                    if (filtered.isEmpty()) {
                        GlassEmptyState(
                            icon = if (selectedTab == "offline") IconsaxBroken.CloudOff else IconsaxBroken.Folder,
                            title = if (selectedTab == "offline") "No offline repositories" else "No repositories match",
                            subtitle = if (selectedTab == "offline") {
                                "Open a repository and enable Available Offline to browse and edit without internet."
                            } else {
                                "Try adjusting filters or create a new repository."
                            },
                            actionLabel = if (selectedTab == "offline") null else "Create Repository",
                            onAction = if (selectedTab == "offline") null else ({ showCreateDialog = true })
                        )
                    } else if (isGrid) {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(170.dp),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(filtered, key = { idx, it -> "g_${it.id}_$idx" }) { _, repo ->
                                RepoCompactGlassCard(
                                    repo = repo,
                                    offlineRepo = offlineRepoMetaMap[repo.fullName]
                                ) {
                                    onOpenRepo(repo.ownerLogin, repo.name)
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(filtered, key = { idx, it -> "l_${it.id}_$idx" }) { _, repo ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    RepoCompactGlassCard(
                                        repo = repo,
                                        offlineRepo = offlineRepoMetaMap[repo.fullName]
                                    ) {
                                        onOpenRepo(repo.ownerLogin, repo.name)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        GlassChip(
                                            label = "Star",
                                            icon = IconsaxBroken.Star,
                                            onClick = { viewModel.quickStar(repo) }
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        GlassChip(
                                            label = "Share",
                                            icon = IconsaxBroken.Share,
                                            onClick = {
                                                context.shareText(
                                                    repo.htmlUrl.ifBlank { "https://github.com/${repo.fullName}" },
                                                    "Share Repository"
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

    if (showFilterSheet) {
        val availableLanguages = (reposState as? UiState.Success)?.data
            ?.mapNotNull { it.language }?.distinct()?.sorted() ?: emptyList()
        GlassBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            title = "Sort & Filter"
        ) {
            Text("Sort By", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("updated" to "Updated", "stars" to "Stars", "name" to "Name", "size" to "Size").forEach { (k, l) ->
                    GlassChip(label = l, selected = sort == k, onClick = { viewModel.updateSort(k) })
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Visibility", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to "All", "public" to "Public", "private" to "Private").forEach { (k, l) ->
                    GlassChip(label = l, selected = visibility == k, onClick = { viewModel.updateVisibility(k) })
                }
            }
            if (availableLanguages.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text("Language", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassChip(label = "Any", selected = langFilter == null, onClick = { viewModel.updateLanguage(null) })
                    availableLanguages.forEach { l ->
                        GlassChip(label = l, selected = langFilter == l, onClick = { viewModel.updateLanguage(l) })
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateRepoDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, desc, priv, readme, gitignore, license, template ->
                viewModel.createRepository(
                    name, desc, priv, readme, gitignore, license, template,
                    onSuccess = { created ->
                        showCreateDialog = false
                        onOpenRepo(created.ownerLogin, created.name)
                    },
                    onError = { /* handled inside */ }
                )
            }
        )
    }

    if (showListsSheet) {
        var newListName by remember { mutableStateOf("") }
        GlassBottomSheet(
            onDismissRequest = { showListsSheet = false },
            title = "Starred Lists"
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassTextField(
                    value = newListName,
                    onValueChange = { newListName = it },
                    placeholder = "New list name...",
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    onClick = {
                        if (newListName.isNotBlank()) {
                            viewModel.saveStarredList(newListName.trim(), "")
                            newListName = ""
                        }
                    },
                    style = GlassButtonStyle.Primary,
                    text = "Add"
                )
            }
            Spacer(Modifier.height(12.dp))
            starredLists.forEach { list ->
                GlassListItem(
                    title = list.name,
                    subtitle = "${list.repoFullNames.size} repositories",
                    trailing = {
                        GlassButton(
                            onClick = { viewModel.deleteStarredList(list.id) },
                            style = GlassButtonStyle.Icon,
                            icon = IconsaxBroken.Trash,
                            contentDescription = "Delete list"
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun CreateRepoDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, Boolean, Boolean, String?, String?, String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var isPrivate by remember { mutableStateOf(false) }
    var autoInit by remember { mutableStateOf(true) }
    var gitignore by remember { mutableStateOf("") }
    var license by remember { mutableStateOf("") }
    var templateRepo by remember { mutableStateOf("") }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = "Create Repository",
        confirmText = "Create",
        onConfirm = {
            if (name.isNotBlank()) {
                onCreate(name.trim(), desc.trim(), isPrivate, autoInit, gitignore.trim(), license.trim(), templateRepo.trim())
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassTextField(value = name, onValueChange = { name = it }, placeholder = "Repository name", leadingIcon = IconsaxBroken.Folder)
            GlassTextField(value = desc, onValueChange = { desc = it }, placeholder = "Description (optional)")
            GlassTextField(value = templateRepo, onValueChange = { templateRepo = it }, placeholder = "From template (owner/repo, optional)")
            GlassTextField(value = gitignore, onValueChange = { gitignore = it }, placeholder = ".gitignore template (e.g. Android, Kotlin)")
            GlassTextField(value = license, onValueChange = { license = it }, placeholder = "License (e.g. mit, apache-2.0)")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Private repository", style = MaterialTheme.typography.bodyMedium)
                GlassSwitch(checked = isPrivate, onCheckedChange = { isPrivate = it })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Initialize with README", style = MaterialTheme.typography.bodyMedium)
                GlassSwitch(checked = autoInit, onCheckedChange = { autoInit = it })
            }
        }
    }
}
