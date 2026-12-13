package dev.sagor.gitx.ui.screens.repos

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.GitClosedRed
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.LocalGlassPalette

@Composable
fun RepoSettingsScreen(
    owner: String,
    name: String,
    viewModel: RepoExtraViewModel,
    onBack: () -> Unit,
    onRepoDeleted: () -> Unit
) {
    LaunchedEffect(owner, name) { viewModel.loadSettings(owner, name) }
    val state by viewModel.settingsState.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0=General, 1=Access, 2=Secrets & Vars, 3=Webhooks & Danger
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        GlassTopBar(
            title = "Repository Settings",
            subtitle = "$owner/$name",
            onNavigationClick = onBack
        )

        statusMsg?.let { msg ->
            GlassCard(
                variant = GlassVariant.Tinted,
                onClick = viewModel::clearStatus,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Text(msg, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
            }
        }

        when (val s = state) {
            is UiState.Loading -> Column(Modifier.padding(20.dp)) { GlassListSkeleton(count = 5) }
            is UiState.Error -> GlassErrorState(s.message, onRetry = { viewModel.loadSettings(owner, name) })
            is UiState.Success -> {
                val bundle = s.data
                val repo = bundle.repo

                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    GlassTabRow(
                        tabs = listOf("General", "Access", "Secrets & Vars", "Webhooks & Danger"),
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it }
                    )
                }
                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            var repoName by remember(repo.name) { mutableStateOf(repo.name) }
                            var desc by remember(repo.description) { mutableStateOf(repo.description) }
                            var homepage by remember(repo.homepage) { mutableStateOf(repo.homepage) }
                            var topicsCsv by remember(repo.topics) { mutableStateOf(repo.topics.joinToString(", ")) }
                            var defBranch by remember(repo.defaultBranch) { mutableStateOf(repo.defaultBranch) }
                            var isPrivate by remember(repo.isPrivate) { mutableStateOf(repo.isPrivate) }
                            var hasIssues by remember(repo.hasIssues) { mutableStateOf(repo.hasIssues) }
                            var hasWiki by remember(repo.hasWiki) { mutableStateOf(repo.hasWiki) }
                            var hasProjects by remember(repo.hasProjects) { mutableStateOf(repo.hasProjects) }
                            var hasDiscussions by remember(repo.hasDiscussions) { mutableStateOf(repo.hasDiscussions) }
                            var archived by remember(repo.isArchived) { mutableStateOf(repo.isArchived) }

                            GlassCard(variant = GlassVariant.Regular) {
                                GlassTextField(value = repoName, onValueChange = { repoName = it }, label = "Repository Name")
                                Spacer(Modifier.height(8.dp))
                                GlassTextField(value = desc, onValueChange = { desc = it }, label = "Description", singleLine = false, minLines = 2)
                                Spacer(Modifier.height(8.dp))
                                GlassTextField(value = homepage, onValueChange = { homepage = it }, label = "Homepage URL")
                                Spacer(Modifier.height(8.dp))
                                GlassTextField(value = topicsCsv, onValueChange = { topicsCsv = it }, label = "Topics (comma-separated)")
                                Spacer(Modifier.height(8.dp))
                                GlassTextField(value = defBranch, onValueChange = { defBranch = it }, label = "Default Branch")
                                Spacer(Modifier.height(8.dp))
                                GlassListItem("Private Visibility", trailing = { GlassSwitch(isPrivate, { isPrivate = it }) })
                                GlassListItem("Issues", trailing = { GlassSwitch(hasIssues, { hasIssues = it }) })
                                GlassListItem("Wiki", trailing = { GlassSwitch(hasWiki, { hasWiki = it }) })
                                GlassListItem("Projects", trailing = { GlassSwitch(hasProjects, { hasProjects = it }) })
                                GlassListItem("Discussions", trailing = { GlassSwitch(hasDiscussions, { hasDiscussions = it }) })
                                GlassListItem("Archive Repository", trailing = { GlassSwitch(archived, { archived = it }) })
                                Spacer(Modifier.height(10.dp))
                                GlassButton(
                                    onClick = {
                                        viewModel.updateGeneral(
                                            owner, name, repoName, desc, homepage, isPrivate,
                                            defBranch, hasIssues, hasWiki, hasProjects, hasDiscussions, archived, topicsCsv
                                        )
                                    },
                                    style = GlassButtonStyle.Primary,
                                    text = "Save General Settings",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        1 -> {
                            var inviteUser by remember { mutableStateOf("") }
                            GlassCard(variant = GlassVariant.Regular) {
                                Text("Collaborators (${bundle.collaborators.size})", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassTextField(
                                        value = inviteUser,
                                        onValueChange = { inviteUser = it },
                                        placeholder = "GitHub username",
                                        modifier = Modifier.weight(1f)
                                    )
                                    GlassButton(
                                        onClick = { viewModel.addCollaborator(owner, name, inviteUser); inviteUser = "" },
                                        style = GlassButtonStyle.Tonal,
                                        text = "Invite"
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                bundle.collaborators.forEach { u ->
                                    GlassListItem(
                                        title = "@${u.login}",
                                        leading = { GlassAvatar(u.avatarUrl, u.login, 30.dp) },
                                        trailing = {
                                            GlassButton(
                                                onClick = { viewModel.removeCollaborator(owner, name, u.login) },
                                                style = GlassButtonStyle.Icon,
                                                icon = IconsaxBroken.Trash,
                                                contentDescription = "Remove ${u.login}",
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                    )
                                }
                            }

                            var keyTitle by remember { mutableStateOf("") }
                            var sshKey by remember { mutableStateOf("") }
                            var readOnly by remember { mutableStateOf(true) }
                            GlassCard(variant = GlassVariant.Regular) {
                                Text("Deploy Keys (${bundle.deployKeys.size})", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Spacer(Modifier.height(8.dp))
                                GlassTextField(value = keyTitle, onValueChange = { keyTitle = it }, label = "Key Title")
                                Spacer(Modifier.height(6.dp))
                                GlassTextField(value = sshKey, onValueChange = { sshKey = it }, label = "SSH Public Key", singleLine = false, minLines = 2)
                                GlassListItem("Read-only access", trailing = { GlassSwitch(readOnly, { readOnly = it }) })
                                GlassButton(
                                    onClick = {
                                        viewModel.createDeployKey(owner, name, keyTitle, sshKey, readOnly)
                                        keyTitle = ""; sshKey = ""
                                    },
                                    style = GlassButtonStyle.Tonal,
                                    text = "Add Deploy Key",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                bundle.deployKeys.forEach { dk ->
                                    GlassListItem(
                                        title = dk.title,
                                        subtitle = if (dk.readOnly) "Read-only" else "Read/Write",
                                        trailing = {
                                            GlassButton(
                                                onClick = { viewModel.deleteDeployKey(owner, name, dk.id) },
                                                style = GlassButtonStyle.Icon,
                                                icon = IconsaxBroken.Trash,
                                                contentDescription = "Delete key",
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        2 -> {
                            var secretName by remember { mutableStateOf("") }
                            var secretVal by remember { mutableStateOf("") }
                            GlassCard(variant = GlassVariant.Regular) {
                                Text("Actions Secrets (Curve25519 SealedBox)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Spacer(Modifier.height(8.dp))
                                GlassTextField(value = secretName, onValueChange = { secretName = it }, label = "Secret Name", placeholder = "API_KEY")
                                Spacer(Modifier.height(6.dp))
                                GlassTextField(value = secretVal, onValueChange = { secretVal = it }, label = "Secret Value", singleLine = false, minLines = 2)
                                Spacer(Modifier.height(8.dp))
                                GlassButton(
                                    onClick = {
                                        viewModel.putSecret(owner, name, secretName, secretVal)
                                        secretName = ""; secretVal = ""
                                    },
                                    style = GlassButtonStyle.Primary,
                                    icon = IconsaxBroken.Lock,
                                    text = "Encrypt & Save Secret",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                bundle.secrets.forEach { sec ->
                                    GlassListItem(
                                        title = sec.name,
                                        leading = { GlassChip("", icon = IconsaxBroken.Key) },
                                        trailing = {
                                            GlassButton(
                                                onClick = { viewModel.deleteSecret(owner, name, sec.name) },
                                                style = GlassButtonStyle.Icon,
                                                icon = IconsaxBroken.Trash,
                                                contentDescription = "Delete secret",
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                    )
                                }
                            }

                            var varName by remember { mutableStateOf("") }
                            var varVal by remember { mutableStateOf("") }
                            GlassCard(variant = GlassVariant.Regular) {
                                Text("Actions Variables (${bundle.variables.size})", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Spacer(Modifier.height(8.dp))
                                GlassTextField(value = varName, onValueChange = { varName = it }, label = "Variable Name", placeholder = "APP_ENV")
                                Spacer(Modifier.height(6.dp))
                                GlassTextField(value = varVal, onValueChange = { varVal = it }, label = "Value", placeholder = "production")
                                Spacer(Modifier.height(8.dp))
                                GlassButton(
                                    onClick = {
                                        viewModel.createVariable(owner, name, varName, varVal)
                                        varName = ""; varVal = ""
                                    },
                                    style = GlassButtonStyle.Tonal,
                                    text = "Add Variable",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                bundle.variables.forEach { v ->
                                    GlassListItem(
                                        title = v.name,
                                        subtitle = v.value,
                                        trailing = {
                                            GlassButton(
                                                onClick = { viewModel.deleteVariable(owner, name, v.name) },
                                                style = GlassButtonStyle.Icon,
                                                icon = IconsaxBroken.Trash,
                                                contentDescription = "Delete variable",
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        3 -> {
                            var hookUrl by remember { mutableStateOf("") }
                            GlassCard(variant = GlassVariant.Regular) {
                                Text("Webhooks (${bundle.webhooks.size})", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassTextField(value = hookUrl, onValueChange = { hookUrl = it }, placeholder = "https://example.com/hook", modifier = Modifier.weight(1f))
                                    GlassButton(
                                        onClick = { viewModel.createWebhook(owner, name, hookUrl); hookUrl = "" },
                                        style = GlassButtonStyle.Tonal,
                                        text = "Add"
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                bundle.webhooks.forEach { hook ->
                                    GlassListItem(
                                        title = hook.url.ifBlank { hook.name },
                                        subtitle = hook.events.joinToString(", "),
                                        trailing = {
                                            GlassButton(
                                                onClick = { viewModel.deleteWebhook(owner, name, hook.id) },
                                                style = GlassButtonStyle.Icon,
                                                icon = IconsaxBroken.Trash,
                                                contentDescription = "Delete webhook",
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                    )
                                }
                            }

                            GlassCard(variant = GlassVariant.Regular, tintColor = GitClosedRed) {
                                Text("Danger Zone", style = MaterialTheme.typography.titleMedium, color = GitClosedRed)
                                Spacer(Modifier.height(6.dp))
                                Text("Deleting a repository permanently removes code, issues, and actions.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                Spacer(Modifier.height(10.dp))
                                GlassButton(
                                    onClick = { showDeleteConfirm = true },
                                    style = GlassButtonStyle.Danger,
                                    icon = IconsaxBroken.Trash,
                                    text = "Delete Repository",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(30.dp))
                }
            }
        }
    }

    if (showDeleteConfirm) {
        var confirmText by remember { mutableStateOf("") }
        GlassDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = "Delete $owner/$name?",
            subtitle = "Type \"$name\" to confirm permanent deletion.",
            confirmText = "Delete Forever",
            confirmStyle = GlassButtonStyle.Danger,
            onConfirm = {
                if (confirmText.trim() == name) {
                    showDeleteConfirm = false
                    viewModel.deleteRepository(owner, name, onRepoDeleted)
                }
            }
        ) {
            GlassTextField(value = confirmText, onValueChange = { confirmText = it }, placeholder = name)
        }
    }
}
