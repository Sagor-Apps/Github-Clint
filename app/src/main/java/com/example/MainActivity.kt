package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.model.AccountSession
import com.example.ui.components.glass.*
import com.example.ui.components.icons.*
import com.example.ui.navigation.AppRoute
import com.example.ui.navigation.GitGlassNavHost
import com.example.ui.screens.repos.CreateRepoDialog
import com.example.ui.theme.*
import com.example.util.AppSettings
import com.example.util.DeepLinkParser
import com.example.util.DeepLinkTarget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : FragmentActivity() {

    private val incomingIntentFlow = MutableStateFlow<Intent?>(null)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        incomingIntentFlow.value = intent

        val appContainer = (application as GitGlassApplication).container

        setContent {
            val settings by appContainer.settingsStore.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            val activeAccount by appContainer.tokenStore.activeAccount.collectAsStateWithLifecycle()
            val accounts by appContainer.tokenStore.accounts.collectAsStateWithLifecycle()
            val unauthorized by appContainer.authInterceptor.unauthorizedEvent.collectAsStateWithLifecycle()
            val cachedNotifications by appContainer.gitHubRepository.observeCachedNotifications()
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val pendingIntent by incomingIntentFlow.collectAsStateWithLifecycle()

            val windowSize = calculateWindowSizeClass(this)
            val isExpanded = windowSize.widthSizeClass == WindowWidthSizeClass.Expanded

            // Apply FLAG_SECURE when hideInRecents is enabled
            LaunchedEffect(settings.hideInRecents) {
                if (settings.hideInRecents) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // App Lock state (Biometric or PIN)
            val hasPin = remember(settings) { appContainer.tokenStore.hasPin() }
            val lockRequired = (settings.biometricLockEnabled || hasPin) && activeAccount != null
            var isUnlocked by remember(lockRequired) { mutableStateOf(!lockRequired) }

            val themeMode = remember(settings.themeMode) {
                ThemeMode.entries.find { it.name == settings.themeMode } ?: ThemeMode.DARK
            }

            // Runtime locale configuration for EN / BN without replacing Activity LocalContext
            val baseConfig = LocalConfiguration.current
            val localizedConfig = remember(settings.appLanguage, baseConfig) {
                val locale = Locale(settings.appLanguage)
                Configuration(baseConfig).apply { setLocale(locale) }
            }

            CompositionLocalProvider(LocalConfiguration provides localizedConfig) {
                GitGlassTheme(
                    themeMode = themeMode,
                    accentHex = settings.accentPresetId,
                    blurStrengthDp = settings.blurStrengthDp,
                    glassIntensity = settings.glassIntensity,
                    reduceTransparency = settings.reduceTransparency,
                    reduceMotion = settings.reduceMotion,
                    batterySaverVisuals = settings.batterySaverVisuals,
                    uiFontScale = settings.uiFontScale
                ) {
                    LiquidGlassBackground {
                        if (!isUnlocked && activeAccount != null) {
                            AppLockOverlay(
                                biometricEnabled = settings.biometricLockEnabled,
                                hasPin = hasPin,
                                verifyPin = { appContainer.tokenStore.verifyPin(it) },
                                onRequestBiometric = { promptBiometric { isUnlocked = true } },
                                onUnlocked = { isUnlocked = true }
                            )
                        } else {
                            GitGlassRootContent(
                                activity = this@MainActivity,
                                container = appContainer,
                                activeAccount = activeAccount,
                                accounts = accounts,
                                unreadCount = cachedNotifications.count { it.unread },
                                unauthorized = unauthorized,
                                isExpanded = isExpanded,
                                incomingIntent = pendingIntent,
                                onIntentConsumed = { incomingIntentFlow.value = null }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingIntentFlow.value = intent
    }

    private fun promptBiometric(onSuccess: () -> Unit) {
        runCatching {
            val mgr = BiometricManager.from(this)
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }
            }
            val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), callback)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
                if (mgr.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
                    onSuccess()
                    return
                }
                val info = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Unlock GitGlass")
                    .setSubtitle("Authenticate to access your repositories and tokens")
                    .setAllowedAuthenticators(authenticators)
                    .build()
                prompt.authenticate(info)
            } else {
                val canWeak = mgr.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                val keyguard = getSystemService(android.app.KeyguardManager::class.java)
                val hasDeviceCredential = keyguard?.isDeviceSecure == true
                if (canWeak != BiometricManager.BIOMETRIC_SUCCESS && !hasDeviceCredential) {
                    onSuccess()
                    return
                }
                @Suppress("DEPRECATION")
                val info = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Unlock GitGlass")
                    .setSubtitle("Authenticate to access your repositories and tokens")
                    .setDeviceCredentialAllowed(true)
                    .build()
                prompt.authenticate(info)
            }
        }.onFailure {
            onSuccess()
        }
    }
}

@Composable
private fun GitGlassRootContent(
    activity: FragmentActivity,
    container: com.example.di.AppContainer,
    activeAccount: AccountSession?,
    accounts: List<AccountSession>,
    unreadCount: Int,
    unauthorized: Boolean,
    isExpanded: Boolean,
    incomingIntent: Intent?,
    onIntentConsumed: () -> Unit
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val palette = LocalGlassPalette.current

    var fabExpanded by remember { mutableStateOf(false) }
    var showAccountSwitcher by remember { mutableStateOf(false) }
    var showCreateRepoDialog by remember { mutableStateOf(false) }
    var createRepoError by remember { mutableStateOf<String?>(null) }

    // Request POST_NOTIFICATIONS on Android 13+ once signed in
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* optional */ }
    LaunchedEffect(activeAccount?.id) {
        if (activeAccount != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                activity,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Handle Deep Links and ACTION_SEND shared text
    LaunchedEffect(incomingIntent, activeAccount) {
        val intent = incomingIntent ?: return@LaunchedEffect
        if (activeAccount == null) return@LaunchedEffect

        runCatching {
            if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
                val shared = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                if (shared.isNotBlank()) {
                    val parsedUri = runCatching { android.net.Uri.parse(shared.trim()) }.getOrNull()
                    val target = DeepLinkParser.parse(parsedUri)
                    if (target != null) {
                        navigateToDeepLink(navController, target)
                    } else {
                        navController.navigate(AppRoute.Gists(createInitialText = shared))
                    }
                }
            } else if (intent.action == Intent.ACTION_VIEW && intent.data != null) {
                val target = DeepLinkParser.parse(intent.data)
                if (target != null) {
                    navigateToDeepLink(navController, target)
                }
            }
        }
        onIntentConsumed()
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val isAuthScreen = currentDest?.hierarchy?.any { it.hasRoute<AppRoute.Auth>() } == true
    val selectedTabIndex = when {
        currentDest?.hierarchy?.any { it.hasRoute<AppRoute.Home>() } == true -> 0
        currentDest?.hierarchy?.any { it.hasRoute<AppRoute.Repos>() } == true -> 1
        currentDest?.hierarchy?.any { it.hasRoute<AppRoute.Actions>() } == true -> 2
        currentDest?.hierarchy?.any { it.hasRoute<AppRoute.Inbox>() } == true -> 3
        currentDest?.hierarchy?.any { it.hasRoute<AppRoute.Profile>() } == true -> 4
        else -> -1
    }
    val isTopLevelTab = selectedTabIndex >= 0 && !isAuthScreen

    val navItems = remember(unreadCount) {
        listOf(
            GlassNavItem("home", "Home", IconsaxBroken.Home),
            GlassNavItem("repos", "Repos", IconsaxBroken.Folder),
            GlassNavItem("actions", "Actions", IconsaxBroken.Flash),
            GlassNavItem("inbox", "Inbox", IconsaxBroken.Notification, badgeCount = unreadCount),
            GlassNavItem("profile", "Profile", IconsaxBroken.User)
        )
    }

    fun selectRootTab(index: Int) {
        fabExpanded = false
        val targetRoute: AppRoute = when (index) {
            0 -> AppRoute.Home
            1 -> AppRoute.Repos
            2 -> AppRoute.Actions
            3 -> AppRoute.Inbox
            else -> AppRoute.Profile(null)
        }
        navController.navigate(targetRoute) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Row(modifier = Modifier.fillMaxSize()) {
        // Adaptive Glass Side Rail on Expanded Tablet / Foldable screens
        if (isExpanded && isTopLevelTab) {
            GlassSurface(
                variant = GlassVariant.Thick,
                shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                modifier = Modifier
                    .fillMaxHeight()
                    .width(96.dp)
                    .padding(vertical = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    navItems.forEachIndexed { idx, item ->
                        val selected = idx == selectedTabIndex
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) palette.accent.copy(alpha = 0.28f) else Color.Transparent)
                                .clickable { selectRootTab(idx) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = if (selected) palette.textPrimary else palette.textMuted,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) palette.textPrimary else palette.textMuted
                            )
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isExpanded) Modifier.widthIn(max = 1040.dp).align(Alignment.Center)
                        else Modifier
                    )
            ) {
                val initialStartDestination = remember {
                    if (activeAccount != null) AppRoute.Home else AppRoute.Auth
                }
                GitGlassNavHost(
                    navController = navController,
                    container = container,
                    startDestination = initialStartDestination,
                    activeAccount = activeAccount,
                    onSwitchAccountClick = { showAccountSwitcher = true },
                    onCreateRepoClick = { showCreateRepoDialog = true },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (isTopLevelTab) {
                GlassFab(
                    expanded = fabExpanded,
                    onToggle = { fabExpanded = !fabExpanded },
                    actions = listOf(
                        QuickActionFabItem("new_repo", "New Repository", IconsaxBroken.Folder) {
                            showCreateRepoDialog = true
                        },
                        QuickActionFabItem("explore", "Explore & Search", IconsaxBroken.Search) {
                            navController.navigate(AppRoute.Explore())
                        },
                        QuickActionFabItem("new_gist", "New Gist", IconsaxBroken.Code) {
                            navController.navigate(AppRoute.Gists())
                        },
                        QuickActionFabItem("settings", "Settings", IconsaxBroken.Settings) {
                            navController.navigate(AppRoute.Settings)
                        }
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 20.dp, bottom = if (isExpanded) 24.dp else 96.dp)
                )
            }

            if (!isExpanded && isTopLevelTab) {
                GlassBottomBar(
                    items = navItems,
                    selectedIndex = selectedTabIndex,
                    onSelect = ::selectRootTab,
                    onLongPressProfile = { showAccountSwitcher = true },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }

    if (showAccountSwitcher) {
        GlassBottomSheet(
            onDismissRequest = { showAccountSwitcher = false },
            title = "Switch GitHub Account"
        ) {
            accounts.forEach { acc ->
                val isCurrent = acc.id == activeAccount?.id && acc.baseUrl == activeAccount.baseUrl
                GlassListItem(
                    title = "@${acc.login}",
                    subtitle = if (acc.isEnterprise) acc.baseUrl else "github.com",
                    leading = { GlassAvatar(acc.avatarUrl, acc.login, 36.dp) },
                    trailing = {
                        if (isCurrent) GlassBadge("Active", GitOpenGreen)
                    },
                    onClick = {
                        container.tokenStore.switchAccount(acc.id)
                        showAccountSwitcher = false
                        navController.navigate(AppRoute.Home) {
                            popUpTo(navController.graph.id) { inclusive = true }
                        }
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            GlassButton(
                onClick = {
                    showAccountSwitcher = false
                    navController.navigate(AppRoute.Auth)
                },
                style = GlassButtonStyle.Tonal,
                icon = IconsaxBroken.Add,
                text = "Add Account",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showCreateRepoDialog) {
        CreateRepoDialog(
            onDismiss = {
                showCreateRepoDialog = false
                createRepoError = null
            },
            onCreate = { name, desc, priv, autoInit, gitignore, license, template ->
                scope.launch {
                    container.gitHubRepository.createRepo(name, desc, priv, autoInit, gitignore, license, template)
                        .onSuccess { created ->
                            showCreateRepoDialog = false
                            createRepoError = null
                            navController.navigate(AppRoute.RepoDetail(created.ownerLogin, created.name))
                        }
                        .onFailure {
                            createRepoError = it.message ?: "Failed to create repository"
                        }
                }
            }
        )
    }

    createRepoError?.let { err ->
        GlassDialog(
            onDismissRequest = { createRepoError = null },
            title = "Could Not Create Repository",
            subtitle = err
        )
    }

    if (unauthorized) {
        GlassDialog(
            onDismissRequest = { container.authInterceptor.clearUnauthorized() },
            title = "Session Expired or Unauthorized",
            subtitle = "GitHub returned 401 Unauthorized. Update your Personal Access Token or switch accounts.",
            confirmText = "Re-authenticate",
            onConfirm = {
                container.authInterceptor.clearUnauthorized()
                navController.navigate(AppRoute.Auth)
            }
        )
    }
}

@Composable
private fun AppLockOverlay(
    biometricEnabled: Boolean,
    hasPin: Boolean,
    verifyPin: (String) -> Boolean,
    onRequestBiometric: () -> Unit,
    onUnlocked: () -> Unit
) {
    val palette = LocalGlassPalette.current
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled) onRequestBiometric()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(variant = GlassVariant.Thick, modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(listOf(palette.accent, palette.secondaryAccent))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (biometricEnabled) IconsaxBroken.Fingerprint else IconsaxBroken.Lock,
                        contentDescription = "App Locked",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text("GitGlass Locked", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                Text("Authenticate to protect your tokens and repositories.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)

                if (hasPin) {
                    GlassTextField(
                        value = pinInput,
                        onValueChange = {
                            if (it.length <= 8 && it.all(Char::isDigit)) {
                                pinInput = it
                                pinError = false
                            }
                        },
                        placeholder = "Enter PIN",
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = pinError
                    )
                    GlassButton(
                        onClick = {
                            if (verifyPin(pinInput)) onUnlocked() else pinError = true
                        },
                        style = GlassButtonStyle.Primary,
                        text = "Unlock with PIN",
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (biometricEnabled) {
                    GlassButton(
                        onClick = onRequestBiometric,
                        style = GlassButtonStyle.Tonal,
                        icon = IconsaxBroken.Fingerprint,
                        text = "Use Biometrics",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun navigateToDeepLink(
    navController: androidx.navigation.NavHostController,
    target: DeepLinkTarget
) {
    val route: AppRoute = when (target) {
        DeepLinkTarget.Inbox -> AppRoute.Inbox
        DeepLinkTarget.Explore -> AppRoute.Explore()
        DeepLinkTarget.Actions -> AppRoute.Actions
        is DeepLinkTarget.NewGist -> AppRoute.Gists(target.initialText)
        is DeepLinkTarget.Repo -> AppRoute.RepoDetail(target.owner, target.name)
        is DeepLinkTarget.Issue -> AppRoute.IssueDetail(target.owner, target.name, target.number)
        is DeepLinkTarget.PullRequest -> AppRoute.PrDetail(target.owner, target.name, target.number)
        is DeepLinkTarget.WorkflowRun -> AppRoute.RunDetail(target.owner, target.name, target.runId)
        is DeepLinkTarget.CodeFile -> AppRoute.CodeViewer(target.owner, target.name, target.branch, target.path)
        is DeepLinkTarget.Profile -> AppRoute.Profile(target.username)
    }
    navController.navigate(route)
}
