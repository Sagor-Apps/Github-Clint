package dev.sagor.gitx.ui.screens.code

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.StageAction
import dev.sagor.gitx.domain.model.StagedFileChange
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.GitClosedRed
import dev.sagor.gitx.ui.theme.GitOpenGreen
import dev.sagor.gitx.ui.theme.GitWarningAmber
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.LocalGlassPalette
import dev.sagor.gitx.util.TimeUtils

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CodeBrowserScreen(
    owner: String,
    name: String,
    branch: String,
    path: String,
    viewModel: CodeViewModel,
    onBack: () -> Unit,
    onNavigatePath: (String, String) -> Unit,
    onOpenFile: (String, String) -> Unit,
    onOpenEditor: (String, String, Boolean) -> Unit,
    onOpenCommits: (String, String?) -> Unit,
    onOpenCreatePr: (String, String) -> Unit
) {
    var currentBranch by rememberSaveable(branch) { mutableStateOf(branch) }
    var currentPath by rememberSaveable(path) { mutableStateOf(path) }
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    LaunchedEffect(owner, name, currentBranch, currentPath) {
        viewModel.loadDirectory(owner, name, currentBranch, currentPath)
    }

    val state by viewModel.contentsState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val fileSearchQuery by viewModel.fileSearchQuery.collectAsStateWithLifecycle()
    val offlineRepo by viewModel.offlineRepo.collectAsStateWithLifecycle()
    val branches by viewModel.branches.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val stagedChanges by viewModel.stagedChanges.collectAsStateWithLifecycle()
    val committing by viewModel.commitInProgress.collectAsStateWithLifecycle()

    val palette = LocalGlassPalette.current
    val context = LocalContext.current

    var showBranchSheet by rememberSaveable { mutableStateOf(false) }
    var branchSearch by rememberSaveable { mutableStateOf("") }
    var showNewFileDialog by rememberSaveable { mutableStateOf(false) }
    var newFileName by rememberSaveable { mutableStateOf("") }
    var showCommitSheet by rememberSaveable { mutableStateOf(false) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val uploadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        var stagedCount = 0
        uris.forEach { uri ->
            runCatching {
                val fileName = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
                } ?: "uploaded_file"
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null) {
                    val targetPath = if (currentPath.isBlank()) fileName else "$currentPath/$fileName"
                    viewModel.stageChange(
                        StagedFileChange(path = targetPath, action = StageAction.CREATE, binaryBytes = bytes)
                    )
                    stagedCount++
                }
            }
        }
        if (stagedCount > 0) statusBanner = "Staged $stagedCount uploaded file(s)"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = name,
            subtitle = "$owner · $currentBranch",
            onNavigationClick = {
                if (currentPath.isNotBlank()) {
                    currentPath = currentPath.substringBeforeLast('/', "")
                } else {
                    onBack()
                }
            },
            actions = {
                GlassButton(
                    onClick = { showBranchSheet = true },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.GitBranch,
                    contentDescription = "Switch branch"
                )
                GlassButton(
                    onClick = { onOpenCommits(currentBranch, currentPath.ifBlank { null }) },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.GitCommit,
                    contentDescription = "History"
                )
                GlassButton(
                    onClick = { uploadLauncher.launch(arrayOf("*/*")) },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Upload,
                    contentDescription = "Upload files"
                )
                GlassButton(
                    onClick = { showNewFileDialog = true },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Add,
                    contentDescription = "Create file"
                )
            }
        )

        // Breadcrumb bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (offlineRepo != null) {
                GlassBadge("Offline", GitOpenGreen)
                if ((offlineRepo?.pendingCount ?: 0) > 0) {
                    GlassBadge("${offlineRepo?.pendingCount} pending", GitWarningAmber)
                }
            }
            GlassChip(label = "root", selected = currentPath.isBlank(), onClick = { currentPath = "" })
            if (currentPath.isNotBlank()) {
                val segments = currentPath.split('/')
                segments.forEachIndexed { idx, seg ->
                    Text("/", color = palette.textMuted)
                    val target = segments.take(idx + 1).joinToString("/")
                    GlassChip(
                        label = seg,
                        selected = idx == segments.lastIndex,
                        onClick = { currentPath = target }
                    )
                }
            }
        }

        // Live file search bar
        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
            GlassSearchBar(
                query = fileSearchQuery,
                onQueryChange = viewModel::updateFileSearchQuery,
                placeholder = "Search files in folder..."
            )
        }

        // Bulk select bar
        if (selectedPaths.isNotEmpty()) {
            GlassCard(
                variant = GlassVariant.Tinted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${selectedPaths.size} selected", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (offlineRepo != null) {
                            val existingFiles = (state as? UiState.Success)?.data
                                ?.filter { it.type != "dir" && it.path in selectedPaths }
                                ?.map { it.path }
                                .orEmpty()
                            if (existingFiles.isNotEmpty()) {
                                GlassButton(
                                    onClick = {
                                        existingFiles.forEach { p ->
                                            viewModel.deleteOfflineFile(
                                                owner, name, currentBranch, p,
                                                onSuccess = { statusBanner = "Deleted locally (pending push)" },
                                                onError = { err -> statusBanner = err }
                                            )
                                        }
                                        selectedPaths = emptySet()
                                    },
                                    style = GlassButtonStyle.Tonal,
                                    text = "Delete Offline"
                                )
                            }
                        }
                        GlassButton(
                            onClick = {
                                selectedPaths.forEach { p ->
                                    viewModel.stageChange(StagedFileChange(p, StageAction.DELETE))
                                }
                                selectedPaths = emptySet()
                                statusBanner = "Staged deletions"
                            },
                            style = GlassButtonStyle.Danger,
                            text = "Stage Delete"
                        )
                        GlassButton(
                            onClick = { selectedPaths = emptySet() },
                            style = GlassButtonStyle.Secondary,
                            text = "Clear"
                        )
                    }
                }
            }
        }

        // Staged Changes Bar
        if (stagedChanges.isNotEmpty()) {
            GlassCard(
                variant = GlassVariant.Tinted,
                tintColor = GitOpenGreen,
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .clickable { showCommitSheet = true }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stagedChanges.size} staged change(s) ready to commit",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    GlassBadge("Commit", GitOpenGreen)
                }
            }
        }

        statusBanner?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.labelMedium,
                color = palette.accent,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
            )
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.loadDirectory(owner, name, currentBranch, currentPath, forceRefresh = true) },
            modifier = Modifier.weight(1f)
        ) {
            when (val s = state) {
                is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 7, itemHeight = 64.dp) }
                is UiState.Error -> GlassErrorState(s.message, onRetry = {
                    viewModel.loadDirectory(owner, name, currentBranch, currentPath, forceRefresh = true)
                })
                is UiState.Success -> {
                    val filteredItems = remember(s.data, fileSearchQuery) {
                        if (fileSearchQuery.isBlank()) s.data
                        else s.data.filter { it.name.contains(fileSearchQuery, ignoreCase = true) }
                    }
                    if (filteredItems.isEmpty()) {
                        GlassEmptyState(
                            icon = IconsaxBroken.Folder,
                            title = if (fileSearchQuery.isBlank()) "Empty directory" else "No matching files",
                            subtitle = if (fileSearchQuery.isBlank()) {
                                "Create a new file or upload from your device."
                            } else {
                                "Try a different search query."
                            },
                            actionLabel = if (fileSearchQuery.isBlank()) "New File" else "Clear Search",
                            onAction = {
                                if (fileSearchQuery.isBlank()) showNewFileDialog = true
                                else viewModel.updateFileSearchQuery("")
                            }
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 100.dp, top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(filteredItems, key = { idx, it -> "${it.path}_$idx" }) { _, item ->
                                val isSelected = item.path in selectedPaths
                                val icon = when {
                                    item.type == "dir" -> IconsaxBroken.Folder
                                    item.name.endsWith(".md", true) -> IconsaxBroken.FileText
                                    else -> IconsaxBroken.FileCode
                                }
                                GlassCard(
                                    variant = if (isSelected) GlassVariant.Tinted else GlassVariant.Thin,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    modifier = Modifier.combinedClickable(
                                        onClick = {
                                            if (selectedPaths.isNotEmpty()) {
                                                selectedPaths = if (isSelected) selectedPaths - item.path else selectedPaths + item.path
                                            } else if (item.type == "dir") {
                                                currentPath = item.path
                                            } else {
                                                onOpenFile(currentBranch, item.path)
                                            }
                                        },
                                        onLongClick = {
                                            selectedPaths = if (isSelected) selectedPaths - item.path else selectedPaths + item.path
                                        }
                                    )
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = item.type,
                                            tint = if (item.type == "dir") palette.accent else palette.textSecondary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = item.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = palette.textPrimary,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (item.isLocallyCreated) {
                                                    GlassBadge("Added", GitOpenGreen)
                                                } else if (item.isLocallyModified) {
                                                    GlassBadge("Modified", GitWarningAmber)
                                                }
                                            }
                                            if (item.type != "dir") {
                                                Text(TimeUtils.formatBytes(item.size), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                            }
                                        }
                                        if (item.type == "dir") {
                                            Icon(IconsaxBroken.ChevronRight, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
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

    if (showBranchSheet) {
        GlassBottomSheet(
            onDismissRequest = { showBranchSheet = false },
            title = "Switch Branch or Tag"
        ) {
            GlassSearchBar(query = branchSearch, onQueryChange = { branchSearch = it }, placeholder = "Find branch or tag...")
            Spacer(Modifier.height(10.dp))
            Column(modifier = Modifier.heightIn(max = 360.dp)) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(branches.filter { it.name.contains(branchSearch, true) }, key = { idx, br -> "br_${br.name}_$idx" }) { _, br ->
                        GlassListItem(
                            title = br.name,
                            subtitle = if (br.isProtected) "Protected · ${br.commitSha.take(7)}" else br.commitSha.take(7),
                            leading = { Icon(IconsaxBroken.GitBranch, contentDescription = null, tint = palette.accent) },
                            trailing = {
                                if (br.name == currentBranch) GlassBadge("Active")
                            },
                            onClick = {
                                currentBranch = br.name
                                showBranchSheet = false
                            }
                        )
                    }
                    itemsIndexed(tags.filter { it.name.contains(branchSearch, true) }, key = { idx, tag -> "tag_${tag.name}_$idx" }) { _, tag ->
                        GlassListItem(
                            title = tag.name,
                            subtitle = "Tag · ${tag.commitSha.take(7)}",
                            leading = { Icon(IconsaxBroken.Tag, contentDescription = null, tint = palette.secondaryAccent) },
                            onClick = {
                                currentBranch = tag.name
                                showBranchSheet = false
                            }
                        )
                    }
                }
            }
        }
    }

    if (showNewFileDialog) {
        GlassDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = "Create New File",
            confirmText = "Open Editor",
            onConfirm = {
                val trimmed = newFileName.trim()
                if (trimmed.isNotBlank()) {
                    val full = if (currentPath.isBlank()) trimmed else "$currentPath/$trimmed"
                    showNewFileDialog = false
                    newFileName = ""
                    onOpenEditor(currentBranch, full, true)
                }
            }
        ) {
            GlassTextField(
                value = newFileName,
                onValueChange = { newFileName = it },
                placeholder = "e.g. src/Utils.kt or docs/guide.md"
            )
        }
    }

    if (showCommitSheet) {
        CommitStagedSheet(
            currentBranch = currentBranch,
            staged = stagedChanges,
            committing = committing,
            onRemoveStaged = viewModel::unstagePath,
            onDismiss = { showCommitSheet = false },
            onCommit = { targetBranch, createBranch, message, openPr ->
                viewModel.commitStaged(
                    owner, name, currentBranch, targetBranch, createBranch, message,
                    onSuccess = { sha ->
                        showCommitSheet = false
                        currentBranch = targetBranch
                        statusBanner = "Committed ${sha.take(7)}"
                        viewModel.loadDirectory(owner, name, currentBranch, currentPath)
                        if (openPr && createBranch) {
                            onOpenCreatePr(targetBranch, branch)
                        }
                    },
                    onError = { err -> statusBanner = err }
                )
            }
        )
    }
}

@Composable
fun CommitStagedSheet(
    currentBranch: String,
    staged: List<StagedFileChange>,
    committing: Boolean,
    onRemoveStaged: (String) -> Unit,
    onDismiss: () -> Unit,
    onCommit: (targetBranch: String, createNewBranch: Boolean, message: String, openPr: Boolean) -> Unit
) {
    var message by remember { mutableStateOf("Update ${staged.size} file(s)") }
    var createNewBranch by remember { mutableStateOf(false) }
    var newBranchName by remember { mutableStateOf("patch-${System.currentTimeMillis() % 10000}") }
    var openPr by remember { mutableStateOf(true) }
    val palette = LocalGlassPalette.current

    GlassBottomSheet(onDismissRequest = onDismiss, title = "Commit Staged Changes") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            staged.forEach { item ->
                GlassListItem(
                    title = item.path,
                    subtitle = item.action.name,
                    trailing = {
                        GlassButton(
                            onClick = { onRemoveStaged(item.path) },
                            style = GlassButtonStyle.Icon,
                            icon = IconsaxBroken.Trash,
                            contentDescription = "Unstage"
                        )
                    }
                )
            }
            GlassTextField(
                value = message,
                onValueChange = { message = it },
                label = "Commit Message",
                singleLine = false,
                minLines = 2
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Create new branch", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                GlassSwitch(checked = createNewBranch, onCheckedChange = { createNewBranch = it })
            }
            if (createNewBranch) {
                GlassTextField(value = newBranchName, onValueChange = { newBranchName = it }, label = "New Branch Name")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Open Pull Request after commit", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                    GlassSwitch(checked = openPr, onCheckedChange = { openPr = it })
                }
            }
            GlassButton(
                onClick = {
                    val target = if (createNewBranch) newBranchName.trim() else currentBranch
                    if (message.isNotBlank() && target.isNotBlank()) {
                        onCommit(target, createNewBranch, message.trim(), openPr)
                    }
                },
                style = GlassButtonStyle.Primary,
                loading = committing,
                icon = IconsaxBroken.GitCommit,
                text = "Commit ${staged.size} File(s)",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
