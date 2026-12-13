package dev.sagor.gitx.ui.screens.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.gitx.data.remote.dto.CodeSearchItemDto
import dev.sagor.gitx.data.repository.GitHubOpsRepository
import dev.sagor.gitx.domain.model.CommitItem
import dev.sagor.gitx.domain.model.GitUser
import dev.sagor.gitx.domain.model.IssueItem
import dev.sagor.gitx.domain.model.Repository
import dev.sagor.gitx.domain.model.UiState
import dev.sagor.gitx.util.SettingsDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class ExploreTab(val label: String) {
    REPOS("Repos"),
    CODE("Code"),
    ISSUES("Issues/PRs"),
    USERS("Users"),
    ORGS("Orgs"),
    TOPICS("Topics"),
    COMMITS("Commits")
}

class ExploreViewModel(
    private val opsRepo: GitHubOpsRepository,
    private val settingsStore: SettingsDataStore
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _selectedTab = MutableStateFlow(ExploreTab.REPOS)
    val selectedTab: StateFlow<ExploreTab> = _selectedTab.asStateFlow()

    private val _languageFilter = MutableStateFlow("")
    val languageFilter: StateFlow<String> = _languageFilter.asStateFlow()

    private val _minStars = MutableStateFlow(0)
    val minStars: StateFlow<Int> = _minStars.asStateFlow()

    private val _licenseFilter = MutableStateFlow("")
    val licenseFilter: StateFlow<String> = _licenseFilter.asStateFlow()

    private val _sortOption = MutableStateFlow("stars")
    val sortOption: StateFlow<String> = _sortOption.asStateFlow()

    private val _reposState = MutableStateFlow<UiState<List<Repository>>>(UiState.Loading)
    val reposState: StateFlow<UiState<List<Repository>>> = _reposState.asStateFlow()

    private val _codeState = MutableStateFlow<UiState<List<CodeSearchItemDto>>>(UiState.Success(emptyList()))
    val codeState: StateFlow<UiState<List<CodeSearchItemDto>>> = _codeState.asStateFlow()

    private val _issuesState = MutableStateFlow<UiState<List<IssueItem>>>(UiState.Success(emptyList()))
    val issuesState: StateFlow<UiState<List<IssueItem>>> = _issuesState.asStateFlow()

    private val _usersState = MutableStateFlow<UiState<List<GitUser>>>(UiState.Success(emptyList()))
    val usersState: StateFlow<UiState<List<GitUser>>> = _usersState.asStateFlow()

    private val _commitsState = MutableStateFlow<UiState<List<CommitItem>>>(UiState.Success(emptyList()))
    val commitsState: StateFlow<UiState<List<CommitItem>>> = _commitsState.asStateFlow()

    val searchHistory: StateFlow<List<String>> = settingsStore.settings
        .map { s ->
            runCatching { json.decodeFromString<List<String>>(s.searchHistoryJson) }.getOrDefault(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        loadTrending()
    }

    fun setQuery(q: String) {
        _query.value = q
    }

    fun selectTab(tab: ExploreTab) {
        _selectedTab.value = tab
        if (_query.value.isNotBlank() || tab == ExploreTab.REPOS || tab == ExploreTab.TOPICS || tab == ExploreTab.USERS) {
            executeSearch()
        }
    }

    fun applyFilters(language: String, minStars: Int, license: String, sort: String) {
        _languageFilter.value = language
        _minStars.value = minStars
        _licenseFilter.value = license
        _sortOption.value = sort
        executeSearch()
    }

    fun loadTrending(periodDays: Int = 7) {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -periodDays) }
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        val langQualifier = _languageFilter.value.takeIf { it.isNotBlank() }?.let { " language:$it" }.orEmpty()
        val q = "created:>$dateStr stars:>50$langQualifier"
        viewModelScope.launch {
            _reposState.value = UiState.Loading
            opsRepo.searchRepos(q, sort = "stars")
                .onSuccess { _reposState.value = UiState.Success(it) }
                .onFailure { _reposState.value = UiState.Error(it.message ?: "Failed to load trending") }
        }
    }

    fun loadGoodFirstIssues() {
        _selectedTab.value = ExploreTab.ISSUES
        _query.value = "label:\"good first issue\" state:open"
        executeSearch()
    }

    fun clearHistory() {
        viewModelScope.launch {
            settingsStore.update { it.copy(searchHistoryJson = "[]") }
        }
    }

    fun executeSearch(explicitQuery: String? = null) {
        val raw = (explicitQuery ?: _query.value).trim()
        if (explicitQuery != null) _query.value = raw
        if (raw.isBlank() && _selectedTab.value == ExploreTab.REPOS) {
            loadTrending()
            return
        }
        if (raw.isNotBlank()) {
            viewModelScope.launch {
                val updated = (listOf(raw) + searchHistory.value.filterNot { it == raw }).take(12)
                settingsStore.update { it.copy(searchHistoryJson = json.encodeToString(updated)) }
            }
        }
        val langPart = _languageFilter.value.takeIf { it.isNotBlank() }?.let { " language:$it" }.orEmpty()
        val starsPart = if (_minStars.value > 0) " stars:>=${_minStars.value}" else ""
        val licensePart = _licenseFilter.value.takeIf { it.isNotBlank() }?.let { " license:$it" }.orEmpty()

        viewModelScope.launch {
            when (_selectedTab.value) {
                ExploreTab.REPOS -> {
                    _reposState.value = UiState.Loading
                    val q = (raw.ifBlank { "stars:>500" }) + langPart + starsPart + licensePart
                    opsRepo.searchRepos(q, sort = _sortOption.value)
                        .onSuccess { _reposState.value = UiState.Success(it) }
                        .onFailure { _reposState.value = UiState.Error(it.message ?: "Search failed") }
                }
                ExploreTab.TOPICS -> {
                    _reposState.value = UiState.Loading
                    val q = if (raw.isBlank()) "topic:android topic:kotlin" else "topic:${raw.lowercase().replace(" ", "-")}$langPart$starsPart"
                    opsRepo.searchRepos(q, sort = _sortOption.value)
                        .onSuccess { _reposState.value = UiState.Success(it) }
                        .onFailure { _reposState.value = UiState.Error(it.message ?: "Topic search failed") }
                }
                ExploreTab.CODE -> {
                    if (raw.isBlank()) return@launch
                    _codeState.value = UiState.Loading
                    opsRepo.searchCode(raw + langPart)
                        .onSuccess { _codeState.value = UiState.Success(it) }
                        .onFailure { _codeState.value = UiState.Error(it.message ?: "Code search failed") }
                }
                ExploreTab.ISSUES -> {
                    val q = raw.ifBlank { "is:open is:issue" }
                    _issuesState.value = UiState.Loading
                    opsRepo.searchIssues(q)
                        .onSuccess { _issuesState.value = UiState.Success(it) }
                        .onFailure { _issuesState.value = UiState.Error(it.message ?: "Issue search failed") }
                }
                ExploreTab.USERS -> {
                    _usersState.value = UiState.Loading
                    val q = (raw.ifBlank { "followers:>1000" }) + " type:user"
                    opsRepo.searchUsers(q)
                        .onSuccess { _usersState.value = UiState.Success(it) }
                        .onFailure { _usersState.value = UiState.Error(it.message ?: "User search failed") }
                }
                ExploreTab.ORGS -> {
                    _usersState.value = UiState.Loading
                    val q = (raw.ifBlank { "repos:>20" }) + " type:org"
                    opsRepo.searchUsers(q)
                        .onSuccess { _usersState.value = UiState.Success(it) }
                        .onFailure { _usersState.value = UiState.Error(it.message ?: "Org search failed") }
                }
                ExploreTab.COMMITS -> {
                    if (raw.isBlank()) return@launch
                    _commitsState.value = UiState.Loading
                    opsRepo.searchCommits(raw)
                        .onSuccess { _commitsState.value = UiState.Success(it) }
                        .onFailure { _commitsState.value = UiState.Error(it.message ?: "Commit search failed") }
                }
            }
        }
    }
}
