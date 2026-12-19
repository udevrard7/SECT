package com.sect.mobile.shared.presentation.auth

import com.sect.mobile.shared.core.AppError
import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.AuthSession
import com.sect.mobile.shared.domain.model.User
import com.sect.mobile.shared.domain.usecase.auth.*
import com.sect.mobile.shared.presentation.base.BaseViewModel
import com.sect.mobile.shared.presentation.base.UiEvent
import com.sect.mobile.shared.presentation.base.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * SECT Auth ViewModel — Gestion authentification complète
 *
 * Features :
 * - Login (email/password + matricule)
 * - Auto-refresh token (background, transparent)
 * - Biometric unlock (FaceID/Fingerprint)
 * - Session restore (cold start)
 * - Offline queue (actions en attente)
 * - Logout (local + serveur)
 * - Password reset flow
 *
 * États :
 * - Unauthenticated : écran login
 * - Authenticating : chargement
 * - Authenticated : utilisateur connecté
 * - RequiresBiometric : biométrique requis
 * - RequiresPasswordChange : 1er login / reset
 * - Error : erreur affichable
 */

// ════════════════════════════════════════════════════════════════
// UI STATE & EVENTS
// ═══════════════════════════════════════════════════════════════

sealed interface AuthUiState {
    data class Unauthenticated(
        val lastError: String? = null,
        val rememberMe: Boolean = false,
    ) : AuthUiState

    object Authenticating : AuthUiState

    data class Authenticated(
        val user: User,
        val session: AuthSession,
    ) : AuthUiState

    object RequiresBiometric : AuthUiState

    data class RequiresPasswordChange(
        val user: User,
        val session: AuthSession,
    ) : AuthUiState

    data class Error(
        val message: String,
        val recoverable: Boolean = true,
    ) : AuthUiState
}

sealed interface AuthUiEvent : UiEvent {
    data class NavigateToDashboard(val role: String) : AuthUiEvent
    data class NavigateToPasswordChange(val user: User, val session: AuthSession) : AuthUiEvent
    data class NavigateToBiometricSetup : AuthUiEvent
    data class ShowError(val message: String) : AuthUiEvent
    data class ShowSuccess(val message: String) : AuthUiEvent
    data class LogoutCompleted : AuthUiEvent
    data class BiometricPromptRequired : AuthUiEvent
}

// ════════════════════════════════════════════════════════════════
// VIEW MODEL
// ═══════════════════════════════════════════════════════════════

class AuthViewModel(
    private val loginUseCase: LoginUseCase,
    private val refreshTokenUseCase: RefreshTokenUseCase,
    private val logoutUseCase: LogoutUseCase,
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val biometricAuthUseCase: BiometricAuthUseCase,
    private val requestPasswordResetUseCase: RequestPasswordResetUseCase,
    private val confirmPasswordResetUseCase: ConfirmPasswordResetUseCase,
    private val changePasswordUseCase: ChangePasswordUseCase,
    private val restoreSessionUseCase: RestoreSessionUseCase,
) : BaseViewModel<AuthUiState, AuthUiEvent>() {

    init {
        restoreSession()
    }

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser

    private val _authSession = MutableStateFlow<AuthSession?>(null)
    val authSession: StateFlow<AuthSession?> = _authSession

    val isAuthenticated: StateFlow<Boolean> = kotlinx.coroutines.flow.combine(_currentUser, _authSession) { user, session ->
        user != null && session != null
    }.distinctUntilChanged()

    /** Restaure la session depuis le cache (cold start) */
    private fun restoreSession() {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Authenticating
            val result = restoreSessionUseCase.execute(NoParams())
            when (result) {
                is Result.Success -> {
                    _currentUser.value = result.value.user
                    _authSession.value = result.value.session
                    _uiState.value = AuthUiState.Authenticated(result.value.user, result.value.session)
                    if (result.value.user.mustChangePwd) {
                        _uiState.value = AuthUiState.RequiresPasswordChange(result.value.user, result.value.session)
                        sendEvent(AuthUiEvent.NavigateToPasswordChange(result.value.user, result.value.session))
                    } else {
                        sendEvent(AuthUiEvent.NavigateToDashboard(result.value.user.role.backendValue))
                    }
                    startAutoRefresh()
                }
                is Result.Failure -> {
                    _uiState.value = AuthUiState.Unauthenticated()
                }
            }
        }
    }

    /** Login email/password ou matricule */
    fun login(identifier: String, password: String, rememberMe: Boolean = false) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Authenticating
            val result = loginUseCase.execute(LoginParams(identifier, password, rememberMe))
            when (result) {
                is Result.Success -> {
                    _currentUser.value = result.value.user
                    _authSession.value = result.value.session
                    _uiState.value = AuthUiState.Authenticated(result.value.user, result.value.session)
                    if (result.value.user.mustChangePwd) {
                        _uiState.value = AuthUiState.RequiresPasswordChange(result.value.user, result.value.session)
                        sendEvent(AuthUiEvent.NavigateToPasswordChange(result.value.user, result.value.session))
                    } else {
                        sendEvent(AuthUiEvent.NavigateToDashboard(result.value.user.role.backendValue))
                    }
                    startAutoRefresh()
                }
                is Result.Failure -> {
                    _uiState.value = AuthUiState.Error(result.error.userMessage)
                }
            }
        }
    }

    /** Login biométrique (après setup) */
    fun loginWithBiometric() {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Authenticating
            val result = biometricAuthUseCase.execute(NoParams())
            when (result) {
                is Result.Success -> {
                    _currentUser.value = result.value.user
                    _authSession.value = result.value.session
                    _uiState.value = AuthUiState.Authenticated(result.value.user, result.value.session)
                    sendEvent(AuthUiEvent.NavigateToDashboard(result.value.user.role.backendValue))
                    startAutoRefresh()
                }
                is Result.Failure -> {
                    _uiState.value = AuthUiState.Error(result.error.userMessage)
                }
            }
        }
    }

    /** Demande réinitialisation mot de passe */
    fun requestPasswordReset(email: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Authenticating
            val result = requestPasswordResetUseCase.execute(RequestPasswordResetParams(email))
            when (result) {
                is Result.Success -> sendEvent(AuthUiEvent.ShowSuccess("Email de réinitialisation envoyé."))
                is Result.Failure -> _uiState.value = AuthUiState.Error(result.error.userMessage)
            }
        }
    }

    /** Confirme réinitialisation avec token */
    fun confirmPasswordReset(token: String, newPassword: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Authenticating
            val result = confirmPasswordResetUseCase.execute(ConfirmPasswordResetParams(token, newPassword))
            when (result) {
                is Result.Success -> sendEvent(AuthUiEvent.ShowSuccess("Mot de passe réinitialisé. Connectez-vous."))
                is Result.Failure -> _uiState.value = AuthUiState.Error(result.error.userMessage)
            }
        }
    }

    /** Change mot de passe (utilisateur connecté) */
    fun changePassword(currentPassword: String, newPassword: String) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Authenticating
            val result = changePasswordUseCase.execute(ChangePasswordParams(currentPassword, newPassword))
            when (result) {
                is Result.Success -> sendEvent(AuthUiEvent.ShowSuccess("Mot de passe modifié."))
                is Result.Failure -> _uiState.value = AuthUiState.Error(result.error.userMessage)
            }
        }
    }

    /** Logout */
    fun logout() {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Authenticating
            val result = logoutUseCase.execute(NoParams())
            when (result) {
                is Result.Success -> {
                    _currentUser.value = null
                    _authSession.value = null
                    stopAutoRefresh()
                    _uiState.value = AuthUiState.Unauthenticated()
                    sendEvent(AuthUiEvent.LogoutCompleted)
                }
                is Result.Failure -> {
                    _currentUser.value = null
                    _authSession.value = null
                    stopAutoRefresh()
                    _uiState.value = AuthUiState.Unauthenticated()
                    sendEvent(AuthUiEvent.LogoutCompleted)
                }
            }
        }
    }

    /** Setup biométrique (après 1er login réussi) */
    fun setupBiometric() {
        viewModelScope.launch {
            val result = biometricAuthUseCase.setup()
            when (result) {
                is Result.Success -> sendEvent(AuthUiEvent.ShowSuccess("Biométrique activé."))
                is Result.Failure -> sendEvent(AuthUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // AUTO REFRESH TOKEN
    // ═══════════════════════════════════════════════════════════════

    private var autoRefreshJob: kotlinx.coroutines.Job? = null

    private fun startAutoRefresh() {
        autoRefreshJob?.cancel()
        autoRefreshJob = viewModelScope.launch {
            while (isActive) {
                val session = _authSession.value
                if (session != null) {
                    val expiresIn = session.expiresAt.epochMilliseconds - kotlinx.datetime.Clock.System.now().epochMilliseconds
                    val refreshThreshold = 2 * 60 * 1000 // 2 min
                    val delay = (expiresIn - refreshThreshold).coerceAtLeast(30_000).coerceAtMost(30 * 60 * 1000)
                    kotlinx.coroutines.delay(delay)
                    if (!isActive) break

                    val result = refreshTokenUseCase.execute(NoParams())
                    if (result.isFailure) {
                        logout()
                        break
                    } else {
                        _authSession.value = result.getOrNull()
                    }
                } else {
                    break
                }
            }
        }
    }

    private fun stopAutoRefresh() {
        autoRefreshJob?.cancel()
        autoRefreshJob = null
    }

    override fun onCleared() {
        stopAutoRefresh()
        super.onCleared()
    }
}

// ════════════════════════════════════════════════════════════════
// USE CASES PARAMS
// ═══════════════════════════════════════════════════════════════

data class LoginParams(
    val identifier: String,
    val password: String,
    val rememberMe: Boolean = false,
)

data class RequestPasswordResetParams(val email: String)
data class ConfirmPasswordResetParams(val token: String, val newPassword: String)
data class ChangePasswordParams(val currentPassword: String, val newPassword: String)

// ════════════════════════════════════════════════════════════════
// TYPE ALIAS — AuthResult from domain.usecase.auth
// ════════════════════════════════════════════════════════════════

typealias AuthResult = com.sect.mobile.shared.domain.usecase.auth.AuthResult
