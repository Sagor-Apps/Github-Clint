package dev.sagor.gitx.data.repository

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface RepoMutationEvent {
    val repoFullName: String

    data class CodeChanged(override val repoFullName: String, val branch: String? = null) : RepoMutationEvent
    data class IssuesChanged(override val repoFullName: String) : RepoMutationEvent
    data class PullsChanged(override val repoFullName: String) : RepoMutationEvent
    data class RepoUpdated(override val repoFullName: String) : RepoMutationEvent
    data class ActionsChanged(override val repoFullName: String) : RepoMutationEvent
    data object GlobalReposChanged : RepoMutationEvent {
        override val repoFullName: String = "*"
    }
}

class RepoEventBus {
    private val _events = MutableSharedFlow<RepoMutationEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<RepoMutationEvent> = _events.asSharedFlow()

    fun emit(event: RepoMutationEvent) {
        _events.tryEmit(event)
    }
}
