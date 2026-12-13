package dev.sagor.gitx.ui.screens.editor

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.StageAction
import dev.sagor.gitx.domain.model.StagedFileChange
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.common.SyntaxHighlighter
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.screens.code.CodeViewModel
import dev.sagor.gitx.ui.screens.code.CommitStagedSheet
import dev.sagor.gitx.ui.theme.CodeTextStyle
import dev.sagor.gitx.ui.theme.GitOpenGreen
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.LocalGlassPalette

@Composable
fun CodeEditorScreen(
    owner: String,
    name: String,
    branch: String,
    path: String,
    isNewFile: Boolean,
    viewModel: CodeViewModel,
    onBack: () -> Unit,
    onOpenCreatePr: (String, String) -> Unit
) {
    val fileState by viewModel.fileState.collectAsStateWithLifecycle()
    val offlineRepo by viewModel.offlineRepo.collectAsStateWithLifecycle()
    val committing by viewModel.commitInProgress.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current

    val fileName = path.substringAfterLast('/')
    val language = remember(fileName) { SyntaxHighlighter.detectLanguage(fileName) }

    var initialized by remember { mutableStateOf(isNewFile) }
    var originalText by remember { mutableStateOf("") }
    var textValue by remember { mutableStateOf(TextFieldValue("")) }

    val undoStack = remember { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember { mutableStateListOf<TextFieldValue>() }

    LaunchedEffect(owner, name, branch, path, isNewFile) {
        viewModel.observeRepo(owner, name)
        if (!isNewFile) {
            viewModel.loadFile(owner, name, branch, path)
        }
    }

    LaunchedEffect(fileState) {
        if (!isNewFile && !initialized && fileState is UiState.Success) {
            val loaded = (fileState as UiState.Success).data.text
            originalText = loaded
            textValue = TextFieldValue(loaded)
            initialized = true
        }
    }

    val hasUnsavedChanges = textValue.text != originalText || (isNewFile && textValue.text.isNotEmpty())

    var fontSizeSp by remember { mutableIntStateOf(13) }
    var wordWrap by remember { mutableStateOf(false) }
    var showFindReplace by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var useRegex by remember { mutableStateOf(false) }
    var showCommitSheet by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = hasUnsavedChanges) {
        showDiscardDialog = true
    }

    fun applyEdit(next: TextFieldValue) {
        if (next.text != textValue.text) {
            undoStack.add(textValue)
            if (undoStack.size > 60) undoStack.removeAt(0)
            redoStack.clear()
        }
        textValue = next
    }

    fun insertSymbol(symbol: String) {
        val text = textValue.text
        val sel = textValue.selection
        val pair = when (symbol) {
            "{" -> "{}"
            "(" -> "()"
            "[" -> "[]"
            "\"" -> "\"\""
            "'" -> "''"
            "Tab" -> "    "
            else -> symbol
        }
        val start = sel.min.coerceIn(0, text.length)
        val end = sel.max.coerceIn(start, text.length)
        val replaced = text.replaceRange(start, end, pair)
        val cursorOffset = if (pair.length == 2 && symbol != "Tab") 1 else pair.length
        applyEdit(TextFieldValue(replaced, TextRange((start + cursorOffset).coerceIn(0, replaced.length))))
    }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = fileName,
            subtitle = if (hasUnsavedChanges) "$branch · Modified" else "$branch · $language",
            onNavigationClick = {
                if (hasUnsavedChanges) showDiscardDialog = true else onBack()
            },
            actions = {
                GlassButton(
                    onClick = {
                        if (undoStack.isNotEmpty()) {
                            redoStack.add(textValue)
                            textValue = undoStack.removeAt(undoStack.lastIndex)
                        }
                    },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Undo,
                    enabled = undoStack.isNotEmpty(),
                    contentDescription = "Undo"
                )
                GlassButton(
                    onClick = {
                        if (redoStack.isNotEmpty()) {
                            undoStack.add(textValue)
                            textValue = redoStack.removeAt(redoStack.lastIndex)
                        }
                    },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Redo,
                    enabled = redoStack.isNotEmpty(),
                    contentDescription = "Redo"
                )
                GlassButton(
                    onClick = { showFindReplace = !showFindReplace },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Search,
                    contentDescription = "Find and Replace"
                )
                if (offlineRepo != null) {
                    GlassButton(
                        onClick = {
                            viewModel.saveOfflineEdit(
                                owner = owner,
                                name = name,
                                branch = branch,
                                path = path,
                                content = textValue.text,
                                isNew = isNewFile,
                                onSuccess = {
                                    originalText = textValue.text
                                    statusBanner = "Saved offline — ready to push later"
                                },
                                onError = { err -> statusBanner = err }
                            )
                        },
                        style = GlassButtonStyle.Tonal,
                        icon = IconsaxBroken.CloudDownload,
                        text = "Offline",
                        contentDescription = "Save Offline"
                    )
                }
                GlassButton(
                    onClick = {
                        viewModel.stageChange(
                            StagedFileChange(
                                path = path,
                                action = if (isNewFile) StageAction.CREATE else StageAction.MODIFY,
                                content = textValue.text
                            )
                        )
                        statusBanner = "Staged $fileName for multi-file commit"
                    },
                    style = GlassButtonStyle.Secondary,
                    text = "Stage"
                )
                GlassButton(
                    onClick = { showCommitSheet = true },
                    style = GlassButtonStyle.Primary,
                    icon = IconsaxBroken.Check,
                    contentDescription = "Commit changes"
                )
            }
        )

        statusBanner?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = GitOpenGreen, modifier = Modifier.padding(horizontal = 20.dp))
        }

        AnimatedVisibility(visible = showFindReplace) {
            GlassCard(
                variant = GlassVariant.Thin,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassTextField(value = findQuery, onValueChange = { findQuery = it }, placeholder = "Find...")
                    GlassTextField(value = replaceQuery, onValueChange = { replaceQuery = it }, placeholder = "Replace with...")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GlassChip(label = "Regex", selected = useRegex, onClick = { useRegex = !useRegex })
                            GlassChip(label = "Wrap", selected = wordWrap, onClick = { wordWrap = !wordWrap })
                            GlassChip(label = "${fontSizeSp}sp", onClick = {
                                fontSizeSp = if (fontSizeSp >= 18) 11 else fontSizeSp + 2
                            })
                        }
                        GlassButton(
                            onClick = {
                                if (findQuery.isNotEmpty()) {
                                    val updated = runCatching {
                                        if (useRegex) textValue.text.replace(Regex(findQuery), replaceQuery)
                                        else textValue.text.replace(findQuery, replaceQuery)
                                    }.getOrNull()
                                    if (updated != null) applyEdit(TextFieldValue(updated))
                                }
                            },
                            style = GlassButtonStyle.Tonal,
                            text = "Replace All"
                        )
                    }
                }
            }
        }

        // Main Syntax-Highlighted Editor Canvas
        GlassSurface(
            variant = GlassVariant.Thin,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            val vScroll = rememberScrollState()
            val hScroll = rememberScrollState()
            val lines = remember(textValue.text) { textValue.text.split('\n') }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(vScroll)
                    .padding(10.dp)
            ) {
                // Line numbers gutter
                Column(modifier = Modifier.padding(end = 10.dp)) {
                    lines.forEachIndexed { idx, _ ->
                        Text(
                            text = (idx + 1).toString().padStart(3),
                            style = CodeTextStyle.copy(fontSize = fontSizeSp.sp, lineHeight = (fontSizeSp * 1.45f).sp),
                            color = palette.textMuted
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(if (wordWrap) Modifier else Modifier.horizontalScroll(hScroll))
                ) {
                    val highlighted = remember(textValue.text, language, palette.isDark, findQuery) {
                        SyntaxHighlighter.highlight(textValue.text, language, palette.isDark, findQuery)
                    }
                    // Render syntax-highlighted overlay + transparent editable BasicTextField
                    Text(
                        text = highlighted,
                        style = CodeTextStyle.copy(fontSize = fontSizeSp.sp, lineHeight = (fontSizeSp * 1.45f).sp),
                        softWrap = wordWrap
                    )
                    BasicTextField(
                        value = textValue,
                        onValueChange = { incoming ->
                            // Auto-indent on Enter
                            if (incoming.text.length == textValue.text.length + 1 &&
                                incoming.selection.start > 0 &&
                                incoming.text[incoming.selection.start - 1] == '\n'
                            ) {
                                val pos = incoming.selection.start - 1
                                val prevLineStart = incoming.text.lastIndexOf('\n', pos - 1) + 1
                                val indent = incoming.text.substring(prevLineStart, pos).takeWhile { it == ' ' || it == '\t' }
                                if (indent.isNotEmpty()) {
                                    val withIndent = incoming.text.replaceRange(pos + 1, pos + 1, indent)
                                    applyEdit(TextFieldValue(withIndent, TextRange(pos + 1 + indent.length)))
                                    return@BasicTextField
                                }
                            }
                            applyEdit(incoming)
                        },
                        textStyle = CodeTextStyle.copy(
                            color = androidx.compose.ui.graphics.Color.Transparent,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.45f).sp
                        ),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 280.dp)
                    )
                }
            }
        }

        // Extra Developer Key Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Tab", "{", "}", "(", ")", "[", "]", ";", "=", "\"", "'", "<", ">", "/").forEach { sym ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.regularFillTop)
                        .clickable { insertSymbol(sym) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(sym, style = CodeTextStyle, color = palette.textPrimary)
                }
            }
        }
    }

    if (showCommitSheet) {
        CommitStagedSheet(
            currentBranch = branch,
            staged = listOf(
                StagedFileChange(
                    path = path,
                    action = if (isNewFile) StageAction.CREATE else StageAction.MODIFY,
                    content = textValue.text
                )
            ),
            committing = committing,
            onRemoveStaged = { showCommitSheet = false },
            onDismiss = { showCommitSheet = false },
            onCommit = { targetBranch, createBranch, message, openPr ->
                viewModel.commitSingleFile(
                    owner, name, branch, targetBranch, createBranch, message,
                    StagedFileChange(
                        path = path,
                        action = if (isNewFile) StageAction.CREATE else StageAction.MODIFY,
                        content = textValue.text
                    ),
                    onSuccess = { sha ->
                        originalText = textValue.text
                        showCommitSheet = false
                        statusBanner = "Committed ${sha.take(7)}"
                        if (openPr && createBranch) onOpenCreatePr(targetBranch, branch)
                        else onBack()
                    },
                    onError = { err -> statusBanner = err }
                )
            }
        )
    }

    if (showDiscardDialog) {
        GlassDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = "Discard unsaved changes?",
            subtitle = "You have uncommitted edits in $fileName.",
            confirmText = "Discard",
            confirmStyle = GlassButtonStyle.Danger,
            onConfirm = {
                showDiscardDialog = false
                onBack()
            }
        )
    }
}
