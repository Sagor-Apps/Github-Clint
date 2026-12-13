package dev.sagor.gitx.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.*
import dev.sagor.gitx.util.IntentUtils.shareText
import dev.sagor.gitx.util.TimeUtils
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onAddAccount: () -> Unit,
    onAllAccountsLoggedOut: () -> Unit
) {
    val s by viewModel.settings.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val active by viewModel.activeAccount.collectAsStateWithLifecycle()
    val rate by viewModel.rateLimit.collectAsStateWithLifecycle()
    val cacheBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    val offlineBytes by viewModel.offlineSizeBytes.collectAsStateWithLifecycle()
    val offlineRepos by viewModel.offlineRepos.collectAsStateWithLifecycle()
    val syncState by viewModel.offlineSyncState.collectAsStateWithLifecycle()
    val hasPin by viewModel.hasPin.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()

    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var showPinDialog by rememberSaveable { mutableStateOf(false) }
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Settings",
            subtitle = "Liquid Glass & Gitx Preferences",
            onNavigationClick = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            statusMsg?.let { msg ->
                GlassCard(variant = GlassVariant.Tinted, onClick = viewModel::clearStatus) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                }
            }

            // Appearance & Liquid Glass
            GlassCard(variant = GlassVariant.Regular) {
                SectionHeader("Appearance & Liquid Glass", IconsaxBroken.Palette)
                Spacer(Modifier.height(10.dp))
                Text("Theme Mode", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Spacer(Modifier.height(6.dp))
                GlassSegmentedControl(
                    options = listOf("System", "Light", "Dark", "AMOLED"),
                    selectedIndex = ThemeMode.entries.indexOfFirst { it.name == s.themeMode }.coerceAtLeast(2),
                    onSelect = { idx -> viewModel.updateSettings { it.copy(themeMode = ThemeMode.entries[idx].name) } }
                )

                Spacer(Modifier.height(12.dp))
                Text("Accent Color", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccentPresets.forEach { preset ->
                        val selected = s.accentPresetId == preset.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                viewModel.updateSettings { it.copy(accentPresetId = preset.id) }
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(preset.primary)
                                    .then(
                                        if (selected) Modifier.border(2.5.dp, Color.White, CircleShape)
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(IconsaxBroken.Tick, contentDescription = preset.name, tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(preset.name.substringBefore(" "), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(IconsaxBroken.CornerRadius, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                        Text("Corner Radius (${s.cornerRadiusDp.toInt()} dp)", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    }
                    Box(
                        modifier = Modifier
                            .size(width = 34.dp, height = 20.dp)
                            .clip(RoundedCornerShape(s.cornerRadiusDp.coerceIn(0f, 24f).dp))
                            .background(palette.accent.copy(alpha = 0.25f))
                            .border(1.dp, palette.accent, RoundedCornerShape(s.cornerRadiusDp.coerceIn(0f, 24f).dp))
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Sharp" to 4f,
                        "Soft" to 12f,
                        "Rounded" to 20f,
                        "Extra" to 24f
                    ).forEach { (label, radius) ->
                        GlassChip(
                            label = "$label (${radius.toInt()}dp)",
                            selected = kotlin.math.abs(s.cornerRadiusDp - radius) < 0.6f,
                            onClick = { viewModel.updateSettings { it.copy(cornerRadiusDp = radius) } }
                        )
                    }
                }
                GlassSlider(
                    value = s.cornerRadiusDp,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(cornerRadiusDp = v.toInt().toFloat()) } },
                    valueRange = 0f..24f
                )

                Spacer(Modifier.height(8.dp))
                Text("Glass Intensity (${(s.glassIntensity * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                GlassSlider(
                    value = s.glassIntensity,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(glassIntensity = v) } },
                    valueRange = 0.4f..1.4f
                )

                Text("Backdrop Blur (${s.blurStrengthDp.toInt()} dp)", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                GlassSlider(
                    value = s.blurStrengthDp,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(blurStrengthDp = v) } },
                    valueRange = 0f..40f
                )

                Text("UI Font Scale (${String.format("%.2f", s.uiFontScale)}x)", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                GlassSlider(
                    value = s.uiFontScale,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(uiFontScale = v) } },
                    valueRange = 0.85f..1.25f
                )

                GlassListItem(
                    title = "Reduce Transparency",
                    subtitle = "Increase opacity for higher contrast",
                    trailing = { GlassSwitch(s.reduceTransparency, { v -> viewModel.updateSettings { it.copy(reduceTransparency = v) } }) }
                )
                GlassListItem(
                    title = "Reduce Motion",
                    subtitle = "Pause animated background blobs",
                    trailing = { GlassSwitch(s.reduceMotion, { v -> viewModel.updateSettings { it.copy(reduceMotion = v) } }) }
                )
                GlassListItem(
                    title = "Battery Saver Visuals",
                    subtitle = "Disable blur shaders for maximum battery life",
                    trailing = { GlassSwitch(s.batterySaverVisuals, { v -> viewModel.updateSettings { it.copy(batterySaverVisuals = v) } }) }
                )
            }

            // Code & Editor
            GlassCard(variant = GlassVariant.Regular) {
                SectionHeader("Code & Editor Defaults", IconsaxBroken.Code)
                Spacer(Modifier.height(8.dp))
                Text("Editor Font Size (${s.editorFontSizeSp} sp)", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                GlassSlider(
                    value = s.editorFontSizeSp.toFloat(),
                    onValueChange = { v -> viewModel.updateSettings { it.copy(editorFontSizeSp = v.toInt()) } },
                    valueRange = 10f..20f
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Tab Size", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 4).forEach { ts ->
                            GlassChip(label = "$ts spaces", selected = s.editorTabSize == ts, onClick = {
                                viewModel.updateSettings { it.copy(editorTabSize = ts) }
                            })
                        }
                    }
                }
                GlassListItem("Line Numbers", trailing = { GlassSwitch(s.editorLineNumbers, { v -> viewModel.updateSettings { it.copy(editorLineNumbers = v) } }) })
                GlassListItem("Word Wrap", trailing = { GlassSwitch(s.editorWordWrap, { v -> viewModel.updateSettings { it.copy(editorWordWrap = v) } }) })
            }

            // Notifications & Sync
            GlassCard(variant = GlassVariant.Regular) {
                SectionHeader("Notifications & Background Sync", IconsaxBroken.Notification)
                Spacer(Modifier.height(8.dp))
                Text("Sync Interval", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60, 180).forEach { mins ->
                        GlassChip(
                            label = if (mins < 60) "${mins}m" else "${mins / 60}h",
                            selected = s.syncIntervalMinutes == mins,
                            onClick = { viewModel.updateSyncInterval(mins) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                GlassListItem("Mentions", trailing = { GlassSwitch(s.notifyMentions, { v -> viewModel.updateSettings { it.copy(notifyMentions = v) } }) })
                GlassListItem("Review Requests", trailing = { GlassSwitch(s.notifyReviews, { v -> viewModel.updateSettings { it.copy(notifyReviews = v) } }) })
                GlassListItem("Actions Status", trailing = { GlassSwitch(s.notifyActions, { v -> viewModel.updateSettings { it.copy(notifyActions = v) } }) })
            }

            // Security & Privacy
            GlassCard(variant = GlassVariant.Regular) {
                SectionHeader("Security & Privacy", IconsaxBroken.Shield)
                Spacer(Modifier.height(6.dp))
                GlassListItem(
                    title = "Biometric App Lock",
                    subtitle = "Require fingerprint/face unlock on resume",
                    leading = { GlassChip("", icon = IconsaxBroken.Fingerprint) },
                    trailing = { GlassSwitch(s.biometricLockEnabled, { v -> viewModel.updateSettings { it.copy(biometricLockEnabled = v) } }) }
                )
                GlassListItem(
                    title = "App PIN Lock",
                    subtitle = if (hasPin) "4-digit PIN active" else "Not configured",
                    leading = { GlassChip("", icon = IconsaxBroken.Lock) },
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GlassButton(
                                onClick = { showPinDialog = true },
                                style = GlassButtonStyle.Tonal,
                                text = if (hasPin) "Change" else "Set"
                            )
                            if (hasPin) {
                                GlassButton(
                                    onClick = { viewModel.setPin(null) },
                                    style = GlassButtonStyle.Icon,
                                    icon = IconsaxBroken.Trash,
                                    contentDescription = "Remove PIN"
                                )
                            }
                        }
                    }
                )
                GlassListItem(
                    title = "Hide Screen in Recents",
                    subtitle = "Prevents screenshots and app switcher previews",
                    trailing = { GlassSwitch(s.hideInRecents, { v -> viewModel.updateSettings { it.copy(hideInRecents = v) } }) }
                )
            }

            // Accounts & API Rate Limit
            GlassCard(variant = GlassVariant.Regular) {
                SectionHeader("Accounts & API Quota", IconsaxBroken.Users)
                Spacer(Modifier.height(8.dp))
                accounts.forEach { acc ->
                    val isActive = acc.id == active?.id && acc.baseUrl == active?.baseUrl
                    GlassListItem(
                        title = "@${acc.login}",
                        subtitle = if (acc.isEnterprise) acc.baseUrl else "github.com",
                        leading = { GlassAvatar(acc.avatarUrl, acc.login, 34.dp) },
                        trailing = {
                            if (isActive) {
                                GlassBadge("Active", GitOpenGreen)
                            } else {
                                GlassButton(
                                    onClick = { viewModel.switchAccount(acc.id) },
                                    style = GlassButtonStyle.Tonal,
                                    text = "Use"
                                )
                            }
                            GlassButton(
                                onClick = {
                                    viewModel.removeAccount(acc.id)
                                    if (accounts.size <= 1) onAllAccountsLoggedOut()
                                },
                                style = GlassButtonStyle.Icon,
                                icon = IconsaxBroken.Trash,
                                contentDescription = "Sign out ${acc.login}",
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    )
                }
                Spacer(Modifier.height(8.dp))
                GlassButton(
                    onClick = onAddAccount,
                    style = GlassButtonStyle.Tonal,
                    icon = IconsaxBroken.Add,
                    text = "Add GitHub Account",
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                GlassDivider()
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Rate Limits", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                    GlassButton(
                        onClick = viewModel::refreshRateLimit,
                        style = GlassButtonStyle.Icon,
                        icon = IconsaxBroken.Refresh,
                        contentDescription = "Refresh rate limits",
                        modifier = Modifier.size(34.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text("Core: ${rate.core.remaining}/${rate.core.limit}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                Text("Search: ${rate.search.remaining}/${rate.search.limit}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                Text("GraphQL: ${rate.graphql.remaining}/${rate.graphql.limit}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            }

            // Offline Repositories & Storage
            GlassCard(variant = GlassVariant.Regular) {
                SectionHeader("Offline Repositories & Cache", IconsaxBroken.CloudCheck)
                Spacer(Modifier.height(8.dp))
                Text("API Cache Expiry (Stale-While-Revalidate)", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 30).forEach { mins ->
                        GlassChip(
                            label = "${mins}m",
                            selected = s.cacheExpiryMinutes == mins,
                            onClick = { viewModel.updateSettings { it.copy(cacheExpiryMinutes = mins) } }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                GlassListItem(
                    title = "Cached API & App Data",
                    subtitle = TimeUtils.formatBytes(cacheBytes),
                    trailing = {
                        GlassButton(
                            onClick = viewModel::clearAllCaches,
                            style = GlassButtonStyle.Danger,
                            text = "Clear"
                        )
                    }
                )
                GlassListItem(
                    title = "Offline Repositories Storage",
                    subtitle = "${offlineRepos.size} repo(s) · ${TimeUtils.formatBytes(offlineBytes)}",
                    leading = { Icon(IconsaxBroken.CloudDownload, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp)) }
                )

                syncState?.let { st ->
                    Spacer(Modifier.height(6.dp))
                    Text("Syncing ${st.repoFullName} (${st.downloadedFiles}/${st.totalFiles})", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                    Spacer(Modifier.height(4.dp))
                    GlassProgress(progress = if (st.totalFiles > 0) st.downloadedFiles.toFloat() / st.totalFiles else null)
                }

                if (offlineRepos.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    GlassDivider()
                    Spacer(Modifier.height(8.dp))
                    offlineRepos.forEach { repo ->
                        GlassListItem(
                            title = repo.repoFullName,
                            subtitle = "${repo.branch} · ${repo.fileCount} files · ${TimeUtils.formatBytes(repo.sizeBytes)}",
                            trailing = {
                                if (repo.pendingCount > 0) {
                                    GlassBadge("${repo.pendingCount} pending", GitWarningAmber)
                                    GlassButton(
                                        onClick = { viewModel.pushOfflineRepo(repo.owner, repo.name) },
                                        style = GlassButtonStyle.Icon,
                                        icon = IconsaxBroken.CloudUpload,
                                        contentDescription = "Push pending changes",
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                                GlassButton(
                                    onClick = { viewModel.syncOfflineRepo(repo.owner, repo.name, repo.branch) },
                                    style = GlassButtonStyle.Icon,
                                    icon = IconsaxBroken.Refresh,
                                    contentDescription = "Sync ${repo.repoFullName}",
                                    modifier = Modifier.size(34.dp)
                                )
                                GlassButton(
                                    onClick = { viewModel.removeOfflineRepo(repo.owner, repo.name) },
                                    style = GlassButtonStyle.Icon,
                                    icon = IconsaxBroken.Trash,
                                    contentDescription = "Remove offline copy",
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton(
                        onClick = {
                            scope.launch {
                                val exported = viewModel.exportSettingsJson()
                                clipboard.setText(AnnotatedString(exported))
                                context.shareText(exported, "Export Gitx Settings")
                            }
                        },
                        style = GlassButtonStyle.Tonal,
                        icon = IconsaxBroken.Share,
                        text = "Export JSON",
                        modifier = Modifier.weight(1f)
                    )
                    GlassButton(
                        onClick = { showImportDialog = true },
                        style = GlassButtonStyle.Secondary,
                        icon = IconsaxBroken.Download,
                        text = "Import JSON",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // About
            GlassCard(variant = GlassVariant.Thin, onClick = { showAboutDialog = true }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text("About Gitx", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Text("Native Android GitHub Client · v1.0.2", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    }
                    Icon(IconsaxBroken.ChevronRight, contentDescription = null, tint = palette.textMuted)
                }
            }

            Spacer(Modifier.height(40.dp))
        }
    }

    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        GlassDialog(
            onDismissRequest = { showPinDialog = false },
            title = "Set App PIN",
            subtitle = "Enter 4 to 8 digits to lock Gitx.",
            confirmText = "Save PIN",
            onConfirm = {
                if (pinInput.length >= 4) {
                    viewModel.setPin(pinInput)
                    showPinDialog = false
                }
            }
        ) {
            GlassTextField(
                value = pinInput,
                onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pinInput = it },
                placeholder = "1234",
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
            )
        }
    }

    if (showImportDialog) {
        var rawJson by remember { mutableStateOf("") }
        GlassDialog(
            onDismissRequest = { showImportDialog = false },
            title = "Import Settings JSON",
            confirmText = "Import",
            onConfirm = {
                viewModel.importSettingsJson(rawJson)
                showImportDialog = false
            }
        ) {
            GlassTextField(
                value = rawJson,
                onValueChange = { rawJson = it },
                placeholder = "Paste exported JSON here...",
                singleLine = false,
                minLines = 4
            )
        }
    }

    if (showAboutDialog) {
        GlassDialog(
            onDismissRequest = { showAboutDialog = false },
            title = "Gitx v1.0.2",
            subtitle = "Liquid Glass GitHub Client for Android.\nBuilt with Jetpack Compose, Material 3, Room, WorkManager, Glance, and GitHub REST v3 + GraphQL v4."
        )
    }
}

@Composable
private fun SectionHeader(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    val palette = LocalGlassPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
    }
}
