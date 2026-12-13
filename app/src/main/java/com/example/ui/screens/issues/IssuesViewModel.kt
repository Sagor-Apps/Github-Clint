package com.example.ui.screens.issues

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.GitHubRepository
import com.example.data.repository.IssueDetailBundle
import com.example.domain.model.IssueItem
import com.example.domain.model.LabelItem
import com.example.domain.model.MilestoneItem
import com.example.domain.model.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class IssuesViewModel(
    private val repository: GitHubRepository
) : ViewModel() {

    private val _issuesState = MutableStateFlow<UiState<List<IssueItem>>>(UiState.Loading)
    val issuesState: StateFlow<UiState<List<IssueItem>>> = _issuesState.asStateFlow()

    private val _detailState = MutableStateFlow<UiState<IssueDetailBundle>>(UiState.Loading)
    val detailState: StateFlow<UiState<IssueDetailBundle>> = _detailState.asStateFlow()

    private val _labels = MutableStateFlow<List<LabelItem>>(emptyList())
    val labels: StateFlow<List<LabelItem>> = _labels.asStateFlow()

    private val _milestones = MutableStateFlow<List<MilestoneItem>>(emptyList())
    val milestones: StateFlow<List<MilestoneItem>> = _milestones.asStateFlow()

    fun loadIssues(owner: String, name: String, state: String = "open", sort: String = "updated", label: String? = null) {
        viewModelScope.launch {
            _issuesState.value = UiState.Loading
            repository.getIssues(owner, name, state, sort, label)
                .onSuccess { _issuesState.value = UiState.Success(it) }
                .onFailure { _issuesState.value = UiState.Error(it.message ?: "Failed to load issues") }
            repository.getLabels(owner, name).onSuccess { _labels.value = it }
            repository.getMilestones(owner, name).onSuccess { _milestones.value = it }
        }
    }

    fun loadIssueDetail(owner: String, name: String, number: Int) {
        viewModelScope.launch {
            _detailState.value = UiState.Loading
            repository.getIssueDetail(owner, name, number)
                .onSuccess { _detailState.value = UiState.Success(it) }
                .onFailure { _detailState.value = UiState.Error(it.message ?: "Failed to load issue") }
        }
    }

    fun addComment(owner: String, name: String, number: Int, body: String) {
        viewModelScope.launch {
            repository.addIssueComment(owner, name, number, body)
            loadIssueDetail(owner, name, number)
        }
    }

    fun editComment(owner: String, name: String, number: Int, commentId: Long, body: String) {
        viewModelScope.launch {
            repository.editIssueComment(owner, name, commentId, body)
            loadIssueDetail(owner, name, number)
        }
    }

    fun deleteComment(owner: String, name: String, number: Int, commentId: Long) {
        viewModelScope.launch {
            repository.deleteIssueComment(owner, name, commentId)
            loadIssueDetail(owner, name, number)
        }
    }

    fun updateState(owner: String, name: String, number: Int, state: String, reason: String? = null) {
        viewModelScope.launch {
            repository.updateIssueState(owner, name, number, state, reason)
            loadIssueDetail(owner, name, number)
        }
    }

    fun toggleLock(owner: String, name: String, number: Int, currentlyLocked: Boolean) {
        viewModelScope.launch {
            repository.toggleLockIssue(owner, name, number, currentlyLocked)
            loadIssueDetail(owner, name, number)
        }
    }

    fun addReaction(owner: String, name: String, number: Int, content: String) {
        viewModelScope.launch {
            repository.addIssueReaction(owner, name, number, content)
            loadIssueDetail(owner, name, number)
        }
    }

    fun createIssue(
        owner: String,
        name: String,
        title: String,
        body: String,
        labels: List<String>,
        assignees: List<String>,
        onCreated: (IssueItem) -> Unit
    ) {
        viewModelScope.launch {
            repository.createIssue(owner, name, title, body, labels, assignees).onSuccess(onCreated)
        }
    }

    fun createLabel(owner: String, name: String, labelName: String, colorHex: String, desc: String) {
        viewModelScope.launch {
            repository.createLabel(owner, name, labelName, colorHex, desc)
            repository.getLabels(owner, name).onSuccess { _labels.value = it }
        }
    }

    fun deleteLabel(owner: String, name: String, labelName: String) {
        viewModelScope.launch {
            repository.deleteLabel(owner, name, labelName)
            repository.getLabels(owner, name).onSuccess { _labels.value = it }
        }
    }

    fun createMilestone(owner: String, name: String, title: String, desc: String) {
        viewModelScope.launch {
            repository.createMilestone(owner, name, title, desc)
            repository.getMilestones(owner, name).onSuccess { _milestones.value = it }
        }
    }
}
