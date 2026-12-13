package dev.sagor.gitx.ui.screens.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sagor.gitx.R
import dev.sagor.gitx.ui.components.glass.*
import dev.sagor.gitx.ui.components.icons.*
import dev.sagor.gitx.ui.theme.GitClosedRed
import dev.sagor.gitx.ui.theme.GitOpenGreen
import dev.sagor.gitx.ui.theme.GlassVariant
import dev.sagor.gitx.ui.theme.JetBrainsMonoFontFamily
import dev.sagor.gitx.ui.theme.LocalGlassPalette
import dev.sagor.gitx.util.IntentUtils.openExternalUrl

@Composable
fun AuthScreen(
    viewModel: AuthViewModel,
    onAuthenticated: () -> Unit,
    onCancelAddAccount: (() -> Unit)? = null
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var authTab by remember { mutableIntStateOf(0) } // 0 = PAT, 1 = OAuth Device Flow
    var showToken by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (onCancelAddAccount != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                GlassButton(
                    onClick = onCancelAddAccount,
                    style = GlassButtonStyle.Icon,
                    icon = IconsaxBroken.ArrowLeft,
                    contentDescription = "Back"
                )
            }
        }

        // Hero Glass Card
        GlassCard(variant = GlassVariant.Regular) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_gitx_emblem_1797152423911),
                    contentDescription = "Gitx Emblem",
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(22.dp))
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Welcome to Gitx",
                    style = MaterialTheme.typography.displayLarge,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Native Liquid Glass GitHub Client · Direct REST & GraphQL",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        GlassSegmentedControl(
            options = listOf("Access Token", "OAuth Device Flow"),
            selectedIndex = authTab,
            onSelect = { authTab = it }
        )

        if (authTab == 0) {
            // Personal Access Token flow
            GlassCard(variant = GlassVariant.Regular) {
                Text(
                    text = "Personal Access Token",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                GlassTextField(
                    value = state.tokenInput,
                    onValueChange = viewModel::updateToken,
                    label = "GitHub Token (ghp_... or github_pat_...)",
                    placeholder = "Paste your token securely",
                    leadingIcon = IconsaxBroken.Key,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingContent = {
                        GlassButton(
                            onClick = { showToken = !showToken },
                            style = GlassButtonStyle.Icon,
                            icon = IconsaxBroken.Eye,
                            contentDescription = "Toggle visibility",
                            modifier = Modifier.size(36.dp)
                        )
                    },
                    modifier = Modifier.testTag("pat_token_input")
                )

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "GitHub Enterprise Server",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Use a custom API endpoint URL",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                    }
                    GlassSwitch(
                        checked = state.enterpriseEnabled,
                        onCheckedChange = viewModel::toggleEnterprise
                    )
                }

                AnimatedVisibility(visible = state.enterpriseEnabled) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        GlassTextField(
                            value = state.baseUrlInput,
                            onValueChange = viewModel::updateBaseUrl,
                            label = "Enterprise API URL",
                            placeholder = "https://github.mycompany.com/api/v3/",
                            leadingIcon = IconsaxBroken.Globe
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                GlassButton(
                    onClick = { viewModel.verifyToken() },
                    style = GlassButtonStyle.Primary,
                    loading = state.isVerifying,
                    icon = IconsaxBroken.Shield,
                    text = "Verify & Preview Account",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_token_button")
                )
            }

            // Token Scopes Helper Card
            GlassCard(variant = GlassVariant.Thin) {
                Text(
                    text = "Required Token Scopes",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "repo, workflow, notifications, read:user, user:email, gist, delete_repo, read:org, project",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = palette.textSecondary
                )
                Spacer(Modifier.height(10.dp))
                GlassButton(
                    onClick = {
                        val url = "https://github.com/settings/tokens/new?description=Gitx%20Android&scopes=repo,workflow,notifications,read:user,user:email,gist,delete_repo,read:org,project"
                        context.openExternalUrl(url)
                    },
                    style = GlassButtonStyle.Tonal,
                    icon = IconsaxBroken.ExternalLink,
                    text = "Generate Prefilled Token on GitHub",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            // OAuth Device Flow
            GlassCard(variant = GlassVariant.Regular) {
                Text(
                    text = "OAuth Device Flow",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Sign in without pasting a token manually using your GitHub OAuth App Client ID.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Spacer(Modifier.height(12.dp))
                GlassTextField(
                    value = state.oauthClientId,
                    onValueChange = viewModel::updateOAuthClientId,
                    label = "OAuth Client ID",
                    placeholder = "Ov23li...",
                    leadingIcon = IconsaxBroken.Code
                )
                Spacer(Modifier.height(14.dp))
                GlassButton(
                    onClick = { viewModel.startDeviceFlow(onAuthenticated) },
                    style = GlassButtonStyle.Primary,
                    loading = state.isVerifying || state.isPollingDeviceFlow,
                    icon = IconsaxBroken.Sparkles,
                    text = if (state.isPollingDeviceFlow) "Waiting for GitHub Authorization..." else "Start Device Authorization",
                    modifier = Modifier.fillMaxWidth()
                )

                state.deviceCode?.let { dc ->
                    Spacer(Modifier.height(14.dp))
                    GlassSurface(
                        variant = GlassVariant.Tinted,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Enter this code at GitHub:", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = dc.userCode,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.textPrimary
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassButton(
                                    onClick = { clipboard.setText(AnnotatedString(dc.userCode)) },
                                    style = GlassButtonStyle.Secondary,
                                    icon = IconsaxBroken.Copy,
                                    text = "Copy"
                                )
                                GlassButton(
                                    onClick = {
                                        context.openExternalUrl(dc.verificationUri)
                                    },
                                    style = GlassButtonStyle.Tonal,
                                    icon = IconsaxBroken.ExternalLink,
                                    text = "Open GitHub"
                                )
                            }
                        }
                    }
                }
            }
        }

        // Error Banner
        state.error?.let { msg ->
            GlassCard(variant = GlassVariant.Thin, tintColor = GitClosedRed) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(IconsaxBroken.AlertCircle, contentDescription = null, tint = GitClosedRed)
                    Text(text = msg, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                }
            }
        }

        // Account Preview Before Confirming
        state.previewUser?.let { user ->
            GlassCard(variant = GlassVariant.Tinted, tintColor = GitOpenGreen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassAvatar(url = user.avatarUrl, contentDescription = user.login, size = 54.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = user.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Text(text = "@${user.login}", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                        if (user.bio.isNotBlank()) {
                            Text(text = user.bio, style = MaterialTheme.typography.bodySmall, color = palette.textMuted, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                GlassButton(
                    onClick = { viewModel.confirmLogin(onAuthenticated) },
                    style = GlassButtonStyle.Primary,
                    icon = IconsaxBroken.Check,
                    text = "Confirm & Continue as @${user.login}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_login_button")
                )
            }
        }

        // Existing Saved Accounts
        if (accounts.isNotEmpty()) {
            GlassCard(variant = GlassVariant.Thin) {
                Text("Saved Accounts", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                Spacer(Modifier.height(8.dp))
                accounts.forEach { acc ->
                    GlassListItem(
                        title = acc.name,
                        subtitle = "@${acc.login}${if (acc.isEnterprise) " · Enterprise" else ""}",
                        leading = { GlassAvatar(url = acc.avatarUrl, contentDescription = acc.login, size = 38.dp) },
                        trailing = {
                            GlassButton(
                                onClick = {
                                    viewModel.switchAccount(acc.id)
                                    onAuthenticated()
                                },
                                style = GlassButtonStyle.Tonal,
                                text = "Use"
                            )
                        }
                    )
                }
            }
        }
    }
}
