package dev.sagor.gitx.util

import android.net.Uri

sealed interface DeepLinkTarget {
    data object Inbox : DeepLinkTarget
    data object Explore : DeepLinkTarget
    data object Actions : DeepLinkTarget
    data class NewGist(val initialText: String = "") : DeepLinkTarget
    data class Repo(val owner: String, val name: String) : DeepLinkTarget
    data class Issue(val owner: String, val name: String, val number: Int) : DeepLinkTarget
    data class PullRequest(val owner: String, val name: String, val number: Int) : DeepLinkTarget
    data class WorkflowRun(val owner: String, val name: String, val runId: Long) : DeepLinkTarget
    data class CodeFile(val owner: String, val name: String, val branch: String, val path: String) : DeepLinkTarget
    data class Profile(val username: String) : DeepLinkTarget
}

object DeepLinkParser {
    fun parse(uri: Uri?): DeepLinkTarget? {
        if (uri == null) return null
        if (uri.scheme == "gitx" || uri.scheme == "gitglass") {
            return when (uri.host) {
                "inbox" -> DeepLinkTarget.Inbox
                "explore" -> DeepLinkTarget.Explore
                "actions" -> DeepLinkTarget.Actions
                "gists" -> DeepLinkTarget.NewGist()
                else -> null
            }
        }
        val host = uri.host?.lowercase() ?: return null
        if (!host.endsWith("github.com")) return null
        val segments = uri.pathSegments ?: return null
        if (segments.isEmpty()) return null
        if (segments.size == 1) {
            return when (segments[0]) {
                "notifications" -> DeepLinkTarget.Inbox
                "explore", "search" -> DeepLinkTarget.Explore
                else -> DeepLinkTarget.Profile(segments[0])
            }
        }
        val owner = segments[0]
        val repo = segments[1]
        return when {
            segments.size == 2 -> DeepLinkTarget.Repo(owner, repo)
            segments.size >= 4 && segments[2] == "issues" -> {
                segments[3].toIntOrNull()?.let { DeepLinkTarget.Issue(owner, repo, it) }
            }
            segments.size >= 4 && segments[2] == "pull" -> {
                segments[3].toIntOrNull()?.let { DeepLinkTarget.PullRequest(owner, repo, it) }
            }
            segments.size >= 5 && segments[2] == "actions" && segments[3] == "runs" -> {
                segments[4].toLongOrNull()?.let { DeepLinkTarget.WorkflowRun(owner, repo, it) }
            }
            segments.size >= 5 && segments[2] == "blob" -> {
                val branch = segments[3]
                val path = segments.drop(4).joinToString("/")
                DeepLinkTarget.CodeFile(owner, repo, branch, path)
            }
            else -> DeepLinkTarget.Repo(owner, repo)
        }
    }
}
