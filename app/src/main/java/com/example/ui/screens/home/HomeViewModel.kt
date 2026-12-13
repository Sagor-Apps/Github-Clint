package com.example.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.AuthRepository
import com.example.data.repository.GitHubRepository
import com.example.data.repository.HomeDashboardData
import com.example.domain.model.UiState
import com.example.util.SettingsDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

class HomeViewModel(
    private val gitHubRepository: GitHubRepository,
    private val authRepository: AuthRepository,
    private val settingsStore: SettingsDataStore
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<HomeDashboardData>>(UiState.Loading)
    val state: StateFlow<UiState<HomeDashboardData>> = _state.asStateFlow()

    private val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    private val _selectedYear = MutableStateFlow(currentYear)
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    val availableYears: List<Int> = (currentYear downTo (currentYear - 4)).toList()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _sectionOrder = MutableStateFlow(
        listOf("contrib", "quick", "pinned", "recent", "assigned", "reviews", "activity")
    )
    val sectionOrder: StateFlow<List<String>> = _sectionOrder.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = settingsStore.settings.first().homeSectionsOrder
            _sectionOrder.value = saved.split(",").filter { it.isNotBlank() }
        }
        loadDashboard()
    }

    fun selectYear(year: Int) {
        _selectedYear.value = year
        loadDashboard(refresh = true)
    }

    fun loadDashboard(refresh: Boolean = false) {
        val account = authRepository.activeAccount.value ?: return
        viewModelScope.launch {
            if (refresh) _isRefreshing.value = true else _state.value = UiState.Loading
            gitHubRepository.getHomeDashboard(account.login, _selectedYear.value)
                .onSuccess { data ->
                    _state.value = UiState.Success(data)
                }
                .onFailure { err ->
                    _state.value = UiState.Error(err.message ?: "Failed to load home feed")
                }
            _isRefreshing.value = false
        }
    }

    fun updateSectionOrder(newOrder: List<String>) {
        _sectionOrder.value = newOrder
        viewModelScope.launch {
            settingsStore.update { it.copy(homeSectionsOrder = newOrder.joinToString(",")) }
        }
    }
}
