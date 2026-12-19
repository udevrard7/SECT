package com.sect.mobile.shared.presentation.dashboard

import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.EtudiantStats
import com.sect.mobile.shared.domain.model.EnseignantStats
import com.sect.mobile.shared.domain.model.User
import com.sect.mobile.shared.domain.usecase.auth.GetCurrentUserUseCase
import com.sect.mobile.shared.domain.usecase.dashboard.GetStatsEtudiantUseCase
import com.sect.mobile.shared.domain.usecase.dashboard.GetStatsEnseignantUseCase
import com.sect.mobile.shared.presentation.base.BaseViewModel
import com.sect.mobile.shared.presentation.base.UiEvent
import com.sect.mobile.shared.presentation.base.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * SECT Dashboard ViewModel — Dashboard role-specific (Étudiant / Enseignant)
 *
 * États :
 * - Loading : chargement initial
 * - Success : stats chargées
 * - Error : erreur (avec retry)
 *
 * Actions :
 * - refresh() : pull-to-refresh
 * - Navigation events vers écrans détaillés
 */

// ═══════════════════════════════════════════════════════════════
// UI STATE & EVENTS
// ═══════════════════════════════════════════════════════════════

sealed interface DashboardUiState {
    object Loading : DashboardUiState

    data class Success(
        val user: User,
        val etudiantStats: EtudiantStats?,
        val enseignantStats: EnseignantStats?,
    ) : DashboardUiState

    data class Error(
        val message: String,
        val recoverable: Boolean = true,
    ) : DashboardUiState
}

sealed interface DashboardUiEvent : UiEvent {
    data class NavigateToEpreuves(val role: String) : DashboardUiEvent
    data class NavigateToMessagerie : DashboardUiEvent
    data class NavigateToProfile : DashboardUiEvent
    data class NavigateToResultats : DashboardUiEvent
    data class NavigateToCorrections : DashboardUiEvent
    data class NavigateToTravail : DashboardUiEvent
    data class NavigateToExamPrep : DashboardUiEvent
    data class StartSession(val sessionId: String) : DashboardUiEvent
    data class ShowError(val message: String) : DashboardUiEvent
}

// ═══════════════════════════════════════════════════════════════
// VIEW MODEL
// ═══════════════════════════════════════════════════════════════

class DashboardViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val getStatsEtudiantUseCase: GetStatsEtudiantUseCase,
    private val getStatsEnseignantUseCase: GetStatsEnseignantUseCase,
) : BaseViewModel<DashboardUiState, DashboardUiEvent>() {

    init {
        loadDashboard()
    }

    private val _user = MutableStateFlow<User?>(null)
    val user: StateFlow<User?> = _user

    private val _etudiantStats = MutableStateFlow<EtudiantStats?>(null)
    val etudiantStats: StateFlow<EtudiantStats?> = _etudiantStats

    private val _enseignantStats = MutableStateFlow<EnseignantStats?>(null)
    val enseignantStats: StateFlow<EnseignantStats?> = _enseignantStats

    val isTeacher: StateFlow<Boolean> = _user.map { it?.role?.backendValue == "ENSEIGNANT" }.distinctUntilChanged()

    /** Charge dashboard (user + stats selon rôle) */
    fun loadDashboard() {
        viewModelScope.launch {
            _uiState.value = DashboardUiState.Loading
            val userResult = getCurrentUserUseCase.execute(NoParams())
            when (userResult) {
                is Result.Success -> {
                    _user.value = userResult.value
                    loadStatsForRole(userResult.value)
                }
                is Result.Failure -> {
                    _uiState.value = DashboardUiState.Error(userResult.error.userMessage)
                }
            }
        }
    }

    private fun loadStatsForRole(user: User) {
        viewModelScope.launch {
            when (user.role) {
                UserRole.ETUDIANT -> {
                    val result = getStatsEtudiantUseCase.execute(NoParams())
                    when (result) {
                        is Result.Success -> {
                            _etudiantStats.value = result.value
                            _uiState.value = DashboardUiState.Success(user, result.value, null)
                        }
                        is Result.Failure -> {
                            _uiState.value = DashboardUiState.Error(result.error.userMessage)
                        }
                    }
                }
                UserRole.ENSEIGNANT -> {
                    val result = getStatsEnseignantUseCase.execute(NoParams())
                    when (result) {
                        is Result.Success -> {
                            _enseignantStats.value = result.value
                            _uiState.value = DashboardUiState.Success(user, null, result.value)
                        }
                        is Result.Failure -> {
                            _uiState.value = DashboardUiState.Error(result.error.userMessage)
                        }
                    }
                }
                else -> {
                    // ADMIN/RESPONSABLE → redirigé vers web (géré au niveau navigation)
                    _uiState.value = DashboardUiState.Success(user, null, null)
                }
            }
        }
    }

    /** Pull-to-refresh */
    fun refresh() {
        _user.value?.let { loadDashboard() }
    }
}