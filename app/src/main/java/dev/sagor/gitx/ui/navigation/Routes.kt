package dev.sagor.gitx.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable data object Auth : AppRoute
    @Serializable data object Home : AppRoute
    @Serializable data object Repos : AppRoute
    @Serializable data object Actions : AppRoute
    @Serializable data object Inbox : AppRoute
    @Serializable data class Profile(val username: String? = null) : AppRoute
    @Serializable data class Explore(val initialQuery: String = "") : AppRoute

    @Serializable data class RepoDetail(val owner: String, val name: String) : AppRoute
    @Serializable data class CodeBrowser(val owner: String, val name: String, val branch: String, val path: String = "") : AppRoute
    @Serializable data class CodeViewer(val owner: String, val name: String, val branch: String, val path: String) : AppRoute
    @Serializable data class CodeEditor(val owner: String, val name: String, val branch: String, val path: String, val isNewFile: Boolean = false) : AppRoute
    @Serializable data class CommitHistory(val owner: String, val name: String, val branch: String, val path: String? = null) : AppRoute
    @Serializable data class CommitDetail(val owner: String, val name: String, val sha: String) : AppRoute

    @Serializable data class IssueList(val owner: String, val name: String) : AppRoute
    @Serializable data class IssueDetail(val owner: String, val name: String, val number: Int) : AppRoute
    @Serializable data class CreateIssue(val owner: String, val name: String) : AppRoute

    @Serializable data class PrList(val owner: String, val name: String) : AppRoute
    @Serializable data class PrDetail(val owner: String, val name: String, val number: Int) : AppRoute
    @Serializable data class CreatePr(val owner: String, val name: String, val headBranch: String = "", val baseBranch: String = "") : AppRoute

    @Serializable data class RepoActions(val owner: String, val name: String) : AppRoute
    @Serializable data class RunDetail(val owner: String, val name: String, val runId: Long) : AppRoute

    @Serializable data class Releases(val owner: String, val name: String, val isAdmin: Boolean = false) : AppRoute
    @Serializable data class Insights(val owner: String, val name: String) : AppRoute
    @Serializable data class RepoSettings(val owner: String, val name: String) : AppRoute
    @Serializable data class Discussions(val owner: String, val name: String) : AppRoute
    @Serializable data class Projects(val owner: String, val name: String) : AppRoute

    @Serializable data class Gists(val createInitialText: String = "") : AppRoute
    @Serializable data class GistDetail(val gistId: String) : AppRoute
    @Serializable data object Settings : AppRoute
}
