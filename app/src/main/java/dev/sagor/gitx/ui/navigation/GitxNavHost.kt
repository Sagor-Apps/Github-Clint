package dev.sagor.gitx.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import dev.sagor.gitx.di.AppContainer
import dev.sagor.gitx.domain.model.AccountSession
import dev.sagor.gitx.ui.screens.actions.ActionsViewModel
import dev.sagor.gitx.ui.screens.actions.GlobalActionsScreen
import dev.sagor.gitx.ui.screens.actions.RepoActionsScreen
import dev.sagor.gitx.ui.screens.actions.RunDetailScreen
import dev.sagor.gitx.ui.screens.auth.AuthScreen
import dev.sagor.gitx.ui.screens.auth.AuthViewModel
import dev.sagor.gitx.ui.screens.code.CodeBrowserScreen
import dev.sagor.gitx.ui.screens.code.CodeViewModel
import dev.sagor.gitx.ui.screens.code.CodeViewerScreen
import dev.sagor.gitx.ui.screens.code.CommitDetailScreen
import dev.sagor.gitx.ui.screens.code.CommitHistoryScreen
import dev.sagor.gitx.ui.screens.editor.CodeEditorScreen
import dev.sagor.gitx.ui.screens.explore.ExploreScreen
import dev.sagor.gitx.ui.screens.explore.ExploreViewModel
import dev.sagor.gitx.ui.screens.gists.GistDetailScreen
import dev.sagor.gitx.ui.screens.gists.GistsScreen
import dev.sagor.gitx.ui.screens.gists.GistsViewModel
import dev.sagor.gitx.ui.screens.home.HomeScreen
import dev.sagor.gitx.ui.screens.home.HomeViewModel
import dev.sagor.gitx.ui.screens.inbox.InboxScreen
import dev.sagor.gitx.ui.screens.inbox.InboxViewModel
import dev.sagor.gitx.ui.screens.issues.CreateIssueScreen
import dev.sagor.gitx.ui.screens.issues.IssueDetailScreen
import dev.sagor.gitx.ui.screens.issues.IssueListScreen
import dev.sagor.gitx.ui.screens.issues.IssuesViewModel
import dev.sagor.gitx.ui.screens.profile.ProfileScreen
import dev.sagor.gitx.ui.screens.profile.ProfileViewModel
import dev.sagor.gitx.ui.screens.projects.DiscussionsScreen
import dev.sagor.gitx.ui.screens.projects.ProjectsScreen
import dev.sagor.gitx.ui.screens.repos.InsightsScreen
import dev.sagor.gitx.ui.screens.repos.ReleasesScreen
import dev.sagor.gitx.ui.screens.repos.RepoDetailScreen
import dev.sagor.gitx.ui.screens.repos.RepoDetailViewModel
import dev.sagor.gitx.ui.screens.repos.RepoExtraViewModel
import dev.sagor.gitx.ui.screens.repos.RepoSettingsScreen
import dev.sagor.gitx.ui.screens.repos.ReposScreen
import dev.sagor.gitx.ui.screens.repos.ReposViewModel
import dev.sagor.gitx.ui.screens.prs.CreatePrScreen
import dev.sagor.gitx.ui.screens.prs.PrDetailScreen
import dev.sagor.gitx.ui.screens.prs.PrListScreen
import dev.sagor.gitx.ui.screens.prs.PrViewModel
import dev.sagor.gitx.ui.screens.settings.SettingsScreen
import dev.sagor.gitx.ui.screens.settings.SettingsViewModel

@Composable
inline fun <reified VM : ViewModel> containerViewModel(
    crossinline creator: () -> VM
): VM {
    return viewModel(
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = creator() as T
        }
    )
}

@Composable
fun GitxNavHost(
    navController: NavHostController,
    container: AppContainer,
    startDestination: AppRoute,
    activeAccount: AccountSession?,
    onSwitchAccountClick: () -> Unit,
    onCreateRepoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 12 } },
        exitTransition = { fadeOut(tween(180)) },
        popEnterTransition = { fadeIn(tween(200)) },
        popExitTransition = { fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 12 } }
    ) {
        composable<AppRoute.Auth> {
            val vm = containerViewModel { AuthViewModel(container.authRepository, container.settingsStore) }
            val hasBack = navController.previousBackStackEntry != null
            AuthScreen(
                viewModel = vm,
                onAuthenticated = {
                    navController.navigate(AppRoute.Home) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                },
                onCancelAddAccount = if (hasBack) { { navController.popBackStack() } } else null
            )
        }

        composable<AppRoute.Home> {
            val vm = containerViewModel {
                HomeViewModel(
                    gitHubRepository = container.gitHubRepository,
                    authRepository = container.authRepository,
                    settingsStore = container.settingsStore,
                    offlineRepoManager = container.offlineRepositoryManager,
                    eventBus = container.repoEventBus
                )
            }
            HomeScreen(
                viewModel = vm,
                activeAccount = activeAccount,
                onOpenRepo = { o, n -> navController.navigate(AppRoute.RepoDetail(o, n)) },
                onOpenIssue = { o, n, num -> navController.navigate(AppRoute.IssueDetail(o, n, num)) },
                onOpenPr = { o, n, num -> navController.navigate(AppRoute.PrDetail(o, n, num)) },
                onOpenExplore = { navController.navigate(AppRoute.Explore()) },
                onOpenGists = { navController.navigate(AppRoute.Gists()) },
                onOpenSettings = { navController.navigate(AppRoute.Settings) },
                onSwitchAccount = onSwitchAccountClick,
                onCreateRepoClick = onCreateRepoClick
            )
        }

        composable<AppRoute.Repos> {
            val vm = containerViewModel {
                ReposViewModel(
                    gitHubRepository = container.gitHubRepository,
                    offlineRepoManager = container.offlineRepositoryManager,
                    eventBus = container.repoEventBus
                )
            }
            ReposScreen(
                viewModel = vm,
                onOpenRepo = { o, n -> navController.navigate(AppRoute.RepoDetail(o, n)) }
            )
        }

        composable<AppRoute.Actions> {
            val vm = containerViewModel {
                ActionsViewModel(
                    opsRepository = container.gitHubOpsRepository,
                    gitHubRepository = container.gitHubRepository,
                    eventBus = container.repoEventBus
                )
            }
            GlobalActionsScreen(
                viewModel = vm,
                onOpenRun = { o, n, id -> navController.navigate(AppRoute.RunDetail(o, n, id)) }
            )
        }

        composable<AppRoute.Inbox> {
            val vm = containerViewModel { InboxViewModel(container.gitHubOpsRepository, container.gitHubRepository) }
            InboxScreen(
                viewModel = vm,
                onOpenRepo = { o, n -> navController.navigate(AppRoute.RepoDetail(o, n)) },
                onOpenIssue = { o, n, num -> navController.navigate(AppRoute.IssueDetail(o, n, num)) },
                onOpenPr = { o, n, num -> navController.navigate(AppRoute.PrDetail(o, n, num)) },
                onOpenReleases = { o, n -> navController.navigate(AppRoute.Releases(o, n)) },
                onOpenCommit = { o, n, sha -> navController.navigate(AppRoute.CommitDetail(o, n, sha)) },
                onOpenActions = { o, n -> navController.navigate(AppRoute.RepoActions(o, n)) }
            )
        }

        composable<AppRoute.Profile> { entry ->
            val route = entry.toRoute<AppRoute.Profile>()
            val vm = containerViewModel { ProfileViewModel(container.gitHubOpsRepository, container.tokenStore) }
            val isRoot = route.username == null
            ProfileScreen(
                username = route.username,
                viewModel = vm,
                activeAccount = activeAccount,
                isRootTab = isRoot,
                onBack = if (!isRoot) { { navController.popBackStack() } } else null,
                onOpenRepo = { o, n -> navController.navigate(AppRoute.RepoDetail(o, n)) },
                onOpenProfile = { u -> navController.navigate(AppRoute.Profile(u)) },
                onOpenGist = { id -> navController.navigate(AppRoute.GistDetail(id)) },
                onOpenSettings = { navController.navigate(AppRoute.Settings) },
                onSwitchAccount = onSwitchAccountClick
            )
        }

        composable<AppRoute.Explore> { entry ->
            val route = entry.toRoute<AppRoute.Explore>()
            val vm = containerViewModel { ExploreViewModel(container.gitHubOpsRepository, container.settingsStore) }
            ExploreScreen(
                initialQuery = route.initialQuery,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenRepo = { o, n -> navController.navigate(AppRoute.RepoDetail(o, n)) },
                onOpenCodeFile = { o, n, br, p -> navController.navigate(AppRoute.CodeViewer(o, n, br, p)) },
                onOpenIssue = { o, n, num -> navController.navigate(AppRoute.IssueDetail(o, n, num)) },
                onOpenPr = { o, n, num -> navController.navigate(AppRoute.PrDetail(o, n, num)) },
                onOpenProfile = { u -> navController.navigate(AppRoute.Profile(u)) }
            )
        }

        composable<AppRoute.RepoDetail> { entry ->
            val route = entry.toRoute<AppRoute.RepoDetail>()
            val vm = containerViewModel {
                RepoDetailViewModel(
                    gitHubRepository = container.gitHubRepository,
                    opsRepository = container.gitHubOpsRepository,
                    offlineRepoManager = container.offlineRepositoryManager,
                    eventBus = container.repoEventBus
                )
            }
            RepoDetailScreen(
                owner = route.owner,
                name = route.name,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenCode = { br -> navController.navigate(AppRoute.CodeBrowser(route.owner, route.name, br, "")) },
                onOpenIssues = { navController.navigate(AppRoute.IssueList(route.owner, route.name)) },
                onOpenPrs = { navController.navigate(AppRoute.PrList(route.owner, route.name)) },
                onOpenActions = { navController.navigate(AppRoute.RepoActions(route.owner, route.name)) },
                onOpenReleases = { isAdmin -> navController.navigate(AppRoute.Releases(route.owner, route.name, isAdmin)) },
                onOpenInsights = { navController.navigate(AppRoute.Insights(route.owner, route.name)) },
                onOpenDiscussions = { navController.navigate(AppRoute.Discussions(route.owner, route.name)) },
                onOpenProjects = { navController.navigate(AppRoute.Projects(route.owner, route.name)) },
                onOpenRepoSettings = { navController.navigate(AppRoute.RepoSettings(route.owner, route.name)) },
                onOpenCommits = { br -> navController.navigate(AppRoute.CommitHistory(route.owner, route.name, br, null)) },
                onOpenOwnerProfile = { u -> navController.navigate(AppRoute.Profile(u)) }
            )
        }

        composable<AppRoute.CodeBrowser> { entry ->
            val route = entry.toRoute<AppRoute.CodeBrowser>()
            val vm = containerViewModel {
                CodeViewModel(
                    repository = container.gitHubRepository,
                    offlineRepoManager = container.offlineRepositoryManager,
                    eventBus = container.repoEventBus
                )
            }
            CodeBrowserScreen(
                owner = route.owner,
                name = route.name,
                branch = route.branch,
                path = route.path,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onNavigatePath = { nextBr, nextPath ->
                    navController.navigate(AppRoute.CodeBrowser(route.owner, route.name, nextBr, nextPath))
                },
                onOpenFile = { br, filePath ->
                    navController.navigate(AppRoute.CodeViewer(route.owner, route.name, br, filePath))
                },
                onOpenEditor = { br, filePath, isNew ->
                    navController.navigate(AppRoute.CodeEditor(route.owner, route.name, br, filePath, isNew))
                },
                onOpenCommits = { br, p ->
                    navController.navigate(AppRoute.CommitHistory(route.owner, route.name, br, p))
                },
                onOpenCreatePr = { head, base ->
                    navController.navigate(AppRoute.CreatePr(route.owner, route.name, head, base))
                }
            )
        }

        composable<AppRoute.CodeViewer> { entry ->
            val route = entry.toRoute<AppRoute.CodeViewer>()
            val vm = containerViewModel {
                CodeViewModel(
                    repository = container.gitHubRepository,
                    offlineRepoManager = container.offlineRepositoryManager,
                    eventBus = container.repoEventBus
                )
            }
            val settings by container.settingsStore.settings.collectAsStateWithLifecycle(initialValue = dev.sagor.gitx.util.AppSettings())
            CodeViewerScreen(
                owner = route.owner,
                name = route.name,
                branch = route.branch,
                path = route.path,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenEditor = {
                    navController.navigate(AppRoute.CodeEditor(route.owner, route.name, route.branch, route.path, false))
                },
                onOpenHistory = {
                    navController.navigate(AppRoute.CommitHistory(route.owner, route.name, route.branch, route.path))
                },
                defaultFontSizeSp = settings.editorFontSizeSp,
                defaultLineNumbers = settings.editorLineNumbers,
                defaultWordWrap = settings.editorWordWrap
            )
        }

        composable<AppRoute.CodeEditor> { entry ->
            val route = entry.toRoute<AppRoute.CodeEditor>()
            val vm = containerViewModel {
                CodeViewModel(
                    repository = container.gitHubRepository,
                    offlineRepoManager = container.offlineRepositoryManager,
                    eventBus = container.repoEventBus
                )
            }
            CodeEditorScreen(
                owner = route.owner,
                name = route.name,
                branch = route.branch,
                path = route.path,
                isNewFile = route.isNewFile,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenCreatePr = { head, base ->
                    navController.navigate(AppRoute.CreatePr(route.owner, route.name, head, base))
                }
            )
        }

        composable<AppRoute.CommitHistory> { entry ->
            val route = entry.toRoute<AppRoute.CommitHistory>()
            val vm = containerViewModel {
                CodeViewModel(
                    repository = container.gitHubRepository,
                    offlineRepoManager = container.offlineRepositoryManager,
                    eventBus = container.repoEventBus
                )
            }
            CommitHistoryScreen(
                owner = route.owner,
                name = route.name,
                branch = route.branch,
                path = route.path,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenCommit = { sha -> navController.navigate(AppRoute.CommitDetail(route.owner, route.name, sha)) },
                onCreatePrFromCompare = { head, base ->
                    navController.navigate(AppRoute.CreatePr(route.owner, route.name, head, base))
                }
            )
        }

        composable<AppRoute.CommitDetail> { entry ->
            val route = entry.toRoute<AppRoute.CommitDetail>()
            val vm = containerViewModel {
                CodeViewModel(
                    repository = container.gitHubRepository,
                    offlineRepoManager = container.offlineRepositoryManager,
                    eventBus = container.repoEventBus
                )
            }
            CommitDetailScreen(
                owner = route.owner,
                name = route.name,
                sha = route.sha,
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.IssueList> { entry ->
            val route = entry.toRoute<AppRoute.IssueList>()
            val vm = containerViewModel { IssuesViewModel(container.gitHubRepository, container.repoEventBus) }
            IssueListScreen(
                owner = route.owner,
                name = route.name,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenIssue = { num -> navController.navigate(AppRoute.IssueDetail(route.owner, route.name, num)) },
                onCreateIssue = { navController.navigate(AppRoute.CreateIssue(route.owner, route.name)) }
            )
        }

        composable<AppRoute.IssueDetail> { entry ->
            val route = entry.toRoute<AppRoute.IssueDetail>()
            val vm = containerViewModel { IssuesViewModel(container.gitHubRepository, container.repoEventBus) }
            IssueDetailScreen(
                owner = route.owner,
                name = route.name,
                number = route.number,
                currentUserLogin = activeAccount?.login.orEmpty(),
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenUser = { u -> navController.navigate(AppRoute.Profile(u)) }
            )
        }

        composable<AppRoute.CreateIssue> { entry ->
            val route = entry.toRoute<AppRoute.CreateIssue>()
            val vm = containerViewModel { IssuesViewModel(container.gitHubRepository, container.repoEventBus) }
            CreateIssueScreen(
                owner = route.owner,
                name = route.name,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onCreated = { num ->
                    navController.navigate(AppRoute.IssueDetail(route.owner, route.name, num)) {
                        popUpTo(AppRoute.CreateIssue(route.owner, route.name)) { inclusive = true }
                    }
                }
            )
        }

        composable<AppRoute.PrList> { entry ->
            val route = entry.toRoute<AppRoute.PrList>()
            val vm = containerViewModel { PrViewModel(container.gitHubRepository, container.repoEventBus) }
            PrListScreen(
                owner = route.owner,
                name = route.name,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenPr = { num -> navController.navigate(AppRoute.PrDetail(route.owner, route.name, num)) },
                onCreatePr = { navController.navigate(AppRoute.CreatePr(route.owner, route.name)) }
            )
        }

        composable<AppRoute.PrDetail> { entry ->
            val route = entry.toRoute<AppRoute.PrDetail>()
            val vm = containerViewModel { PrViewModel(container.gitHubRepository, container.repoEventBus) }
            PrDetailScreen(
                owner = route.owner,
                name = route.name,
                number = route.number,
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.CreatePr> { entry ->
            val route = entry.toRoute<AppRoute.CreatePr>()
            val vm = containerViewModel { PrViewModel(container.gitHubRepository, container.repoEventBus) }
            CreatePrScreen(
                owner = route.owner,
                name = route.name,
                initialHead = route.headBranch,
                initialBase = route.baseBranch,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onCreated = { num ->
                    navController.navigate(AppRoute.PrDetail(route.owner, route.name, num)) {
                        popUpTo(AppRoute.CreatePr(route.owner, route.name, route.headBranch, route.baseBranch)) { inclusive = true }
                    }
                }
            )
        }

        composable<AppRoute.RepoActions> { entry ->
            val route = entry.toRoute<AppRoute.RepoActions>()
            val vm = containerViewModel { ActionsViewModel(container.gitHubOpsRepository, container.gitHubRepository, container.repoEventBus) }
            RepoActionsScreen(
                owner = route.owner,
                name = route.name,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenRun = { id -> navController.navigate(AppRoute.RunDetail(route.owner, route.name, id)) },
                onEditWorkflowFile = { path ->
                    navController.navigate(AppRoute.CodeEditor(route.owner, route.name, "main", path, false))
                }
            )
        }

        composable<AppRoute.RunDetail> { entry ->
            val route = entry.toRoute<AppRoute.RunDetail>()
            val vm = containerViewModel { ActionsViewModel(container.gitHubOpsRepository, container.gitHubRepository, container.repoEventBus) }
            RunDetailScreen(
                owner = route.owner,
                name = route.name,
                runId = route.runId,
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.Releases> { entry ->
            val route = entry.toRoute<AppRoute.Releases>()
            val vm = containerViewModel { RepoExtraViewModel(container.gitHubRepository, container.gitHubOpsRepository, container.repoEventBus) }
            ReleasesScreen(
                owner = route.owner,
                name = route.name,
                isAdmin = route.isAdmin,
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.Insights> { entry ->
            val route = entry.toRoute<AppRoute.Insights>()
            val vm = containerViewModel { RepoExtraViewModel(container.gitHubRepository, container.gitHubOpsRepository, container.repoEventBus) }
            InsightsScreen(
                owner = route.owner,
                name = route.name,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenProfile = { u -> navController.navigate(AppRoute.Profile(u)) }
            )
        }

        composable<AppRoute.RepoSettings> { entry ->
            val route = entry.toRoute<AppRoute.RepoSettings>()
            val vm = containerViewModel { RepoExtraViewModel(container.gitHubRepository, container.gitHubOpsRepository, container.repoEventBus) }
            RepoSettingsScreen(
                owner = route.owner,
                name = route.name,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onRepoDeleted = {
                    navController.navigate(AppRoute.Repos) {
                        popUpTo(AppRoute.Home)
                    }
                }
            )
        }

        composable<AppRoute.Discussions> { entry ->
            val route = entry.toRoute<AppRoute.Discussions>()
            val vm = containerViewModel { RepoExtraViewModel(container.gitHubRepository, container.gitHubOpsRepository, container.repoEventBus) }
            DiscussionsScreen(
                owner = route.owner,
                name = route.name,
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.Projects> { entry ->
            val route = entry.toRoute<AppRoute.Projects>()
            val vm = containerViewModel { RepoExtraViewModel(container.gitHubRepository, container.gitHubOpsRepository, container.repoEventBus) }
            ProjectsScreen(
                owner = route.owner,
                name = route.name,
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.Gists> { entry ->
            val route = entry.toRoute<AppRoute.Gists>()
            val vm = containerViewModel { GistsViewModel(container.gitHubOpsRepository) }
            GistsScreen(
                createInitialText = route.createInitialText,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenGist = { id -> navController.navigate(AppRoute.GistDetail(id)) }
            )
        }

        composable<AppRoute.GistDetail> { entry ->
            val route = entry.toRoute<AppRoute.GistDetail>()
            val vm = containerViewModel { GistsViewModel(container.gitHubOpsRepository) }
            GistDetailScreen(
                gistId = route.gistId,
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.Settings> {
            val vm = containerViewModel {
                SettingsViewModel(
                    appContext = container.appContext,
                    settingsStore = container.settingsStore,
                    tokenStore = container.tokenStore,
                    gitHubRepo = container.gitHubRepository,
                    opsRepo = container.gitHubOpsRepository,
                    rateLimitInterceptor = container.rateLimitInterceptor,
                    offlineRepoManager = container.offlineRepositoryManager
                )
            }
            SettingsScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onAddAccount = { navController.navigate(AppRoute.Auth) },
                onAllAccountsLoggedOut = {
                    navController.navigate(AppRoute.Auth) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                }
            )
        }
    }
}
