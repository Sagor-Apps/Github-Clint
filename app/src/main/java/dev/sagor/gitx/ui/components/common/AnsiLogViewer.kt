package dev.sagor.gitx.ui.components.common

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.sagor.gitx.ui.components.glass.GlassSurface
import dev.sagor.gitx.ui.theme.CodeTextStyle
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.LocalGlassPalette

@Composable
fun AnsiLogViewer(
    rawLogs: String,
    searchQuery: String = "",
    autoScroll: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val lines = remember(rawLogs) { rawLogs.lines() }
    val listState = rememberLazyListState()

    LaunchedEffect(lines.size, autoScroll) {
        if (autoScroll && lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.lastIndex)
        }
    }

    GlassSurface(
        variant = GlassVariant.Thin,
        shape = RoundedCornerShape(16.dp),
        elevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(10.dp)
        ) {
            LazyColumn(state = listState) {
                itemsIndexed(lines) { index, line ->
                    val matches = searchQuery.isNotBlank() && line.contains(searchQuery, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .background(if (matches) Color(0x44F59E0B) else Color.Transparent)
                            .padding(vertical = 1.dp)
                    ) {
                        Text(
                            text = (index + 1).toString().padStart(4),
                            style = CodeTextStyle,
                            color = palette.textMuted
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = parseAnsiLine(line, palette.textPrimary),
                            style = CodeTextStyle
                        )
                    }
                }
            }
        }
    }
}

private fun parseAnsiLine(line: String, defaultColor: Color): AnnotatedString {
    val ansiRegex = Regex("\u001B\\[([0-9;]*)m")
    return buildAnnotatedString {
        var currentColor = defaultColor
        var isBold = false
        var lastIndex = 0
        ansiRegex.findAll(line).forEach { match ->
            if (match.range.first > lastIndex) {
                withStyle(
                    SpanStyle(
                        color = currentColor,
                        fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal
                    )
                ) {
                    append(line.substring(lastIndex, match.range.first))
                }
            }
            val codes = match.groupValues[1].split(';').mapNotNull { it.toIntOrNull() }
            codes.forEach { code ->
                when (code) {
                    0 -> {
                        currentColor = defaultColor
                        isBold = false
                    }
                    1 -> isBold = true
                    31, 91 -> currentColor = Color(0xFFEF4444)
                    32, 92 -> currentColor = Color(0xFF22C55E)
                    33, 93 -> currentColor = Color(0xFFF59E0B)
                    34, 94 -> currentColor = Color(0xFF3B82F6)
                    35, 95 -> currentColor = Color(0xFFA855F7)
                    36, 96 -> currentColor = Color(0xFF06B6D4)
                    37, 97 -> currentColor = Color(0xFFE2E8F0)
                }
            }
            lastIndex = match.range.last + 1
        }
        if (lastIndex < line.length) {
            withStyle(
                SpanStyle(
                    color = currentColor,
                    fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal
                )
            ) {
                append(line.substring(lastIndex))
            }
        }
    }
}
