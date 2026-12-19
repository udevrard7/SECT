package com.sect.mobile.shared.presentation.correction

import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.CorrectionSession
import com.sect.mobile.shared.domain.usecase.correction.*
import com.sect.mobile.shared.presentation.base.BaseViewModel
import com.sect.mobile.shared.presentation.base.UiEvent
import com.sect.mobile.shared.presentation.base.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * SECT Corrections ViewModel — Workflow correction enseignant
 *
 * Features :
 * - Liste sessions à corriger (temps réel via SSE)
 * - Sélection session → CorrectionDetailScreen
 * - Notation question par question (saveGrade)
 * - IA Grading assist (iaGradeSoumission)
 * - Finaliser / Retourner session
 * - Badge count non corrigées
 */

// ═══════════════════════════════════════════════════════════════
// UI STATE & EVENTS
// ═══════════════════════════════════════════════════════════════

sealed interface CorrectionsUiState {
    data class Loading() : CorrectionsUiState
    data class Success(
        val sessions: List<CorrectionSession>,
        val selectedSession: CorrectionSession? = null,
    ) : CorrectionsUiState
    data class Error(val message: String) : CorrectionsUiState
}

sealed interface CorrectionsUiEvent : UiEvent {
    data class NavigateToDetail(val session: CorrectionSession) : CorrectionsUiEvent
    data class ShowError(val message: String) : CorrectionsUiEvent
    data class ShowSuccess(val message: String) : CorrectionsUiEvent
}

// ═══════════════════════════════════════════════════════════════
// VIEW MODEL
// ═══════════════════════════════════════════════════════════════

class CorrectionsViewModel(
    private val getSessionsACorrigerUseCase: GetSessionsACorrigerUseCase,
    private val saveGradeUseCase: SaveGradeUseCase,
    private val finalizeCorrectionUseCase: FinalizeCorrectionUseCase,
    private val retournerCorrectionUseCase: RetournerCorrectionUseCase,
) : BaseViewModel<CorrectionsUiState, CorrectionsUiEvent>() {

    private val _sessions = MutableStateFlow<List<CorrectionSession>>(emptyList())
    val sessions: StateFlow<List<CorrectionSession>> = _sessions

    private val _selectedSession = MutableStateFlow<CorrectionSession?>(null)
    val selectedSession: StateFlow<CorrectionSession?> = _selectedSession

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    init {
        loadSessions()
    }

    fun loadSessions() {
        viewModelScope.launch {
            _isLoading.value = true
            val result = getSessionsACorrigerUseCase.execute(NoParams())
            _isLoading.value = false
            when (result) {
                is Result.Success -> {
                    _sessions.value = result.value
                    _uiState.value = CorrectionsUiState.Success(result.value)
                }
                is Result.Failure -> _uiState.value = CorrectionsUiState.Error(result.error.userMessage)
            }
        }
    }

    fun selectSession(session: CorrectionSession) {
        _selectedSession.value = session
        sendEvent(CorrectionsUiEvent.NavigateToDetail(session))
    }

    fun refresh() {
        loadSessions()
    }

    // Badge count pour navigation
    val pendingCorrectionsCount: Int
        get() = _sessions.value.count { it.statut == "A_CORRIGER" }

    // Note: Les actions de notation (saveGrade, finalize, retourner)
    // sont gérées dans CorrectionDetailViewModel
}