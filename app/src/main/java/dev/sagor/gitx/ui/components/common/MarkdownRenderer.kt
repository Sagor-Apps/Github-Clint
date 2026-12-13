package dev.sagor.gitx.ui.components.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.sagor.gitx.ui.components.glass.GlassDivider
import dev.sagor.gitx.ui.components.glass.GlassSurface
import dev.sagor.gitx.ui.components.icons.IconsaxBroken
import dev.sagor.gitx.ui.theme.CodeTextStyle
import dev.sagor.gitx.ui.theme.GitInfoCyan
import dev.sagor.gitx.ui.theme.GitOpenGreen
import dev.sagor.gitx.ui.theme.GitWarningAmber
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.JetBrainsMonoFontFamily
import dev.sagor.gitx.ui.theme.LocalGlassPalette

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class CodeBlock(val language: String, val code: String) : MdBlock
    data class Quote(val text: String, val alertType: String? = null) : MdBlock
    data class ListItem(val text: String, val orderedIndex: Int? = null, val checked: Boolean? = null) : MdBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock
    data class ImageBlock(val alt: String, val url: String) : MdBlock
    data object Divider : MdBlock
}

@Composable
fun MarkdownRenderer(
    markdown: String,
    modifier: Modifier = Modifier,
    onLinkClick: (String) -> Unit = {},
    onMentionClick: (String) -> Unit = {},
    onIssueClick: (Int) -> Unit = {}
) {
    val palette = LocalGlassPalette.current
    val clipboard = LocalClipboardManager.current
    val blocks = remember(markdown) { parseMarkdown(replaceEmojiShortcodes(markdown)) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.headlineLarge
                        2 -> MaterialTheme.typography.headlineMedium
                        else -> MaterialTheme.typography.titleMedium
                    }
                    Text(
                        text = formatInline(block.text, palette.accent, palette.textPrimary, palette.textMuted),
                        style = style,
                        color = palette.textPrimary
                    )
                    if (block.level <= 2) GlassDivider()
                }
                is MdBlock.Paragraph -> {
                    val annotated = formatInline(block.text, palette.accent, palette.textPrimary, palette.textMuted)
                    @Suppress("DEPRECATION")
                    ClickableText(
                        text = annotated,
                        style = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                        onClick = { offset ->
                            annotated.getStringAnnotations("URL", offset, offset).firstOrNull()?.let {
                                onLinkClick(it.item)
                            }
                            annotated.getStringAnnotations("MENTION", offset, offset).firstOrNull()?.let {
                                onMentionClick(it.item)
                            }
                            annotated.getStringAnnotations("ISSUE", offset, offset).firstOrNull()?.let {
                                it.item.toIntOrNull()?.let(onIssueClick)
                            }
                        }
                    )
                }
                is MdBlock.CodeBlock -> {
                    val isMermaid = block.language.equals("mermaid", ignoreCase = true)
                    GlassSurface(
                        variant = GlassVariant.Thin,
                        shape = RoundedCornerShape(14.dp),
                        elevation = 0.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.divider.copy(alpha = 0.45f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isMermaid) "Mermaid Diagram (Source)" else block.language.ifBlank { "code" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                                Icon(
                                    imageVector = IconsaxBroken.Copy,
                                    contentDescription = "Copy code",
                                    tint = palette.textSecondary,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { clipboard.setText(AnnotatedString(block.code)) }
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = SyntaxHighlighter.highlight(
                                        code = block.code,
                                        language = block.language,
                                        isDark = palette.isDark
                                    ),
                                    style = CodeTextStyle
                                )
                            }
                        }
                    }
                }
                is MdBlock.Quote -> {
                    val borderColor = when (block.alertType) {
                        "TIP" -> GitOpenGreen
                        "WARNING", "CAUTION" -> GitWarningAmber
                        "NOTE", "IMPORTANT" -> GitInfoCyan
                        else -> palette.accent
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(borderColor.copy(alpha = 0.08f))
                            .padding(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(20.dp)
                                .background(borderColor)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = formatInline(block.text, palette.accent, palette.textSecondary, palette.textMuted),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
                is MdBlock.ListItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        if (block.checked != null) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 3.dp, end = 8.dp)
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (block.checked) palette.accent else Color.Transparent)
                                    .border(1.dp, palette.accent, RoundedCornerShape(5.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (block.checked) {
                                    Icon(
                                        imageVector = IconsaxBroken.Tick,
                                        contentDescription = "Checked",
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = if (block.orderedIndex != null) "${block.orderedIndex}." else "•",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                color = palette.accent,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                        }
                        Text(
                            text = formatInline(block.text, palette.accent, palette.textPrimary, palette.textMuted),
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MdBlock.Table -> {
                    GlassSurface(
                        variant = GlassVariant.Thin,
                        shape = RoundedCornerShape(14.dp),
                        elevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .background(palette.accent.copy(alpha = 0.16f))
                                    .padding(vertical = 8.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                block.headers.forEach { cell ->
                                    Text(
                                        text = cell,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.textPrimary,
                                        modifier = Modifier.width(120.dp)
                                    )
                                }
                            }
                            block.rows.forEach { row ->
                                Row(
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    row.forEach { cell ->
                                        Text(
                                            text = cell,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary,
                                            modifier = Modifier.width(120.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                is MdBlock.ImageBlock -> {
                    AsyncImage(
                        model = block.url,
                        contentDescription = block.alt,
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
                MdBlock.Divider -> GlassDivider()
            }
        }
    }
}

private fun parseMarkdown(md: String): List<MdBlock> {
    val lines = md.replace("\r\n", "\n").split('\n')
    val blocks = mutableListOf<MdBlock>()
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        when {
            trimmed.isEmpty() -> i++
            trimmed.startsWith("```") -> {
                val lang = trimmed.removePrefix("```").trim()
                val sb = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    sb.append(lines[i]).append('\n')
                    i++
                }
                if (i < lines.size) i++
                blocks.add(MdBlock.CodeBlock(lang, sb.toString().trimEnd('\n')))
            }
            trimmed.startsWith("#") -> {
                val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 6)
                blocks.add(MdBlock.Heading(level, trimmed.drop(level).trim()))
                i++
            }
            trimmed == "---" || trimmed == "***" -> {
                blocks.add(MdBlock.Divider)
                i++
            }
            trimmed.startsWith(">") -> {
                val quoteText = trimmed.removePrefix(">").trim()
                val alertMatch = Regex("^\\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)\\](.*)").find(quoteText)
                if (alertMatch != null) {
                    blocks.add(MdBlock.Quote(alertMatch.groupValues[2].trim(), alertMatch.groupValues[1]))
                } else {
                    blocks.add(MdBlock.Quote(quoteText))
                }
                i++
            }
            trimmed.startsWith("|") && i + 1 < lines.size && lines[i + 1].trim().contains("---") -> {
                val headers = trimmed.trim('|').split('|').map { it.trim() }
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size && lines[i].trim().startsWith("|")) {
                    rows.add(lines[i].trim().trim('|').split('|').map { it.trim() })
                    i++
                }
                blocks.add(MdBlock.Table(headers, rows))
            }
            trimmed.startsWith("- [x] ") || trimmed.startsWith("- [X] ") -> {
                blocks.add(MdBlock.ListItem(trimmed.drop(6), checked = true))
                i++
            }
            trimmed.startsWith("- [ ] ") -> {
                blocks.add(MdBlock.ListItem(trimmed.drop(6), checked = false))
                i++
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                blocks.add(MdBlock.ListItem(trimmed.drop(2)))
                i++
            }
            Regex("^\\d+\\.\\s+.*").matches(trimmed) -> {
                val num = trimmed.substringBefore('.').toIntOrNull()
                blocks.add(MdBlock.ListItem(trimmed.substringAfter('.').trim(), orderedIndex = num))
                i++
            }
            Regex("^!\\[([^\\]]*)\\]\\(([^)]+)\\)$").matches(trimmed) -> {
                val m = Regex("^!\\[([^\\]]*)\\]\\(([^)]+)\\)$").find(trimmed)!!
                blocks.add(MdBlock.ImageBlock(m.groupValues[1], m.groupValues[2]))
                i++
            }
            else -> {
                val para = StringBuilder(line)
                i++
                while (i < lines.size) {
                    val next = lines[i].trim()
                    if (next.isEmpty() || next.startsWith("#") || next.startsWith("```") ||
                        next.startsWith(">") || next.startsWith("- ") || next.startsWith("* ") ||
                        next.startsWith("|") || next == "---"
                    ) break
                    para.append(' ').append(next)
                    i++
                }
                blocks.add(MdBlock.Paragraph(para.toString()))
            }
        }
    }
    return blocks
}

private fun formatInline(
    text: String,
    accent: Color,
    primary: Color,
    muted: Color
): AnnotatedString = buildAnnotatedString {
    var i = 0
    val n = text.length
    while (i < n) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = primary)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append('*'); i++
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            background = accent.copy(alpha = 0.16f),
                            color = primary
                        )
                    ) {
                        append(" ${text.substring(i + 1, end)} ")
                    }
                    i = end + 1
                } else {
                    append('`'); i++
                }
            }
            text.startsWith("~~", i) -> {
                val end = text.indexOf("~~", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = muted)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append('~'); i++
                }
            }
            text[i] == '[' -> {
                val closeBracket = text.indexOf(']', i + 1)
                if (closeBracket > i && closeBracket + 1 < n && text[closeBracket + 1] == '(') {
                    val closeParen = text.indexOf(')', closeBracket + 2)
                    if (closeParen > closeBracket + 2) {
                        val label = text.substring(i + 1, closeBracket)
                        val url = text.substring(closeBracket + 2, closeParen)
                        pushStringAnnotation("URL", url)
                        withStyle(SpanStyle(color = accent, textDecoration = TextDecoration.Underline)) {
                            append(label)
                        }
                        pop()
                        i = closeParen + 1
                    } else {
                        append('['); i++
                    }
                } else {
                    append('['); i++
                }
            }
            text[i] == '@' && (i == 0 || text[i - 1].isWhitespace()) -> {
                var j = i + 1
                while (j < n && (text[j].isLetterOrDigit() || text[j] == '-' || text[j] == '_')) j++
                if (j > i + 1) {
                    val user = text.substring(i + 1, j)
                    pushStringAnnotation("MENTION", user)
                    withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) {
                        append("@$user")
                    }
                    pop()
                    i = j
                } else {
                    append('@'); i++
                }
            }
            text[i] == '#' && (i == 0 || text[i - 1].isWhitespace()) -> {
                var j = i + 1
                while (j < n && text[j].isDigit()) j++
                if (j > i + 1) {
                    val issue = text.substring(i + 1, j)
                    pushStringAnnotation("ISSUE", issue)
                    withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) {
                        append("#$issue")
                    }
                    pop()
                    i = j
                } else {
                    append('#'); i++
                }
            }
            text[i] == '*' || text[i] == '_' -> {
                val marker = text[i]
                val end = text.indexOf(marker, i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(marker); i++
                }
            }
            else -> {
                append(text[i])
                i++
            }
        }
    }
}

private fun replaceEmojiShortcodes(input: String): String {
    val map = mapOf(
        ":rocket:" to "🚀", ":sparkles:" to "✨", ":bug:" to "🐛", ":fire:" to "🔥",
        ":heart:" to "❤️", ":+1:" to "👍", ":-1:" to "👎", ":tada:" to "🎉",
        ":white_check_mark:" to "✅", ":warning:" to "⚠️", ":bulb:" to "💡",
        ":eyes:" to "👀", ":star:" to "⭐", ":wrench:" to "🔧", ":memo:" to "📝"
    )
    var out = input
    map.forEach { (k, v) -> out = out.replace(k, v) }
    return out
}
