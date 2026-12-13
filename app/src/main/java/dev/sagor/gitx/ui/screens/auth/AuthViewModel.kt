package dev.sagor.gitx.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sagor.gitx.data.remote.dto.DeviceCodeResponse
import dev.sagor.gitx.data.repository.AuthRepository
import dev.sagor.gitx.domain.model.AccountSession
import dev.sagor.gitx.domain.model.GitUser
import dev.sagor.gitx.util.SettingsDataStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuthUiState(
    val tokenInput: String = "",
    val enterpriseEnabled: Boolean = false,
    val baseUrlInput: String = "https://api.github.com/",
    val oauthClientId: String = "",
    val isVerifying: Boolean = false,
    val previewUser: GitUser? = null,
    val error: String? = null,
    val deviceCode: DeviceCodeResponse? = null,
    val isPollingDeviceFlow: Boolean = false
)

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val settingsStore: SettingsDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    val accounts: StateFlow<List<AccountSession>> = authRepository.accounts
    val activeAccount: StateFlow<AccountSession?> = authRepository.activeAccount

    private var pollJob: Job? = null

    init {
        viewModelScope.launch {
            settingsStore.settings.collect { settings ->
                if (_uiState.value.oauthClientId.isBlank() && settings.oauthClientId.isNotBlank()) {
                    _uiState.value = _uiState.value.copy(oauthClientId = settings.oauthClientId)
                }
            }
        }
    }

    fun updateToken(v: String) {
        _uiState.value = _uiState.value.copy(tokenInput = v, error = null, previewUser = null)
    }

    fun toggleEnterprise(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(
            enterpriseEnabled = enabled,
            baseUrlInput = if (enabled) "" else "https://api.github.com/",
            error = null,
            previewUser = null
        )
    }

    fun updateBaseUrl(v: String) {
        _uiState.value = _uiState.value.copy(baseUrlInput = v, error = null, previewUser = null)
    }

    fun updateOAuthClientId(v: String) {
        _uiState.value = _uiState.value.copy(oauthClientId = v, error = null)
        viewModelScope.launch {
            settingsStore.update { it.copy(oauthClientId = v.trim()) }
        }
    }

    fun verifyToken() {
        val state = _uiState.value
        if (state.tokenInput.isBlank()) {
            _uiState.value = state.copy(error = "Please enter a Personal Access Token")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isVerifying = true, error = null)
            val base = if (state.enterpriseEnabled) state.baseUrlInput else "https://api.github.com/"
            authRepository.previewToken(state.tokenInput, base)
                .onSuccess { user ->
                    _uiState.value = _uiState.value.copy(isVerifying = false, previewUser = user)
                }
                .onFailure { err ->
                    _uiState.value = _uiState.value.copy(
                        isVerifying = false,
                        error = err.message ?: "Failed to verify token"
                    )
                }
        }
    }

    fun confirmLogin(onLoggedIn: () -> Unit) {
        val state = _uiState.value
        val user = state.previewUser ?: return
        val base = if (state.enterpriseEnabled) state.baseUrlInput else "https://api.github.com/"
        authRepository.confirmAndSaveAccount(user, state.tokenInput, base)
        _uiState.value = AuthUiState(oauthClientId = state.oauthClientId)
        onLoggedIn()
    }

    fun startDeviceFlow(onLoggedIn: () -> Unit) {
        val clientId = _uiState.value.oauthClientId.trim()
        if (clientId.isBlank()) {
            _uiState.value = _uiState.value.copy(
                error = "Enter your GitHub OAuth App Client ID first (enable Device Flow in GitHub OAuth settings)."
            )
            return
        }
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isVerifying = true, error = null)
            authRepository.startDeviceFlow(clientId)
                .onSuccess { resp ->
                    _uiState.value = _uiState.value.copy(
                        isVerifying = false,
                        deviceCode = resp,
                        isPollingDeviceFlow = true
                    )
                    authRepository.pollDeviceFlowToken(clientId, resp.deviceCode, resp.interval)
                        .onSuccess { accessToken ->
                            authRepository.previewToken(accessToken)
                                .onSuccess { user ->
                                    authRepository.confirmAndSaveAccount(user, accessToken)
                                    _uiState.value = AuthUiState(oauthClientId = clientId)
                                    onLoggedIn()
                                }
                                .onFailure { e ->
                                    _uiState.value = _uiState.value.copy(
                                        isPollingDeviceFlow = false,
                                        error = e.message ?: "Token verification failed"
                                    )
                                }
                        }
                        .onFailure { e ->
                            _uiState.value = _uiState.value.copy(
                                isPollingDeviceFlow = false,
                                error = e.message ?: "Device flow failed"
                            )
                        }
                }
                .onFailure { e ->
                    _uiState.value = _uiState.value.copy(
                        isVerifying = false,
                        error = e.message ?: "Could not start Device Flow"
                    )
                }
        }
    }

    fun switchAccount(id: Long) = authRepository.switchAccount(id)
    fun removeAccount(id: Long) = authRepository.removeAccount(id)
}
