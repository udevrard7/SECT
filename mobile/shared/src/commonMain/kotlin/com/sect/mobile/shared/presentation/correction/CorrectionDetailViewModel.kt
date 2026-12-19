package com.sect.mobile.shared.presentation.correction

import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.CorrectionSession
import com.sect.mobile.shared.domain.model.QuestionForGrading
import com.sect.mobile.shared.domain.usecase.correction.*
import com.sect.mobile.shared.presentation.base.BaseViewModel
import com.sect.mobile.shared.presentation.base.UiEvent
import com.sect.mobile.shared.presentation.base.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * SECT Correction Detail ViewModel — Notation question par question
 *
 * Features :
 * - Session avec questions à corriger (QuestionForGrading avec reponseCorrecte)
 * - Score par question (0 à bareme) + commentaire
 * - IA Grading assist (iaGradeSoumission) → pré-remplit score + commentaire
 * - Navigation question précédente/suivante
 * - Finaliser (marque session CORRIGEE) / Retourner (marque RETOURNEE)
 * - Sauvegarde auto (draft local) + sync serveur
 */

// ═══════════════════════════════════════════════════════════════
// UI STATE & EVENTS
// ═══════════════════════════════════════════════════════════════

sealed interface CorrectionDetailUiState {
    data class Loading() : CorrectionDetailUiState
    data class Success(
        val session: CorrectionSession,
        val questions: List<QuestionForGrading>,
        val currentQuestionIndex: Int,
        val grades: Map<String, GradeInput>, // questionId -> GradeInput
        val isSaving: Boolean,
        val isFinalizing: Boolean,
    ) : CorrectionDetailUiState
    data class Error(val message: String) : CorrectionDetailUiState
    data class Finalized(val session: CorrectionSession) : CorrectionDetailUiState
    data class Returned(val session: CorrectionSession) : CorrectionDetailUiState
}

data class GradeInput(
    val score: Double?, // null = non noté
    val commentaire: String?,
    val isDraft: Boolean = true, // true = local draft, false = saved to server
)

sealed interface CorrectionDetailUiEvent : UiEvent {
    data class NavigateBack : CorrectionDetailUiEvent
    data class NavigateToResults(val epreuveId: String) : CorrectionDetailUiEvent
    data class ShowError(val message: String) : CorrectionDetailUiEvent
    data class ShowSuccess(val message: String) : CorrectionDetailUiEvent
    data class AiGradeRequested(val questionId: String) : CorrectionDetailUiEvent
    data class QuestionNavigated(val index: Int) : CorrectionDetailUiEvent
}

// ═══════════════════════════════════════════════════════════════
// VIEW MODEL
// ═══════════════════════════════════════════════════════════════

class CorrectionDetailViewModel(
    private val saveGradeUseCase: SaveGradeUseCase,
    private val finalizeCorrectionUseCase: FinalizeCorrectionUseCase,
    private val retournerCorrectionUseCase: RetournerCorrectionUseCase,
    private val aiGradeSoumissionUseCase: AiGradeSoumissionUseCase, // from devoir usecases
) : BaseViewModel<CorrectionDetailUiState, CorrectionDetailUiEvent>() {

    private val _session = MutableStateFlow<CorrectionSession?>(null)
    val session: StateFlow<CorrectionSession?> = _session

    private val _questions = MutableStateFlow<List<com.sect.mobile.shared.domain.model.QuestionForGrading>>(emptyList())
    val questions: StateFlow<List<com.sect.mobile.shared.domain.model.QuestionForGrading>> = _questions

    private val _currentQuestionIndex = MutableStateFlow(0)
    val currentQuestionIndex: StateFlow<Int> = _currentQuestionIndex

    private val _grades = MutableStateFlow<Map<String, GradeInput>>(emptyMap())
    val grades: StateFlow<Map<String, GradeInput>> = _grades

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving

    private val _isFinalizing = MutableStateFlow(false)
    val isFinalizing: StateFlow<Boolean> = _isFinalizing

    init {
        // La session est passée via selectSession dans CorrectionsViewModel
    }

    fun initialize(session: CorrectionSession) {
        _session.value = session
        // Les questions sont déjà dans session.questionsForGrading
        _questions.value = session.questionsForGrading ?: emptyList()
        _currentQuestionIndex.value = 0
        _uiState.value = CorrectionDetailUiState.Success(
            session = session,
            questions = _questions.value,
            currentQuestionIndex = 0,
            grades = emptyMap(),
            isSaving = false,
            isFinalizing = false,
        )
    }

    fun goToQuestion(index: Int) {
        _currentQuestionIndex.update { it.coerceIn(0, _questions.value.size - 1) }
        sendEvent(CorrectionDetailUiEvent.QuestionNavigated(_currentQuestionIndex.value))
    }

    fun nextQuestion() {
        goToQuestion(_currentQuestionIndex.value + 1)
    }

    fun previousQuestion() {
        goToQuestion(_currentQuestionIndex.value - 1)
    }

    fun setGrade(questionId: String, score: Double?, commentaire: String?) {
        _grades.update { current ->
            current + (questionId to GradeInput(score = score, commentaire = commentaire, isDraft = true))
        }
        // Auto-save draft local (pas serveur)
    }

    fun saveGrade(questionId: String) {
        val grade = _grades.value[questionId] ?: return
        if (grade.score == null) return

        _isSaving.value = true
        viewModelScope.launch {
            val result = saveGradeUseCase.execute(SaveGradeParams(
                sessionId = _session.value?.id ?: return@launch,
                questionId = questionId,
                score = grade.score!!,
                commentaire = grade.commentaire,
            ))
            _isSaving.value = false
            when (result) {
                is Result.Success -> {
                    _grades.update { current ->
                        current + (questionId to grade.copy(isDraft = false))
                    }
                    sendEvent(CorrectionDetailUiEvent.ShowSuccess("Note enregistrée"))
                }
                is Result.Failure -> sendEvent(CorrectionDetailUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    // IA Grading Assist
    fun requestAiGrade(questionId: String) {
        _isSaving.value = true
        sendEvent(CorrectionDetailUiEvent.AiGradeRequested(questionId))
        viewModelScope.launch {
            // Utilise aiGradeSoumission de devoir (même logique)
            val result = aiGradeSoumissionUseCase.execute(questionId)
            _isSaving.value = false
            when (result) {
                is Result.Success -> {
                    // L'IA a pré-noté, on récupère via refresh ou event
                    sendEvent(CorrectionDetailUiEvent.ShowSuccess("Note IA générée"))
                    // TODO: Refresh question pour voir la note IA
                }
                is Result.Failure -> sendEvent(CorrectionDetailUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun finalizeCorrection() {
        val session = _session.value ?: return
        _isFinalizing.value = true
        viewModelScope.launch {
            val result = finalizeCorrectionUseCase.execute(FinalizeCorrectionParams(session.id))
            _isFinalizing.value = false
            when (result) {
                is Result.Success -> {
                    val updatedSession = session.copy(statut = "CORRIGEE")
                    _session.value = updatedSession
                    _uiState.value = CorrectionDetailUiState.Finalized(updatedSession)
                    sendEvent(CorrectionDetailUiEvent.ShowSuccess("Correction finalisée"))
                }
                is Result.Failure -> sendEvent(CorrectionDetailUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun retournerCorrection() {
        val session = _session.value ?: return
        _isFinalizing.value = true
        viewModelScope.launch {
            val result = retournerCorrectionUseCase.execute(RetournerCorrectionParams(session.id))
            _isFinalizing.value = false
            when (result) {
                is Result.Success -> {
                    val updatedSession = session.copy(statut = "RETOURNEE")
                    _session.value = updatedSession
                    _uiState.value = CorrectionDetailUiState.Returned(updatedSession)
                    sendEvent(CorrectionDetailUiEvent.ShowSuccess("Copie retournée à l'étudiant"))
                }
                is Result.Failure -> sendEvent(CorrectionDetailUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun goToQuestion(index: Int) {
        _currentQuestionIndex.update { it.coerceIn(0, _questions.value.size - 1) }
    }

    val currentQuestion: StateFlow<com.sect.mobile.shared.domain.model.QuestionForGrading?> = _questions.map { list ->
        val idx = _currentQuestionIndex.value
        if (list.indices.contains(idx)) list[idx] else null
    }.distinctUntilChanged()
}

// ════════════════════════════════════════════════════════════════
// PARAMS (à aligner avec backend)
// ═══════════════════════════════════════════════════════════════

data class SaveGradeParams(
    val sessionId: String,
    val questionId: String,
    val score: Double,
    val commentaire: String?,
)

data class FinalizeCorrectionParams(val sessionId: String)
data class RetournerCorrectionParams(val sessionId: String)