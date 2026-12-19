package com.sect.mobile.shared.presentation.examprep

import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.examprep.*
import com.sect.mobile.shared.domain.usecase.examprep.*
import com.sect.mobile.shared.presentation.base.BaseViewModel
import com.sect.mobile.shared.presentation.base.UiEvent
import com.sect.mobile.shared.presentation.base.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * SECT ExamPrep Consolidated ViewModel — 4 onglets unifiés
 *
 * Remplace les 11 ViewModels précédents par un seul ViewModel
 * gérant 4 onglets principaux + modaux pour les features.
 *
 * Onglets :
 * 1. AUJOURD'HUI — SRS dues, sessions, lacunes
 * 2. COURS — Documents, lecteur, flashcards
 * 3. PROGRESSION — Stats, graphiques, heatmap
 * 4. OUTILS — Pratique, Q&A, Planning, Audio, Aide
 */

// ═══════════════════════════════════════════════════════════════
// TABS ENUM
// ═══════════════════════════════════════════════════════════════

enum class ExamPrepTab { AUJOURDHUI, COURS, PROGRESSION, OUTILS }

// ═══════════════════════════════════════════════════════════════
// UI STATE & EVENTS
// ═══════════════════════════════════════════════════════════════

sealed interface ExamPrepUiState {
    data class Loading() : ExamPrepUiState

    data class Success(
        val selectedTab: ExamPrepTab,
        val aujourdhui: AujourdhuiDashboard?,
        val cours: CoursDashboard?,
        val progression: ProgressionDashboard?,
        val outils: OutilsDashboard?,
    ) : ExamPrepUiState

    data class Error(val message: String) : ExamPrepUiState
}

sealed interface ExamPrepUiEvent : UiEvent {
    data class NavigateToReview(val session: ReviewSession) : ExamPrepUiEvent
    data class NavigateToDocumentReader(val documentId: String) : ExamPrepUiEvent
    data class NavigateToFlashcards(val documentId: String) : ExamPrepUiEvent
    data class NavigateToPractice(val session: PracticeSession) : ExamPrepUiEvent
    data class NavigateToQa : ExamPrepUiEvent
    data class NavigateToPlanning : ExamPrepUiEvent
    data class NavigateToAudio(val audio: DocumentAudio?) : ExamPrepUiEvent
    data class NavigateToHelp(val thread: HelpThread?) : ExamPrepUiEvent
    data class ShowGenerateFlashcards(val documentId: String, val text: String) : ExamPrepUiEvent
    data class ShowCreateStudySession : ExamPrepUiEvent
    data class ShowGenerateAudio(val documentId: String) : ExamPrepUiEvent
    data class ShowCreateHelpThread(val documentId: String, val chapterId: String?) : ExamPrepUiEvent
    data class ShowError(val message: String) : ExamPrepUiEvent
    data class ShowSuccess(val message: String) : ExamPrepUiEvent
}

// ═══════════════════════════════════════════════════════════════
// VIEW MODEL
// ═══════════════════════════════════════════════════════════════

class ExamPrepConsolidatedViewModel(
    // Aujourd'hui
    private val getAujourdhuiDashboardUseCase: GetAujourdhuiDashboardUseCase,
    private val startReviewSessionUseCase: StartReviewSessionUseCase,
    private val submitReviewAnswerUseCase: SubmitReviewAnswerUseCase,
    // Cours
    private val getCoursDashboardUseCase: GetCoursDashboardUseCase,
    private val generateFlashcardsUseCase: GenerateFlashcardsUseCase,
    private val getFlashcardsUseCase: GetFlashcardsUseCase,
    // Progression
    private val getProgressionDashboardUseCase: GetProgressionDashboardUseCase,
    private val exportProgressionPdfUseCase: ExportProgressionPdfUseCase,
    // Outils
    private val startPracticeSessionUseCase: StartPracticeSessionUseCase,
    private val submitPracticeAnswerUseCase: SubmitPracticeAnswerUseCase,
    private val askQuestionUseCase: AskQuestionUseCase,
    private val createStudySessionUseCase: CreateStudySessionUseCase,
    private val getStudySessionsUseCase: GetStudySessionsUseCase,
    private val generateAudioUseCase: GenerateAudioUseCase,
    private val getAudioListUseCase: GetAudioListUseCase,
    private val createHelpThreadUseCase: CreateHelpThreadUseCase,
    private val getHelpThreadsUseCase: GetHelpThreadsUseCase,
) : BaseViewModel<ExamPrepUiState, ExamPrepUiEvent>() {

    private val _selectedTab = MutableStateFlow(ExamPrepTab.AUJOURDHUI)
    val selectedTab: StateFlow<ExamPrepTab> = _selectedTab

    private val _aujourdhui = MutableStateFlow<AujourdhuiDashboard?>(null)
    val aujourdhui: StateFlow<AujourdhuiDashboard?> = _aujourdhui

    private val _cours = MutableStateFlow<CoursDashboard?>(null)
    val cours: StateFlow<CoursDashboard?> = _cours

    private val _progression = MutableStateFlow<ProgressionDashboard?>(null)
    val progression: StateFlow<ProgressionDashboard?> = _progression

    private val _outils = MutableStateFlow<OutilsDashboard?>(null)
    val outils: StateFlow<OutilsDashboard?> = _outils

    init {
        loadAll()
    }

    fun selectTab(tab: ExamPrepTab) {
        _selectedTab.value = tab
        loadTab(tab)
    }

    private fun loadAll() {
        _uiState.value = ExamPrepUiState.Loading()
        loadTab(ExamPrepTab.AUJOURDHUI)
        loadTab(ExamPrepTab.COURS)
        loadTab(ExamPrepTab.PROGRESSION)
        loadTab(ExamPrepTab.OUTILS)
    }

    private fun loadTab(tab: ExamPrepTab) {
        when (tab) {
            ExamPrepTab.AUJOURDHUI -> loadAujourdhui()
            ExamPrepTab.COURS -> loadCours()
            ExamPrepTab.PROGRESSION -> loadProgression()
            ExamPrepTab.OUTILS -> loadOutils()
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // ONGLET 1 : AUJOURD'HUI
    // ═══════════════════════════════════════════════════════════════

    private fun loadAujourdhui() {
        viewModelScope.launch {
            val result = getAujourdhuiDashboardUseCase.execute(ExamPrepConsolidatedUseCases.AujourdhuiParams())
            when (result) {
                is Result.Success -> _aujourdhui.value = result.value
                is Result.Failure -> sendEvent(ExamPrepUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun startReview(limit: Int = 20, documentIds: List<String> = emptyList()) {
        viewModelScope.launch {
            val result = startReviewSessionUseCase.execute(ExamPrepConsolidatedUseCases.StartReviewParams(limit, documentIds))
            when (result) {
                is Result.Success -> sendEvent(ExamPrepUiEvent.NavigateToReview(result.value))
                is Result.Failure -> sendEvent(ExamPrepUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun submitReviewAnswer(reviewItemId: String, quality: Int, responseTimeMs: Long) {
        viewModelScope.launch {
            val result = submitReviewAnswerUseCase.execute(ExamPrepConsolidatedUseCases.SubmitReviewParams(reviewItemId, quality, responseTimeMs))
            when (result) {
                is Result.Success -> {
                    // Refresh aujourdhui
                    loadAujourdhui()
                }
                is Result.Failure -> sendEvent(ExamPrepUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // ONGLET 2 : COURS
    // ═══════════════════════════════════════════════════════════════

    private fun loadCours() {
        viewModelScope.launch {
            val result = getCoursDashboardUseCase.execute(ExamPrepConsolidatedUseCases.CoursParams())
            when (result) {
                is Result.Success -> _cours.value = result.value
                is Result.Failure -> sendEvent(ExamPrepUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun onDocumentClick(documentId: String) {
        sendEvent(ExamPrepUiEvent.NavigateToDocumentReader(documentId))
    }

    fun onFlashcardsClick(documentId: String) {
        sendEvent(ExamPrepUiEvent.NavigateToFlashcards(documentId))
    }

    fun generateFlashcards(documentId: String, highlightedText: String, context: String?) {
        viewModelScope.launch {
            val result = generateFlashcardsUseCase.execute(ExamPrepConsolidatedUseCases.GenerateFlashcardsParams(documentId, highlightedText, context))
            when (result) {
                is Result.Success -> sendEvent(ExamPrepUiEvent.ShowSuccess("${result.value.size} flashcards générées"))
                is Result.Failure -> sendEvent(ExamPrepUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun onGenerateFlashcardsClick(documentId: String, text: String) {
        sendEvent(ExamPrepUiEvent.ShowGenerateFlashcards(documentId, text))
    }

    // ═══════════════════════════════════════════════════════════════
    // ONGLET 3 : PROGRESSION
    // ═══════════════════════════════════════════════════════════════

    private fun loadProgression() {
        viewModelScope.launch {
            val result = getProgressionDashboardUseCase.execute(ExamPrepConsolidatedUseCases.ProgressionParams())
            when (result) {
                is Result.Success -> _progression.value = result.value
                is Result.Failure -> sendEvent(ExamPrepUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun exportProgressionPdf() {
        viewModelScope.launch {
            val result = exportProgressionPdfUseCase.execute("30d")
            when (result) {
                is Result.Success -> sendEvent(ExamPrepUiEvent.ShowSuccess("PDF exporté : ${result.value}"))
                is Result.Failure -> sendEvent(ExamPrepUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // ONGLET 4 : OUTILS
    // ═══════════════════════════════════════════════════════════════

    private fun loadOutils() {
        viewModelScope.launch {
            val result = getOutilsDashboardUseCase.execute(NoParams())
            when (result) {
                is Result.Success -> _outils.value = result.value
                is Result.Failure -> sendEvent(ExamPrepUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    // --- Pratique ---
    fun startPractice(documentId: String?, questionCount: Int = 10, types: List<String> = emptyList(), difficulte: String? = null) {
        viewModelScope.launch {
            val result = startPracticeSessionUseCase.execute(ExamPrepConsolidatedUseCases.PratiqueParams(documentId, questionCount, types, difficulte))
            when (result) {
                is Result.Success -> sendEvent(ExamPrepUiEvent.NavigateToPractice(result.value))
                is Result.Failure -> sendEvent(ExamPrepUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    // --- Q&A ---
    fun askQuestion(question: String, documentIds: List<String> = emptyList()) {
        viewModelScope.launch {
            val result = askQuestionUseCase.execute(ExamPrepConsolidatedUseCases.AskQuestionParams(question, documentIds))
            when (result) {
                is Result.Success -> sendEvent(ExamPrepUiEvent.NavigateToQa)
                is Result.Failure -> sendEvent(ExamPrepUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    // --- Planning ---
    fun onCreateStudySessionClick() {
        sendEvent(ExamPrepUiEvent.ShowCreateStudySession)
    }

    fun createStudySession(params: ExamPrepConsolidatedUseCases.CreateStudySessionParams) {
        viewModelScope.launch {
            val result = createStudySessionUseCase.execute(params)
            when (result) {
                is Result.Success -> {
                    sendEvent(ExamPrepUiEvent.ShowSuccess("Session planifiée"))
                    loadOutils()
                }
                is Result.Failure -> sendEvent(ExamPrepUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    // --- Audio ---
    fun onGenerateAudioClick(documentId: String) {
        sendEvent(ExamPrepUiEvent.ShowGenerateAudio(documentId))
    }

    fun generateAudio(documentId: String, voice: String = "default", speed: Float = 1.0f) {
        viewModelScope.launch {
            val result = generateAudioUseCase.execute(ExamPrepConsolidatedUseCases.GenerateAudioParams(documentId, voice, speed))
            when (result) {
                is Result.Success -> {
                    sendEvent(ExamPrepUiEvent.ShowSuccess("Audio généré"))
                    sendEvent(ExamPrepUiEvent.NavigateToAudio(result.value))
                }
                is Result.Failure -> sendEvent(ExamPrepUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun onAudioClick(audio: DocumentAudio) {
        sendEvent(ExamPrepUiEvent.NavigateToAudio(audio))
    }

    // --- Aide ---
    fun onCreateHelpThreadClick(documentId: String, chapterId: String?) {
        sendEvent(ExamPrepUiEvent.ShowCreateHelpThread(documentId, chapterId))
    }

    fun createHelpThread(documentId: String, chapterId: String?, question: String) {
        viewModelScope.launch {
            val result = createHelpThreadUseCase.execute(ExamPrepConsolidatedUseCases.CreateHelpThreadParams(documentId, chapterId, question))
            when (result) {
                is Result.Success -> {
                    sendEvent(ExamPrepUiEvent.ShowSuccess("Demande d'aide envoyée"))
                    sendEvent(ExamPrepUiEvent.NavigateToHelp(result.value))
                }
                is Result.Failure -> sendEvent(ExamPrepUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun onHelpThreadClick(thread: HelpThread) {
        sendEvent(ExamPrepUiEvent.NavigateToHelp(thread))
    }

    // ═══════════════════════════════════════════════════════════════
    // REFRESH
    // ═══════════════════════════════════════════════════════════════

    fun refresh() {
        loadTab(_selectedTab.value)
    }
}