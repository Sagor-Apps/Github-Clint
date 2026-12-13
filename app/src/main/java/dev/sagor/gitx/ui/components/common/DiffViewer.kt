package dev.sagor.gitx.ui.components.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.sagor.gitx.ui.components.glass.GlassSurface
import dev.sagor.gitx.ui.components.icons.IconsaxBroken
import dev.sagor.gitx.ui.theme.CodeTextStyle
import dev.sagor.gitx.ui.theme.GitClosedRed
import dev.sagor.gitx.ui.theme.GitInfoCyan
import dev.sagor.gitx.ui.theme.GitOpenGreen
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.LocalGlassPalette

enum class DiffLineType {
    CONTEXT, ADDED, REMOVED
}

data class DiffLine(
    val type: DiffLineType,
    val oldLineNum: Int?,
    val newLineNum: Int?,
    val content: String
)

data class DiffHunk(
    val header: String,
    val lines: List<DiffLine>
)

fun parseUnifiedDiff(patch: String?): List<DiffHunk> {
    if (patch.isNullOrBlank()) return emptyList()
    val hunks = mutableListOf<DiffHunk>()
    var currentHeader = ""
    var currentLines = mutableListOf<DiffLine>()
    var oldLine = 0
    var newLine = 0
    val headerRegex = Regex("^@@ -(\\d+)(?:,\\d+)? \\+(\\d+)(?:,\\d+)? @@.*")

    patch.lines().forEach { line ->
        val match = headerRegex.find(line)
        if (match != null) {
            if (currentHeader.isNotEmpty() || currentLines.isNotEmpty()) {
                hunks.add(DiffHunk(currentHeader, currentLines))
            }
            currentHeader = line
            currentLines = mutableListOf()
            oldLine = match.groupValues[1].toIntOrNull() ?: 1
            newLine = match.groupValues[2].toIntOrNull() ?: 1
        } else if (line.startsWith("+")) {
            currentLines.add(DiffLine(DiffLineType.ADDED, null, newLine++, line.drop(1)))
        } else if (line.startsWith("-")) {
            currentLines.add(DiffLine(DiffLineType.REMOVED, oldLine++, null, line.drop(1)))
        } else {
            val content = if (line.startsWith(" ")) line.drop(1) else line
            currentLines.add(DiffLine(DiffLineType.CONTEXT, oldLine++, newLine++, content))
        }
    }
    if (currentHeader.isNotEmpty() || currentLines.isNotEmpty()) {
        hunks.add(DiffHunk(currentHeader, currentLines))
    }
    return hunks
}

@Composable
fun DiffViewer(
    patch: String?,
    splitMode: Boolean = false,
    modifier: Modifier = Modifier,
    onLineClick: ((DiffLine) -> Unit)? = null
) {
    val palette = LocalGlassPalette.current
    val hunks = remember(patch) { parseUnifiedDiff(patch) }
    val collapsedMap = remember { mutableStateMapOf<Int, Boolean>() }

    if (hunks.isEmpty()) {
        Text(
            text = "Binary file or diff unavailable",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textMuted,
            modifier = modifier.padding(12.dp)
        )
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        hunks.forEachIndexed { hunkIdx, hunk ->
            val collapsed = collapsedMap[hunkIdx] == true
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
                            .background(GitInfoCyan.copy(alpha = 0.14f))
                            .clickable { collapsedMap[hunkIdx] = !collapsed }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = hunk.header.ifBlank { "@@ Diff @@" },
                            style = CodeTextStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = GitInfoCyan,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (collapsed) IconsaxBroken.ChevronDown else IconsaxBroken.ChevronUp,
                            contentDescription = "Toggle hunk",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    if (!collapsed) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                if (!splitMode) {
                                    hunk.lines.forEach { line ->
                                        UnifiedDiffLineRow(line = line, onClick = onLineClick)
                                    }
                                } else {
                                    val paired = pairForSplit(hunk.lines)
                                    paired.forEach { (left, right) ->
                                        SplitDiffLineRow(left = left, right = right, onClick = onLineClick)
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

@Composable
private fun UnifiedDiffLineRow(
    line: DiffLine,
    onClick: ((DiffLine) -> Unit)?
) {
    val palette = LocalGlassPalette.current
    val bg = when (line.type) {
        DiffLineType.ADDED -> GitOpenGreen.copy(alpha = 0.14f)
        DiffLineType.REMOVED -> GitClosedRed.copy(alpha = 0.14f)
        DiffLineType.CONTEXT -> Color.Transparent
    }
    val prefix = when (line.type) {
        DiffLineType.ADDED -> "+"
        DiffLineType.REMOVED -> "-"
        DiffLineType.CONTEXT -> " "
    }
    val prefixColor = when (line.type) {
        DiffLineType.ADDED -> GitOpenGreen
        DiffLineType.REMOVED -> GitClosedRed
        DiffLineType.CONTEXT -> palette.textMuted
    }

    Row(
        modifier = Modifier
            .background(bg)
            .then(if (onClick != null) Modifier.clickable { onClick(line) } else Modifier)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = line.oldLineNum?.toString()?.padStart(4) ?: "    ",
            style = CodeTextStyle,
            color = palette.textMuted
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = line.newLineNum?.toString()?.padStart(4) ?: "    ",
            style = CodeTextStyle,
            color = palette.textMuted
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = prefix,
            style = CodeTextStyle.copy(fontWeight = FontWeight.Bold),
            color = prefixColor
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = line.content,
            style = CodeTextStyle,
            color = palette.textPrimary
        )
    }
}

@Composable
private fun SplitDiffLineRow(
    left: DiffLine?,
    right: DiffLine?,
    onClick: ((DiffLine) -> Unit)?
) {
    val palette = LocalGlassPalette.current
    Row(modifier = Modifier.padding(vertical = 1.dp)) {
        Box(
            modifier = Modifier
                .width(280.dp)
                .background(
                    if (left?.type == DiffLineType.REMOVED) GitClosedRed.copy(alpha = 0.14f) else Color.Transparent
                )
                .then(if (onClick != null && left != null) Modifier.clickable { onClick(left) } else Modifier)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = "${left?.oldLineNum?.toString()?.padStart(3) ?: "   "} ${left?.content ?: ""}",
                style = CodeTextStyle,
                color = palette.textPrimary
            )
        }
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .width(280.dp)
                .background(
                    if (right?.type == DiffLineType.ADDED) GitOpenGreen.copy(alpha = 0.14f) else Color.Transparent
                )
                .then(if (onClick != null && right != null) Modifier.clickable { onClick(right) } else Modifier)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = "${right?.newLineNum?.toString()?.padStart(3) ?: "   "} ${right?.content ?: ""}",
                style = CodeTextStyle,
                color = palette.textPrimary
            )
        }
    }
}

private fun pairForSplit(lines: List<DiffLine>): List<Pair<DiffLine?, DiffLine?>> {
    val result = mutableListOf<Pair<DiffLine?, DiffLine?>>()
    var i = 0
    while (i < lines.size) {
        val cur = lines[i]
        when (cur.type) {
            DiffLineType.CONTEXT -> {
                result.add(cur to cur)
                i++
            }
            DiffLineType.REMOVED -> {
                val removed = mutableListOf<DiffLine>()
                while (i < lines.size && lines[i].type == DiffLineType.REMOVED) {
                    removed.add(lines[i])
                    i++
                }
                val added = mutableListOf<DiffLine>()
                while (i < lines.size && lines[i].type == DiffLineType.ADDED) {
                    added.add(lines[i])
                    i++
                }
                val max = maxOf(removed.size, added.size)
                for (k in 0 until max) {
                    result.add(removed.getOrNull(k) to added.getOrNull(k))
                }
            }
            DiffLineType.ADDED -> {
                result.add(null to cur)
                i++
            }
        }
    }
    return result
}
