package dev.sagor.gitx.ui.screens.repos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.GitClosedRed
import dev.sagor.gitx.ui.theme.GitInfoCyan
import dev.sagor.gitx.ui.theme.GitOpenGreen
import dev.sagor.gitx.ui.theme.GitWarningAmber
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.LocalGlassPalette
import dev.sagor.gitx.ui.theme.languageColor

@Composable
fun InsightsScreen(
    owner: String,
    name: String,
    viewModel: RepoExtraViewModel,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit
) {
    LaunchedEffect(owner, name) { viewModel.loadInsights(owner, name) }
    val state by viewModel.insightsState.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Insights & Traffic",
            subtitle = "$owner/$name",
            onNavigationClick = onBack
        )

        when (val s = state) {
            is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
            is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadInsights(owner, name, forceRefresh = true) })
            is UiState.Success -> {
                val bundle = s.data
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 60.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Traffic Metrics
                    item {
                        GlassCard(variant = GlassVariant.Regular) {
                            Text("14-Day Traffic", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassCard(variant = GlassVariant.Thin, modifier = Modifier.weight(1f)) {
                                    Text("${bundle.traffic.viewsCount}", style = MaterialTheme.typography.titleLarge, color = palette.accent)
                                    Text("Views (${bundle.traffic.viewsUniques} unique)", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                }
                                GlassCard(variant = GlassVariant.Thin, modifier = Modifier.weight(1f)) {
                                    Text("${bundle.traffic.clonesCount}", style = MaterialTheme.typography.titleLarge, color = GitInfoCyan)
                                    Text("Clones (${bundle.traffic.clonesUniques} unique)", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                }
                            }
                            if (bundle.traffic.referrers.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text("Top Referrers", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                                bundle.traffic.referrers.take(5).forEach { (ref, count) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(ref, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                                        Text("$count visits", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                    }
                                }
                            }
                        }
                    }

                    // Languages Breakdown
                    if (bundle.languages.isNotEmpty()) {
                        item {
                            val total = bundle.languages.values.sum().coerceAtLeast(1L).toFloat()
                            GlassCard(variant = GlassVariant.Regular) {
                                Text("Languages Breakdown", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Spacer(Modifier.height(10.dp))
                                bundle.languages.entries.take(8).forEach { (lang, bytes) ->
                                    val fraction = (bytes / total).coerceIn(0f, 1f)
                                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(lang, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                                            Text("${(fraction * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        GlassProgress(progress = fraction, color = languageColor(lang))
                                    }
                                }
                            }
                        }
                    }

                    // Dependabot Alerts
                    item {
                        Text(
                            "Dependabot Security Alerts (${bundle.dependabotAlerts.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                    }
                    if (bundle.dependabotAlerts.isEmpty()) {
                        item {
                            GlassCard(variant = GlassVariant.Thin) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    androidx.compose.material3.Icon(IconsaxBroken.Shield, contentDescription = null, tint = GitOpenGreen)
                                    Text("No open Dependabot alerts or permission not granted.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                }
                            }
                        }
                    } else {
                        itemsIndexed(bundle.dependabotAlerts, key = { idx, it -> "dep_${it.number}_$idx" }) { _, alert ->
                            val sevColor = when (alert.severity.lowercase()) {
                                "critical", "high" -> GitClosedRed
                                "medium" -> GitWarningAmber
                                else -> GitInfoCyan
                            }
                            GlassCard(variant = GlassVariant.Thin) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassBadge(alert.severity.uppercase(), sevColor)
                                    Text(alert.packageName, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(alert.summary, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            }
                        }
                    }

                    // Contributors
                    item {
                        Text("Top Contributors (${bundle.contributors.size})", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    }
                    itemsIndexed(bundle.contributors.take(15), key = { idx, it -> "${it.id}_$idx" }) { _, contrib ->
                        GlassCard(variant = GlassVariant.Thin, onClick = { onOpenProfile(contrib.login) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GlassAvatar(url = contrib.avatarUrl, contentDescription = contrib.login, size = 36.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("@${contrib.login}", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, modifier = Modifier.weight(1f))
                                androidx.compose.material3.Icon(IconsaxBroken.ChevronRight, contentDescription = null, tint = palette.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}
