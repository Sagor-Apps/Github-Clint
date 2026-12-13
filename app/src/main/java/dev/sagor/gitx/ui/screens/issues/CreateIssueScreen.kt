package dev.sagor.gitx.ui.screens.issues

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.ui.components.common.MarkdownRenderer
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.LocalGlassPalette

@Composable
fun CreateIssueScreen(
    owner: String,
    name: String,
    viewModel: IssuesViewModel,
    onBack: () -> Unit,
    onCreated: (Int) -> Unit
) {
    val labels by viewModel.labels.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current

    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var selectedLabels by remember { mutableStateOf<Set<String>>(emptySet()) }
    var assigneesInput by remember { mutableStateOf("") }
    var previewMode by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "New Issue",
            subtitle = "$owner/$name",
            onNavigationClick = onBack,
            actions = {
                GlassButton(
                    onClick = {
                        if (title.isNotBlank()) {
                            val assignees = assigneesInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                            viewModel.createIssue(owner, name, title.trim(), body, selectedLabels.toList(), assignees) { created ->
                                onCreated(created.number)
                            }
                        }
                    },
                    style = GlassButtonStyle.Primary,
                    icon = IconsaxBroken.Send,
                    text = "Submit"
                )
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassTextField(value = title, onValueChange = { title = it }, label = "Title", placeholder = "Concise summary of the issue")

            GlassSegmentedControl(
                options = listOf("Write", "Preview"),
                selectedIndex = if (previewMode) 1 else 0,
                onSelect = { previewMode = it == 1 }
            )

            if (!previewMode) {
                // Markdown Formatting Toolbar
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "Bold" to "**bold**",
                        "Italic" to "*italic*",
                        "Code" to "`code`",
                        "CodeBlock" to "\n```\n\n```\n",
                        "Task" to "\n- [ ] ",
                        "Quote" to "\n> ",
                        "Link" to "[text](https://)",
                        "@Mention" to "@",
                        "#Issue" to "#",
                        "🚀" to "🚀"
                    ).forEach { (label, snippet) ->
                        GlassChip(label = label, onClick = { body += snippet })
                    }
                }

                GlassTextField(
                    value = body,
                    onValueChange = { body = it },
                    placeholder = "Describe the bug, feature request, or steps to reproduce...",
                    singleLine = false,
                    minLines = 8,
                    maxLines = 20
                )
            } else {
                GlassCard(variant = GlassVariant.Regular) {
                    if (body.isBlank()) {
                        Text("Nothing to preview", style = MaterialTheme.typography.bodyMedium, color = palette.textMuted)
                    } else {
                        MarkdownRenderer(markdown = body)
                    }
                }
            }

            if (labels.isNotEmpty()) {
                Text("Labels", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    labels.forEach { lbl ->
                        val sel = lbl.name in selectedLabels
                        GlassChip(
                            label = lbl.name,
                            selected = sel,
                            onClick = {
                                selectedLabels = if (sel) selectedLabels - lbl.name else selectedLabels + lbl.name
                            }
                        )
                    }
                }
            }

            GlassTextField(
                value = assigneesInput,
                onValueChange = { assigneesInput = it },
                label = "Assignees (comma-separated logins)",
                placeholder = "octocat, dev-user"
            )
            Spacer(Modifier.height(40.dp))
        }
    }
}
