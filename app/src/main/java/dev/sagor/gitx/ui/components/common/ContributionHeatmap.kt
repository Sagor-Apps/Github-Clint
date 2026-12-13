package dev.sagor.gitx.ui.components.common

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.sagor.gitx.domain.model.ContributionDay
import dev.sagor.gitx.ui.components.glass.GlassCard
import dev.sagor.gitx.ui.components.glass.GlassChip
import dev.sagor.gitx.ui.theme.ContribDarkLevels
import dev.sagor.gitx.ui.theme.ContribLightLevels
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.LocalGlassPalette

@Composable
fun ContributionHeatmap(
    totalContributions: Int,
    weeks: List<List<ContributionDay>>,
    currentStreak: Int,
    longestStreak: Int,
    selectedYear: Int,
    availableYears: List<Int>,
    onYearChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    val levels = if (palette.isDark) ContribDarkLevels else ContribLightLevels

    GlassCard(
        variant = GlassVariant.Regular,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "$totalContributions contributions",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = "Streak: ${currentStreak}d current · ${longestStreak}d best",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            availableYears.forEach { year ->
                GlassChip(
                    label = year.toString(),
                    selected = year == selectedYear,
                    onClick = { onYearChange(year) }
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        if (weeks.isEmpty()) {
            Text(
                text = "Contribution graph loads when connected to GitHub GraphQL.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        } else {
            val scroll = rememberScrollState(initial = Int.MAX_VALUE)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scroll),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                weeks.forEach { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (dayIdx in 0 until 7) {
                            val day = week.getOrNull(dayIdx)
                            val level = (day?.level ?: 0).coerceIn(0, levels.lastIndex)
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(levels[level])
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Less ", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                levels.forEach { col ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .size(9.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(col)
                    )
                }
                Text(" More", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            }
        }
    }
}
