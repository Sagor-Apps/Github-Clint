package dev.sagor.gitx.ui.screens.issues

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.*
import dev.sagor.gitx.util.TimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueListScreen(
    owner: String,
    name: String,
    viewModel: IssuesViewModel,
    onBack: () -> Unit,
    onOpenIssue: (Int) -> Unit,
    onCreateIssue: () -> Unit
) {
    val issueStateFilter by viewModel.selectedState.collectAsStateWithLifecycle()
    val sortOption by viewModel.selectedSort.collectAsStateWithLifecycle()
    val selectedLabel by viewModel.selectedLabel.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    var showManageMetaSheet by rememberSaveable { mutableStateOf(false) }
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    LaunchedEffect(owner, name, issueStateFilter, sortOption, selectedLabel) {
        viewModel.loadIssues(owner, name, issueStateFilter, sortOption, selectedLabel)
    }

    val state by viewModel.issuesState.collectAsStateWithLifecycle()
    val labels by viewModel.labels.collectAsStateWithLifecycle()
    val milestones by viewModel.milestones.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Issues",
            subtitle = "$owner/$name",
            onNavigationClick = onBack,
            actions = {
                GlassButton(
                    onClick = { showManageMetaSheet = true },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Tag,
                    contentDescription = "Manage Labels & Milestones"
                )
                GlassButton(
                    onClick = onCreateIssue,
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Add,
                    contentDescription = "Create Issue",
                    modifier = Modifier.testTag("create_issue_btn")
                )
            }
        )

        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassSearchBar(query = query, onQueryChange = viewModel::setSearchQuery, placeholder = "Search issues (title, #num, author)...")
            GlassSegmentedControl(
                options = listOf("Open", "Closed"),
                selectedIndex = if (issueStateFilter == "open") 0 else 1,
                onSelect = { viewModel.setStateFilter(if (it == 0) "open" else "closed") }
            )
            if (labels.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlassChip(label = "All Labels", selected = selectedLabel == null, onClick = { viewModel.setSelectedLabel(null) })
                    labels.forEach { lbl ->
                        val c = runCatching { Color(android.graphics.Color.parseColor("#${lbl.colorHex}")) }.getOrDefault(palette.accent)
                        GlassChip(
                            label = lbl.name,
                            dotColor = c,
                            selected = selectedLabel == lbl.name,
                            onClick = { viewModel.setSelectedLabel(if (selectedLabel == lbl.name) null else lbl.name) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.loadIssues(owner, name, issueStateFilter, sortOption, selectedLabel, forceRefresh = true) },
            modifier = Modifier.weight(1f)
        ) {
            when (val s = state) {
                is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
                is UiState.Error -> GlassErrorState(s.message, onRetry = {
                    viewModel.loadIssues(owner, name, issueStateFilter, sortOption, selectedLabel, forceRefresh = true)
                })
                is UiState.Success -> {
                    val filtered = s.data.filter {
                        query.isBlank() || it.title.contains(query, true) || "#${it.number}".contains(query) || it.authorLogin.contains(query, true)
                    }
                    if (filtered.isEmpty()) {
                        GlassEmptyState(
                            icon = IconsaxBroken.IssueCircle,
                            title = "No $issueStateFilter issues",
                            subtitle = "Everything is clear here.",
                            actionLabel = "New Issue",
                            onAction = onCreateIssue
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 100.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(filtered, key = { idx, it -> "${it.id}_$idx" }) { _, issue ->
                                GlassCard(variant = GlassVariant.Thin, onClick = { onOpenIssue(issue.number) }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = IconsaxBroken.IssueCircle,
                                            contentDescription = issue.state,
                                            tint = if (issue.state == "open") GitOpenGreen else GitMergedPurple,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("#${issue.number}", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = issue.authorLogin,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.textSecondary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(TimeUtils.relativeTime(issue.updatedAt), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(issue.title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                    if (issue.labels.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            issue.labels.take(4).forEach { lbl ->
                                                val c = runCatching { Color(android.graphics.Color.parseColor("#${lbl.colorHex}")) }.getOrDefault(palette.accent)
                                                GlassBadge(lbl.name, c)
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

    if (showManageMetaSheet) {
        var newLabelName by remember { mutableStateOf("") }
        var newLabelColor by remember { mutableStateOf("3D7BFF") }
        var newMilestoneTitle by remember { mutableStateOf("") }
        GlassBottomSheet(
            onDismissRequest = { showManageMetaSheet = false },
            title = "Labels & Milestones"
        ) {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text("Create Label", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassTextField(value = newLabelName, onValueChange = { newLabelName = it }, placeholder = "Label name", modifier = Modifier.weight(1f))
                    GlassButton(
                        onClick = {
                            if (newLabelName.isNotBlank()) {
                                viewModel.createLabel(owner, name, newLabelName.trim(), newLabelColor, "")
                                newLabelName = ""
                            }
                        },
                        style = GlassButtonStyle.Primary,
                        text = "Add"
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("3D7BFF", "22C55E", "EF4444", "A855F7", "F59E0B").forEach { hex ->
                        val c = Color(android.graphics.Color.parseColor("#$hex"))
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(c)
                        ) {
                            GlassChip(label = if (newLabelColor == hex) "✓" else "", onClick = { newLabelColor = hex })
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Create Milestone", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassTextField(value = newMilestoneTitle, onValueChange = { newMilestoneTitle = it }, placeholder = "v2.1.0", modifier = Modifier.weight(1f))
                    GlassButton(
                        onClick = {
                            if (newMilestoneTitle.isNotBlank()) {
                                viewModel.createMilestone(owner, name, newMilestoneTitle.trim(), "")
                                newMilestoneTitle = ""
                            }
                        },
                        style = GlassButtonStyle.Tonal,
                        text = "Add"
                    )
                }
                if (milestones.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    milestones.forEach { m ->
                        GlassListItem(title = m.title, subtitle = "${m.openIssues} open · ${m.closedIssues} closed")
                    }
                }
            }
        }
    }
}
