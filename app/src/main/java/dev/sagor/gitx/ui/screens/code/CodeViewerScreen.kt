package dev.sagor.gitx.ui.screens.code

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.common.MarkdownRenderer
import dev.sagor.gitx.ui.components.common.SyntaxHighlighter
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.CodeTextStyle
import dev.sagor.gitx.ui.theme.GitOpenGreen
import dev.sagor.gitx.ui.theme.GitWarningAmber
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.LocalGlassPalette
import dev.sagor.gitx.util.IntentUtils.shareText
import dev.sagor.gitx.util.TimeUtils
import kotlinx.coroutines.launch

@Composable
fun CodeViewerScreen(
    owner: String,
    name: String,
    branch: String,
    path: String,
    viewModel: CodeViewModel,
    onBack: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenHistory: () -> Unit,
    defaultFontSizeSp: Int = 13,
    defaultLineNumbers: Boolean = true,
    defaultWordWrap: Boolean = false
) {
    LaunchedEffect(owner, name, branch, path) {
        viewModel.loadFile(owner, name, branch, path)
    }

    val fileState by viewModel.fileState.collectAsStateWithLifecycle()
    val blameList by viewModel.blameState.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val markdownScrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }

    val fileName = path.substringAfterLast('/')
    val language = remember(fileName) { SyntaxHighlighter.detectLanguage(fileName) }
    val isImage = remember(fileName) {
        fileName.lowercase().substringAfterLast('.', "") in listOf("png", "jpg", "jpeg", "gif", "webp", "svg")
    }
    val isMarkdown = remember(fileName) { fileName.endsWith(".md", true) || fileName.endsWith(".markdown", true) }

    var fontSizeSp by remember(defaultFontSizeSp) { mutableFloatStateOf(defaultFontSizeSp.toFloat()) }
    var wordWrap by remember(defaultWordWrap) { mutableStateOf(defaultWordWrap) }
    var showLineNumbers by remember(defaultLineNumbers) { mutableStateOf(defaultLineNumbers) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showGoToLine by remember { mutableStateOf(false) }
    var goToLineInput by remember { mutableStateOf("") }
    var previewMarkdown by remember { mutableStateOf(isMarkdown) }
    var showBlame by remember { mutableStateOf(false) }
    var selectedLine by remember { mutableStateOf<Int?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = fileName,
            subtitle = "$branch · $language",
            onNavigationClick = onBack,
            actions = {
                if (!isImage) {
                    GlassButton(
                        onClick = onOpenEditor,
                        style = GlassButtonStyle.Icon,
                        icon = IconsaxBroken.Edit,
                        contentDescription = "Edit file"
                    )
                }
                GlassButton(
                    onClick = { showSearchBar = !showSearchBar },
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.Search,
                    contentDescription = "Search in file"
                )
                Box {
                    GlassButton(
                        onClick = { menuExpanded = true },
                        style = GlassButtonStyle.Icon,
                        icon = IconsaxBroken.MoreVertical,
                        contentDescription = "Viewer options"
                    )
                    GlassMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        items = buildList {
                            if (isMarkdown) {
                                add(GlassMenuItem(if (previewMarkdown) "Show Raw Source" else "Preview Markdown", IconsaxBroken.Eye) {
                                    previewMarkdown = !previewMarkdown
                                })
                            }
                            add(GlassMenuItem(if (wordWrap) "Disable Word Wrap" else "Enable Word Wrap", IconsaxBroken.WrapText) {
                                wordWrap = !wordWrap
                            })
                            add(GlassMenuItem("Go to Line", IconsaxBroken.Sort) { showGoToLine = true })
                            add(GlassMenuItem(if (showBlame) "Hide Blame" else "Blame View", IconsaxBroken.User) {
                                showBlame = !showBlame
                                if (showBlame && blameList.isEmpty()) viewModel.loadBlame(owner, name, branch, path)
                            })
                            add(GlassMenuItem("File History", IconsaxBroken.GitCommit) { onOpenHistory() })
                            add(GlassMenuItem("Zoom In Font", IconsaxBroken.Add) { fontSizeSp = (fontSizeSp + 2f).coerceAtMost(24f) })
                            add(GlassMenuItem("Zoom Out Font", IconsaxBroken.Minus) { fontSizeSp = (fontSizeSp - 2f).coerceAtLeast(9f) })
                            add(GlassMenuItem("Share Permalink", IconsaxBroken.Share) {
                                val lineSuffix = selectedLine?.let { "#L$it" }.orEmpty()
                                val url = "https://github.com/$owner/$name/blob/$branch/$path$lineSuffix"
                                context.shareText(url, "Share Link")
                            })
                        }
                    )
                }
            }
        )

        AnimatedVisibility(visible = showSearchBar) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                GlassSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Find in $fileName..."
                )
            }
        }

        toastMsg?.let { msg ->
            Text(msg, style = MaterialTheme.typography.labelMedium, color = palette.accent, modifier = Modifier.padding(horizontal = 20.dp))
        }

        selectedLine?.let { lineNum ->
            GlassCard(
                variant = GlassVariant.Tinted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Line $lineNum selected", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                    GlassButton(
                        onClick = {
                            val permalink = "https://github.com/$owner/$name/blob/$branch/$path#L$lineNum"
                            clipboard.setText(AnnotatedString(permalink))
                            toastMsg = "Copied permalink for line $lineNum"
                        },
                        style = GlassButtonStyle.Secondary,
                        icon = IconsaxBroken.Copy,
                        text = "Copy Permalink"
                    )
                }
            }
        }

        when (val s = fileState) {
            is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 6) }
            is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadFile(owner, name, branch, path) })
            is UiState.Success -> {
                val data = s.data
                if (data.fromCache || data.contentMeta.isLocallyModified || data.contentMeta.isLocallyCreated) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (data.fromCache) {
                            GlassBadge("Offline Cache", GitOpenGreen)
                        }
                        if (data.contentMeta.isLocallyCreated) {
                            GlassBadge("New Offline File", GitOpenGreen)
                        } else if (data.contentMeta.isLocallyModified) {
                            GlassBadge("Edited Offline", GitWarningAmber)
                        }
                    }
                }

                if (isImage) {
                    var scale by remember { mutableFloatStateOf(1f) }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, _, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(0.5f, 5f)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = data.contentMeta.downloadUrl ?: data.contentMeta.htmlUrl,
                            contentDescription = fileName,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                                .graphicsLayer { scaleX = scale; scaleY = scale }
                        )
                    }
                } else if (previewMarkdown) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(markdownScrollState)
                            .padding(20.dp)
                    ) {
                        GlassCard(variant = GlassVariant.Regular) {
                            MarkdownRenderer(markdown = data.text)
                        }
                    }
                } else {
                    val lines = remember(data.text) { data.text.lines() }
                    val hScroll = rememberScrollState()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        GlassSurface(
                            variant = GlassVariant.Thin,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (wordWrap) Modifier else Modifier.horizontalScroll(hScroll))
                                    .padding(10.dp)
                            ) {
                                LazyColumn(state = listState) {
                                    itemsIndexed(lines) { index, lineText ->
                                        val lineNum = index + 1
                                        val isLineSelected = selectedLine == lineNum
                                        val highlighted = remember(lineText, language, palette.isDark, searchQuery) {
                                            SyntaxHighlighter.highlight(lineText, language, palette.isDark, searchQuery)
                                        }
                                        val blameInfo = if (showBlame) {
                                            blameList.find { lineNum in it.startingLine..it.endingLine }
                                        } else null

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    if (isLineSelected) palette.accent.copy(alpha = 0.22f) else Color.Transparent
                                                )
                                                .clickable { selectedLine = if (isLineSelected) null else lineNum }
                                                .padding(vertical = 1.5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (showLineNumbers) {
                                                Text(
                                                    text = lineNum.toString().padStart(4),
                                                    style = CodeTextStyle.copy(fontSize = fontSizeSp.sp),
                                                    color = palette.textMuted
                                                )
                                            }
                                            if (blameInfo != null) {
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "${blameInfo.authorLogin.take(8).padEnd(8)} ${blameInfo.commitSha.take(6)}",
                                                    style = CodeTextStyle.copy(fontSize = (fontSizeSp - 2).sp),
                                                    color = palette.accent
                                                )
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                text = highlighted,
                                                style = CodeTextStyle.copy(
                                                    fontSize = fontSizeSp.sp,
                                                    lineHeight = (fontSizeSp * 1.45f).sp
                                                ),
                                                softWrap = wordWrap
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

    if (showGoToLine) {
        GlassDialog(
            onDismissRequest = { showGoToLine = false },
            title = "Go to Line",
            confirmText = "Jump",
            onConfirm = {
                val target = goToLineInput.toIntOrNull()
                if (target != null && target > 0) {
                    val lineCount = (fileState as? UiState.Success)?.data?.text?.lines()?.size ?: 1
                    val clampedLine = target.coerceIn(1, lineCount.coerceAtLeast(1))
                    showGoToLine = false
                    selectedLine = clampedLine
                    scope.launch { listState.animateScrollToItem((clampedLine - 1).coerceAtLeast(0)) }
                }
            }
        ) {
            GlassTextField(value = goToLineInput, onValueChange = { goToLineInput = it }, placeholder = "Line number (e.g. 42)")
        }
    }
}
