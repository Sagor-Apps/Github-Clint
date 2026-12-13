package dev.sagor.gitx.ui.screens.issues

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.common.MarkdownRenderer
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.*
import dev.sagor.gitx.util.TimeUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueDetailScreen(
    owner: String,
    name: String,
    number: Int,
    currentUserLogin: String,
    viewModel: IssuesViewModel,
    onBack: () -> Unit,
    onOpenUser: (String) -> Unit
) {
    LaunchedEffect(owner, name, number) { viewModel.loadIssueDetail(owner, name, number) }
    val state by viewModel.detailState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    var commentInput by rememberSaveable { mutableStateOf("") }
    var editingCommentId by rememberSaveable { mutableStateOf<Long?>(null) }
    var menuOpen by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Issue #$number",
            subtitle = "$owner/$name",
            onNavigationClick = onBack,
            actions = {
                val issue = (state as? UiState.Success)?.data?.issue
                if (issue != null) {
                    Box {
                        GlassButton(
                            onClick = { menuOpen = true },
                            style = GlassButtonStyle.Icon,
                            icon = IconsaxBroken.MoreVertical,
                            contentDescription = "Issue actions"
                        )
                        GlassMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            items = listOf(
                                GlassMenuItem(
                                    if (issue.state == "open") "Close Issue (Completed)" else "Reopen Issue",
                                    IconsaxBroken.Check
                                ) {
                                    viewModel.updateState(
                                        owner, name, number,
                                        if (issue.state == "open") "closed" else "open",
                                        if (issue.state == "open") "completed" else "reopened"
                                    )
                                },
                                GlassMenuItem(
                                    if (issue.isLocked) "Unlock Conversation" else "Lock Conversation",
                                    if (issue.isLocked) IconsaxBroken.Unlock else IconsaxBroken.Lock
                                ) {
                                    viewModel.toggleLock(owner, name, number, issue.isLocked)
                                }
                            )
                        )
                    }
                }
            }
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.loadIssueDetail(owner, name, number, forceRefresh = true) },
            modifier = Modifier.weight(1f)
        ) {
            when (val s = state) {
                is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
                is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadIssueDetail(owner, name, number, forceRefresh = true) })
                is UiState.Success -> {
                    val bundle = s.data
                    val issue = bundle.issue

                    Column(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                    item {
                        GlassCard(variant = GlassVariant.Regular) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassBadge(
                                    text = if (issue.state == "open") "Open" else "Closed",
                                    color = if (issue.state == "open") GitOpenGreen else GitMergedPurple
                                )
                                Text(
                                    text = "by @${issue.authorLogin} · ${TimeUtils.relativeTime(issue.createdAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(issue.title, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                            if (issue.body.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                MarkdownRenderer(
                                    markdown = issue.body,
                                    onMentionClick = onOpenUser
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("+1" to "👍", "-1" to "👎", "laugh" to "😄", "hooray" to "🎉", "heart" to "❤️", "rocket" to "🚀", "eyes" to "👀").forEach { (key, emoji) ->
                                    val count = issue.reactions.find { it.content == key }?.count ?: 0
                                    GlassChip(
                                        label = if (count > 0) "$emoji $count" else emoji,
                                        selected = count > 0,
                                        onClick = { viewModel.addReaction(owner, name, number, key) }
                                    )
                                }
                            }
                        }
                    }

                    // Timeline events summary
                    if (bundle.timeline.isNotEmpty()) {
                        itemsIndexed(bundle.timeline.filter { it.event != "commented" }.take(12), key = { idx, it -> "tl_${it.id}_${it.event}_$idx" }) { _, ev ->
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(IconsaxBroken.GitCommit, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "@${ev.actorLogin} ${ev.event}${ev.labelName?.let { " ($it)" }.orEmpty()} · ${TimeUtils.relativeTime(ev.createdAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }

                    // Comments
                    itemsIndexed(bundle.comments, key = { idx, it -> "${it.id}_$idx" }) { _, comment ->
                        GlassCard(variant = GlassVariant.Thin) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlassAvatar(url = comment.authorAvatarUrl, contentDescription = comment.authorLogin, size = 30.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "@${comment.authorLogin} · ${TimeUtils.relativeTime(comment.createdAt)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                GlassButton(
                                    onClick = {
                                        val quoted = comment.body.lines().joinToString("\n") { "> $it" }
                                        commentInput = "$quoted\n\n"
                                    },
                                    style = GlassButtonStyle.Icon,
                                    icon = IconsaxBroken.Message,
                                    contentDescription = "Quote reply",
                                    modifier = Modifier.size(34.dp)
                                )
                                if (comment.authorLogin == currentUserLogin) {
                                    GlassButton(
                                        onClick = {
                                            editingCommentId = comment.id
                                            commentInput = comment.body
                                        },
                                        style = GlassButtonStyle.Icon,
                                        icon = IconsaxBroken.Edit,
                                        contentDescription = "Edit comment",
                                        modifier = Modifier.size(34.dp)
                                    )
                                    GlassButton(
                                        onClick = { viewModel.deleteComment(owner, name, number, comment.id) },
                                        style = GlassButtonStyle.Icon,
                                        icon = IconsaxBroken.Trash,
                                        contentDescription = "Delete comment",
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            MarkdownRenderer(markdown = comment.body, onMentionClick = onOpenUser)
                        }
                    }
                }

                // Reply Bar
                GlassSurface(
                    variant = GlassVariant.Thick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassTextField(
                            value = commentInput,
                            onValueChange = { commentInput = it },
                            placeholder = if (editingCommentId != null) "Edit comment..." else "Write a comment (Markdown)...",
                            singleLine = false,
                            maxLines = 4,
                            modifier = Modifier.weight(1f)
                        )
                            GlassButton(
                                onClick = {
                                    val text = commentInput.trim()
                                    if (text.isNotEmpty()) {
                                        val editId = editingCommentId
                                        if (editId != null) {
                                            viewModel.editComment(owner, name, number, editId, text)
                                            editingCommentId = null
                                        } else {
                                            viewModel.addComment(owner, name, number, text)
                                        }
                                        commentInput = ""
                                    }
                                },
                                style = GlassButtonStyle.Primary,
                                icon = IconsaxBroken.Send,
                                contentDescription = "Send comment"
                            )
                        }
                    }
                }
            }
        }
        }
    }
}
