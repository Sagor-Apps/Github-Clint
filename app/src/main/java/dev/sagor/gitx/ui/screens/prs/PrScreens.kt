package dev.sagor.gitx.ui.screens.prs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.common.DiffViewer
import dev.sagor.gitx.ui.components.common.MarkdownRenderer
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.*
import dev.sagor.gitx.util.TimeUtils
import dev.sagor.gitx.util.IntentUtils.openExternalUrl

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrListScreen(
    owner: String,
    name: String,
    viewModel: PrViewModel,
    onBack: () -> Unit,
    onOpenPr: (Int) -> Unit,
    onCreatePr: () -> Unit
) {
    val prFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    val apiState = if (prFilter == "open" || prFilter == "draft") "open" else "closed"
    LaunchedEffect(owner, name, prFilter) {
        viewModel.loadPullRequests(owner, name, apiState)
    }

    val state by viewModel.listState.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Pull Requests",
            subtitle = "$owner/$name",
            onNavigationClick = onBack,
            actions = {
                GlassButton(
                    onClick = onCreatePr,
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Add,
                    contentDescription = "New Pull Request"
                )
            }
        )

        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassSearchBar(query = query, onQueryChange = viewModel::setSearchQuery, placeholder = "Search pull requests...")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("open" to "Open", "draft" to "Draft", "merged" to "Merged", "closed" to "Closed").forEach { (k, l) ->
                    GlassChip(label = l, selected = prFilter == k, onClick = { viewModel.setFilter(k) })
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.loadPullRequests(owner, name, apiState, forceRefresh = true) },
            modifier = Modifier.weight(1f)
        ) {
            when (val s = state) {
                is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
                is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadPullRequests(owner, name, apiState, forceRefresh = true) })
                is UiState.Success -> {
                    val filtered = s.data.filter { pr ->
                        val matchFilter = when (prFilter) {
                            "draft" -> pr.isDraft
                            "merged" -> pr.isMerged
                            else -> true
                        }
                        matchFilter && (query.isBlank() || pr.title.contains(query, true) || "#${pr.number}".contains(query))
                    }
                    if (filtered.isEmpty()) {
                        GlassEmptyState(
                            icon = IconsaxBroken.GitPullRequest,
                            title = "No $prFilter pull requests",
                            subtitle = "Create a pull request to propose and review changes.",
                            actionLabel = "Create PR",
                            onAction = onCreatePr
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 100.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(filtered, key = { idx, it -> "${it.id}_$idx" }) { _, pr ->
                                val statusColor = when {
                                    pr.isMerged -> GitMergedPurple
                                    pr.isDraft -> GitDraftGray
                                    pr.state == "open" -> GitOpenGreen
                                    else -> GitClosedRed
                                }
                                GlassCard(variant = GlassVariant.Thin, onClick = { onOpenPr(pr.number) }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (pr.isMerged) IconsaxBroken.GitMerge else IconsaxBroken.GitPullRequest,
                                            contentDescription = pr.state,
                                            tint = statusColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("#${pr.number}", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                                        Spacer(Modifier.width(8.dp))
                                        Text("${pr.headRef} -> ${pr.baseRef}", style = MaterialTheme.typography.labelSmall, color = palette.accent, modifier = Modifier.weight(1f))
                                        Text(TimeUtils.relativeTime(pr.updatedAt), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(pr.title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PrDetailScreen(
    owner: String,
    name: String,
    number: Int,
    viewModel: PrViewModel,
    onBack: () -> Unit
) {
    LaunchedEffect(owner, name, number) { viewModel.loadPrDetail(owner, name, number) }

    val state by viewModel.detailState.collectAsStateWithLifecycle()
    val viewedFiles by viewModel.viewedFiles.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val context = LocalContext.current

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0=Conversation, 1=Commits, 2=Files, 3=Checks
    var splitDiff by rememberSaveable { mutableStateOf(false) }
    var commentText by rememberSaveable { mutableStateOf("") }
    var showReviewSheet by rememberSaveable { mutableStateOf(false) }
    var showMergeSheet by rememberSaveable { mutableStateOf(false) }
    var inlineCommentTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var inlineCommentBody by remember { mutableStateOf("") }
    val chatListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val commitsListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val filesListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val checksListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "PR #$number",
            subtitle = "$owner/$name",
            onNavigationClick = onBack,
            actions = {
                val bundle = (state as? UiState.Success)?.data
                if (bundle != null && bundle.pr.state == "open") {
                    GlassButton(
                        onClick = { showReviewSheet = true },
                        style = GlassButtonStyle.Tonal,
                        text = "Review"
                    )
                    GlassButton(
                        onClick = { showMergeSheet = true },
                        style = GlassButtonStyle.Primary,
                        icon = IconsaxBroken.GitMerge,
                        contentDescription = "Merge PR"
                    )
                }
            }
        )

        actionMessage?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = palette.accent, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        }

        when (val s = state) {
            is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
            is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadPrDetail(owner, name, number) })
            is UiState.Success -> {
                val bundle = s.data
                val pr = bundle.pr

                Box(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                    GlassSegmentedControl(
                        options = listOf("Chat", "Commits", "Files (${bundle.files.size})", "Checks"),
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it }
                    )
                }

                when (selectedTab) {
                    0 -> {
                        LazyColumn(
                            state = chatListState,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                GlassCard(variant = GlassVariant.Regular) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        val badgeColor = when {
                                            pr.isMerged -> GitMergedPurple
                                            pr.isDraft -> GitDraftGray
                                            pr.state == "open" -> GitOpenGreen
                                            else -> GitClosedRed
                                        }
                                        GlassBadge(
                                            text = when {
                                                pr.isMerged -> "Merged"
                                                pr.isDraft -> "Draft"
                                                else -> pr.state.replaceFirstChar { it.uppercase() }
                                            },
                                            color = badgeColor
                                        )
                                        Text("${pr.headRef} -> ${pr.baseRef}", style = MaterialTheme.typography.labelMedium, color = palette.accent)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(pr.title, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "+${pr.additions} -${pr.deletions} across ${pr.changedFiles} files",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textSecondary
                                    )
                                    if (pr.body.isNotBlank()) {
                                        Spacer(Modifier.height(10.dp))
                                        MarkdownRenderer(markdown = pr.body)
                                    }
                                    if (pr.state == "open") {
                                        Spacer(Modifier.height(10.dp))
                                        GlassButton(
                                            onClick = { viewModel.updateBranch(owner, name, number) },
                                            style = GlassButtonStyle.Secondary,
                                            icon = IconsaxBroken.Refresh,
                                            text = "Update Branch"
                                        )
                                    }
                                }
                            }
                            itemsIndexed(bundle.reviews, key = { idx, it -> "rev_${it.id}_$idx" }) { _, rev ->
                                GlassCard(variant = GlassVariant.Thin) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GlassAvatar(url = rev.userAvatarUrl, contentDescription = rev.userLogin, size = 28.dp)
                                        Text("@${rev.userLogin}", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                                        GlassBadge(
                                            text = rev.state,
                                            color = if (rev.state == "APPROVED") GitOpenGreen else GitWarningAmber
                                        )
                                    }
                                    if (rev.body.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        MarkdownRenderer(markdown = rev.body)
                                    }
                                }
                            }
                            itemsIndexed(bundle.comments, key = { idx, it -> "c_${it.id}_$idx" }) { _, c ->
                                GlassCard(variant = GlassVariant.Thin) {
                                    Text("@${c.authorLogin} · ${TimeUtils.relativeTime(c.createdAt)}", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                                    Spacer(Modifier.height(6.dp))
                                    MarkdownRenderer(markdown = c.body)
                                }
                            }
                        }
                        GlassSurface(
                            variant = GlassVariant.Thick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GlassTextField(
                                    value = commentText,
                                    onValueChange = { commentText = it },
                                    placeholder = "Comment on pull request...",
                                    modifier = Modifier.weight(1f)
                                )
                                GlassButton(
                                    onClick = {
                                        if (commentText.isNotBlank()) {
                                            viewModel.addComment(owner, name, number, commentText.trim())
                                            commentText = ""
                                        }
                                    },
                                    style = GlassButtonStyle.Primary,
                                    icon = IconsaxBroken.Send,
                                    contentDescription = "Send"
                                )
                            }
                        }
                    }
                    1 -> {
                        LazyColumn(
                            state = commitsListState,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(bundle.commits, key = { idx, it -> "${it.sha}_$idx" }) { _, c ->
                                GlassCard(variant = GlassVariant.Thin) {
                                    Text(c.message.lines().firstOrNull().orEmpty(), style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                    Text("${c.authorName} · ${c.shortSha}", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                                }
                            }
                        }
                    }
                    2 -> {
                        LazyColumn(
                            state = filesListState,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 100.dp, top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Tap a diff line to add inline review comment", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                    GlassChip(label = if (splitDiff) "Split" else "Unified", selected = splitDiff, onClick = { splitDiff = !splitDiff })
                                }
                            }
                            itemsIndexed(bundle.files, key = { idx, it -> "${it.filename}_$idx" }) { _, file ->
                                val viewed = file.filename in viewedFiles
                                GlassCard(variant = GlassVariant.Regular) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(file.filename, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily), color = palette.textPrimary)
                                            Text("+${file.additions} -${file.deletions}", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                        }
                                        GlassChip(
                                            label = if (viewed) "Viewed" else "Mark viewed",
                                            selected = viewed,
                                            onClick = { viewModel.toggleFileViewed(file.filename) }
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    DiffViewer(
                                        patch = file.patch,
                                        splitMode = splitDiff,
                                        onLineClick = { line ->
                                            val lineNum = line.newLineNum ?: line.oldLineNum
                                            if (lineNum != null) {
                                                inlineCommentTarget = file.filename to lineNum
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    3 -> {
                        LazyColumn(
                            state = checksListState,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (bundle.checkRuns.isEmpty()) {
                                item {
                                    GlassEmptyState(
                                        icon = IconsaxBroken.Flash,
                                        title = "No CI checks",
                                        subtitle = "No check runs reported for this commit."
                                    )
                                }
                            } else {
                                itemsIndexed(bundle.checkRuns, key = { idx, it -> "${it.id}_$idx" }) { _, check ->
                                    val cColor = when (check.conclusion) {
                                        "success" -> GitOpenGreen
                                        "failure", "cancelled" -> GitClosedRed
                                        else -> GitWarningAmber
                                    }
                                    GlassCard(
                                        variant = GlassVariant.Thin,
                                        onClick = check.detailsUrl?.takeIf { it.isNotBlank() }?.let { url ->
                                            { context.openExternalUrl(url) }
                                        }
                                    ) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(check.name, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, modifier = Modifier.weight(1f))
                                            GlassBadge(check.conclusion ?: check.status, cColor)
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

    if (showReviewSheet) {
        var reviewBody by remember { mutableStateOf("") }
        var reviewEvent by remember { mutableStateOf("APPROVE") }
        GlassBottomSheet(onDismissRequest = { showReviewSheet = false }, title = "Submit PR Review") {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("APPROVE" to "Approve", "REQUEST_CHANGES" to "Request Changes", "COMMENT" to "Comment").forEach { (ev, lbl) ->
                        GlassChip(label = lbl, selected = reviewEvent == ev, onClick = { reviewEvent = ev })
                    }
                }
                Spacer(Modifier.height(10.dp))
                GlassTextField(value = reviewBody, onValueChange = { reviewBody = it }, placeholder = "Leave review feedback...", singleLine = false, minLines = 3)
                Spacer(Modifier.height(12.dp))
                GlassButton(
                    onClick = {
                        viewModel.submitReview(owner, name, number, reviewEvent, reviewBody)
                        showReviewSheet = false
                    },
                    style = GlassButtonStyle.Primary,
                    text = "Submit Review",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showMergeSheet) {
        var method by remember { mutableStateOf("squash") }
        var commitTitle by remember { mutableStateOf("") }
        GlassBottomSheet(onDismissRequest = { showMergeSheet = false }, title = "Merge Pull Request #$number") {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("merge" to "Merge Commit", "squash" to "Squash", "rebase" to "Rebase").forEach { (m, l) ->
                        GlassChip(label = l, selected = method == m, onClick = { method = m })
                    }
                }
                Spacer(Modifier.height(10.dp))
                GlassTextField(value = commitTitle, onValueChange = { commitTitle = it }, placeholder = "Custom merge title (optional)")
                Spacer(Modifier.height(12.dp))
                GlassButton(
                    onClick = {
                        viewModel.mergePr(owner, name, number, method, commitTitle.ifBlank { null })
                        showMergeSheet = false
                    },
                    style = GlassButtonStyle.Primary,
                    icon = IconsaxBroken.GitMerge,
                    text = "Confirm Merge",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    inlineCommentTarget?.let { (filePath, lineNum) ->
        val headSha = (state as? UiState.Success)?.data?.pr?.headSha.orEmpty()
        GlassDialog(
            onDismissRequest = { inlineCommentTarget = null },
            title = "Inline Comment ($filePath:$lineNum)",
            confirmText = "Post",
            onConfirm = {
                if (inlineCommentBody.isNotBlank() && headSha.isNotBlank()) {
                    viewModel.addInlineComment(owner, name, number, headSha, filePath, lineNum, inlineCommentBody.trim())
                    inlineCommentBody = ""
                    inlineCommentTarget = null
                }
            }
        ) {
            GlassTextField(
                value = inlineCommentBody,
                onValueChange = { inlineCommentBody = it },
                placeholder = "Suggest a change or leave review note...",
                singleLine = false,
                minLines = 3
            )
        }
    }
}

@Composable
fun CreatePrScreen(
    owner: String,
    name: String,
    initialHead: String,
    initialBase: String,
    viewModel: PrViewModel,
    onBack: () -> Unit,
    onCreated: (Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var head by remember { mutableStateOf(initialHead) }
    var base by remember { mutableStateOf(initialBase.ifBlank { "main" }) }
    var isDraft by remember { mutableStateOf(false) }
    val palette = LocalGlassPalette.current

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Create Pull Request",
            subtitle = "$owner/$name",
            onNavigationClick = onBack,
            actions = {
                GlassButton(
                    onClick = {
                        if (title.isNotBlank() && head.isNotBlank() && base.isNotBlank()) {
                            viewModel.createPr(owner, name, title.trim(), body, head.trim(), base.trim(), isDraft) { pr ->
                                onCreated(pr.number)
                            }
                        }
                    },
                    style = GlassButtonStyle.Primary,
                    icon = IconsaxBroken.GitPullRequest,
                    text = "Create"
                )
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassTextField(value = base, onValueChange = { base = it }, label = "Base branch", placeholder = "main", modifier = Modifier.weight(1f))
                GlassTextField(value = head, onValueChange = { head = it }, label = "Compare branch", placeholder = "feature/...", modifier = Modifier.weight(1f))
            }
            GlassTextField(value = title, onValueChange = { title = it }, label = "Title", placeholder = "PR title")
            GlassTextField(value = body, onValueChange = { body = it }, label = "Description (Markdown)", singleLine = false, minLines = 6)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Create as Draft PR", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                GlassSwitch(checked = isDraft, onCheckedChange = { isDraft = it })
            }
        }
    }
}
