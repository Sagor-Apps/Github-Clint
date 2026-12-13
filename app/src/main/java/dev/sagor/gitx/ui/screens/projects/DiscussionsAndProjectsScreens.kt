package dev.sagor.gitx.ui.screens.projects

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.DiscussionItem
import dev.sagor.gitx.domain.model.ProjectV2Card
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.common.MarkdownRenderer
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.screens.repos.RepoExtraViewModel
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.LocalGlassPalette
import dev.sagor.gitx.util.TimeUtils

@Composable
fun DiscussionsScreen(
    owner: String,
    name: String,
    viewModel: RepoExtraViewModel,
    onBack: () -> Unit
) {
    LaunchedEffect(owner, name) { viewModel.loadDiscussions(owner, name) }
    val state by viewModel.discussionsState.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current

    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreateSheet by rememberSaveable { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<DiscussionItem?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Discussions",
            subtitle = "$owner/$name",
            onNavigationClick = onBack,
            actions = {
                GlassButton(
                    onClick = { showCreateSheet = true },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Add,
                    contentDescription = "New Discussion"
                )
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
            is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadDiscussions(owner, name) })
            is UiState.Success -> {
                val (repoNodeId, categories, itemsList) = s.data
                val filtered = if (selectedCategory == null) itemsList else itemsList.filter { it.categoryName == selectedCategory }

                Row(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassChip(label = "All", selected = selectedCategory == null, onClick = { selectedCategory = null })
                    categories.forEach { cat ->
                        GlassChip(
                            label = "${cat.emoji} ${cat.name}".trim(),
                            selected = selectedCategory == cat.name,
                            onClick = { selectedCategory = cat.name }
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    GlassEmptyState(
                        icon = IconsaxBroken.Message,
                        title = "No discussions",
                        subtitle = "Start a Q&A, idea, or announcement with the community.",
                        actionLabel = "New Discussion",
                        onAction = { showCreateSheet = true }
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 50.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(filtered, key = { idx, it -> "${it.id}_$idx" }) { _, disc ->
                            GlassCard(variant = GlassVariant.Regular) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassBadge(disc.categoryName, palette.accent)
                                    Text("#${disc.number}", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                    Spacer(Modifier.weight(1f))
                                    GlassChip(
                                        label = "${disc.upvoteCount}",
                                        icon = IconsaxBroken.Heart,
                                        selected = disc.viewerHasUpvoted,
                                        onClick = { viewModel.toggleUpvoteDiscussion(owner, name, disc) }
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(disc.title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                if (disc.body.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    MarkdownRenderer(markdown = disc.body)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "@${disc.authorLogin} · ${disc.commentsCount} replies · ${TimeUtils.relativeTime(disc.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted
                                    )
                                    GlassButton(
                                        onClick = { replyTarget = disc },
                                        style = GlassButtonStyle.Tonal,
                                        text = "Reply"
                                    )
                                }
                            }
                        }
                    }
                }

                if (showCreateSheet) {
                    var title by remember { mutableStateOf("") }
                    var body by remember { mutableStateOf("") }
                    var catId by remember { mutableStateOf(categories.firstOrNull()?.id.orEmpty()) }
                    GlassBottomSheet(onDismissRequest = { showCreateSheet = false }, title = "Start Discussion") {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                categories.forEach { cat ->
                                    GlassChip(
                                        label = "${cat.emoji} ${cat.name}".trim(),
                                        selected = catId == cat.id,
                                        onClick = { catId = cat.id }
                                    )
                                }
                            }
                            GlassTextField(value = title, onValueChange = { title = it }, label = "Title")
                            GlassTextField(value = body, onValueChange = { body = it }, label = "Body (Markdown)", singleLine = false, minLines = 4)
                            GlassButton(
                                onClick = {
                                    viewModel.createDiscussion(owner, name, repoNodeId, catId, title, body) {
                                        showCreateSheet = false
                                    }
                                },
                                style = GlassButtonStyle.Primary,
                                text = "Publish Discussion",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                replyTarget?.let { disc ->
                    var replyBody by remember { mutableStateOf("") }
                    GlassDialog(
                        onDismissRequest = { replyTarget = null },
                        title = "Reply to #${disc.number}",
                        confirmText = "Send",
                        onConfirm = {
                            viewModel.addDiscussionComment(owner, name, disc.id, replyBody)
                            replyTarget = null
                        }
                    ) {
                        GlassTextField(value = replyBody, onValueChange = { replyBody = it }, label = "Reply", singleLine = false, minLines = 3)
                    }
                }
            }
        }
    }
}

@Composable
fun ProjectsScreen(
    owner: String,
    name: String,
    viewModel: RepoExtraViewModel,
    onBack: () -> Unit
) {
    LaunchedEffect(owner, name) { viewModel.loadProjects(owner, name) }
    val state by viewModel.projectsState.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current

    var selectedBoardIdx by rememberSaveable { mutableIntStateOf(0) }
    var moveTargetCard by remember { mutableStateOf<ProjectV2Card?>(null) }
    var showAddDraft by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Projects v2",
            subtitle = "$owner/$name",
            onNavigationClick = onBack,
            actions = {
                GlassButton(
                    onClick = { showAddDraft = true },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Add,
                    contentDescription = "Add Draft Item"
                )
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
            is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadProjects(owner, name) })
            is UiState.Success -> {
                if (s.data.isEmpty()) {
                    GlassEmptyState(IconsaxBroken.Kanban, "No Projects v2 boards", "Link a GitHub Project v2 to this repository to manage Kanban columns.")
                } else {
                    val board = s.data.getOrElse(selectedBoardIdx) { s.data.first() }
                    if (s.data.size > 1) {
                        GlassTabRow(
                            tabs = s.data.map { "#${it.number} ${it.title}" },
                            selectedIndex = selectedBoardIdx,
                            onSelect = { selectedBoardIdx = it },
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                        )
                    }

                    // Kanban Columns Horizontal Scroll
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val cols = board.columns.ifEmpty {
                            board.cards.map { it.statusName }.distinct().map { dev.sagor.gitx.domain.model.ProjectV2Column(it, it) }
                        }
                        cols.forEach { col ->
                            val colCards = board.cards.filter { it.statusName == col.name || (col.name == "Uncategorized" && it.statusName.isBlank()) }
                            GlassCard(
                                variant = GlassVariant.Regular,
                                modifier = Modifier
                                    .width(280.dp)
                                    .fillMaxHeight()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(col.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                    GlassBadge("${colCards.size}", palette.accent)
                                }
                                Spacer(Modifier.height(10.dp))
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    itemsIndexed(colCards, key = { idx, it -> "${col.id}_${it.id}_$idx" }) { _, card ->
                                        GlassCard(
                                            variant = GlassVariant.Thin,
                                            onClick = { if (board.statusFieldId != null) moveTargetCard = card }
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Icon(
                                                    imageVector = if (card.contentType == "PullRequest") IconsaxBroken.GitPullRequest else IconsaxBroken.IssueCircle,
                                                    contentDescription = null,
                                                    tint = palette.accent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                card.number?.let { num ->
                                                    Text("#$num", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                                }
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(card.title, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    moveTargetCard?.let { card ->
                        val fieldId = board.statusFieldId
                        if (fieldId != null) {
                            GlassBottomSheet(onDismissRequest = { moveTargetCard = null }, title = "Move \"${card.title}\"") {
                                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                                    board.columns.forEach { col ->
                                        GlassListItem(
                                            title = col.name,
                                            trailing = {
                                                if (col.id == card.statusOptionId) GlassBadge("Current")
                                            },
                                            onClick = {
                                                viewModel.moveCard(owner, name, board.id, card.id, fieldId, col.id)
                                                moveTargetCard = null
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (showAddDraft) {
                        var title by remember { mutableStateOf("") }
                        var body by remember { mutableStateOf("") }
                        GlassDialog(
                            onDismissRequest = { showAddDraft = false },
                            title = "Add Draft Card",
                            confirmText = "Add",
                            onConfirm = {
                                viewModel.addDraftCard(owner, name, board.id, title, body)
                                showAddDraft = false
                            }
                        ) {
                            GlassTextField(value = title, onValueChange = { title = it }, label = "Title")
                            Spacer(Modifier.height(8.dp))
                            GlassTextField(value = body, onValueChange = { body = it }, label = "Notes", singleLine = false, minLines = 2)
                        }
                    }
                }
            }
        }
    }
}
