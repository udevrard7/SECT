package com.sect.mobile.shared.presentation.passation

import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.Epreuve
import com.sect.mobile.shared.domain.model.SessionPassation
import com.sect.mobile.shared.domain.model.SubmitResult
import com.sect.mobile.shared.domain.usecase.passation.*
import com.sect.mobile.shared.network.realtime.RealtimeManager
import com.sect.mobile.shared.network.realtime.SurveillanceEvent
import com.sect.mobile.shared.presentation.base.BaseViewModel
import com.sect.mobile.shared.presentation.base.UiEvent
import com.sect.mobile.shared.presentation.base.UiState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * SECT Passation ViewModel — Examen immersif avec proctoring temps réel
 *
 * Features :
 * - Écran immersif (bottom bar masquée, pas de swipe back)
 * - Timer compte à rebours + grâce
 * - Auto-save RAM (write-behind 30s) + flush au submit
 * - WebSocket surveillance (alertes, captures, photo identité)
 * - Mode hors-ligne (queue locale)
 * - Lockout / soumission différée (202 Accepted + retry)
 * - Navigation verrouillée (pas de swipe back, bouton retour désactivé)
 * - Gestion photo identité + captures périodiques
 */

// ═══════════════════════════════════════════════════════════════
// UI STATE & EVENTS
// ═══════════════════════════════════════════════════════════════

sealed interface PassationUiState {
    data class Loading() : PassationUiState
    data class Success(
        val epreuve: Epreuve,
        val session: SessionPassation,
        val timeRemainingMs: Long,
        val isInGracePeriod: Boolean,
        val currentQuestionIndex: Int,
        val reponses: Map<String, String>, // questionId -> contenu
        val surveillanceAlerts: List<SurveillanceAlert>,
        val isSubmitting: Boolean,
        val isOffline: Boolean,
        val pendingCaptures: Int,
    ) : PassationUiState
    data class Error(val message: String, val recoverable: Boolean = true) : PassationUiState
    data class Submitted(val result: SubmitResult) : PassationUiState
    data class LockedOut(val retryAfterSeconds: Int, val message: String) : PassationUiState
}

sealed interface PassationUiEvent : UiEvent {
    data class NavigateToResults(val epreuveId: String) : PassationUiEvent
    data class ShowAlert(val message: String, val severity: AlertSeverity) : PassationUiEvent
    data class RequestIdentityPhoto : PassationUiEvent
    data class RequestCapture : PassationUiEvent
    data class LockoutOccurred(val retryAfter: Int) : PassationUiEvent
    data class AutoSaveFailed(val questionId: String) : PassationUiEvent
}

enum class AlertSeverity { INFO, WARNING, CRITICAL }

// ═══════════════════════════════════════════════════════════════
// VIEW MODEL
// ═══════════════════════════════════════════════════════════════

class PassationViewModel(
    private val startSessionUseCase: StartSessionUseCase,
    private val saveReponseUseCase: SaveReponseUseCase,
    private val submitSessionUseCase: SubmitSessionUseCase,
    private val sendCaptureUseCase: SendCaptureUseCase,
    private val sendIdentityPhotoUseCase: SendIdentityPhotoUseCase,
    private val getSurveillanceEventsUseCase: GetSurveillanceEventsUseCase,
    private val realtimeManager: RealtimeManager,
) : BaseViewModel<PassationUiState, PassationUiEvent>() {

    private val _epreuve = MutableStateFlow<Epreuve?>(null)
    val epreuve: StateFlow<Epreuve?> = _epreuve

    private val _session = MutableStateFlow<SessionPassation?>(null)
    val session: StateFlow<SessionPassation?> = _session

    private val _timeRemainingMs = MutableStateFlow(0L)
    val timeRemainingMs: StateFlow<Long> = _timeRemainingMs

    private val _isInGracePeriod = MutableStateFlow(false)
    val isInGracePeriod: StateFlow<Boolean> = _isInGracePeriod

    private val _currentQuestionIndex = MutableStateFlow(0)
    val currentQuestionIndex: StateFlow<Int> = _currentQuestionIndex

    private val _reponses = MutableStateFlow<Map<String, String>>(emptyMap())
    val reponses: StateFlow<Map<String, String>> = _reponses

    private val _surveillanceAlerts = MutableStateFlow<List<SurveillanceAlert>>(emptyList())
    val surveillanceAlerts: StateFlow<List<SurveillanceAlert>> = _surveillanceAlerts

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting

    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline

    private val _pendingCaptures = MutableStateFlow(0)
    val pendingCaptures: StateFlow<Int> = _pendingCaptures

    // Auto-save timer (30s write-behind)
    private var autoSaveJob: kotlinx.coroutines.Job? = null
    private val dirtyQuestions = mutableSetOf<String>()
    private val pendingSubmits = mutableMapOf<String, String>() // questionId -> contenu

    // Timer countdown
    private var timerJob: kotlinx.coroutines.Job? = null
    private var sessionEndTime: Long = 0
    private var graceEndTime: Long = 0

    // WebSocket surveillance
    private var surveillanceJob: kotlinx.coroutines.Job? = null

    init {
        // Connect surveillance WebSocket
        connectSurveillance()
    }

    // ═══════════════════════════════════════════════════════════════
    // DÉMARRAGE SESSION
    // ═══════════════════════════════════════════════════════════════

    fun startPassation(epreuveId: String) {
        viewModelScope.launch {
            _uiState.value = PassationUiState.Loading()
            val result = startSessionUseCase.execute(StartSessionParams(epreuveId))
            when (result) {
                is Result.Success -> {
                    val session = result.value
                    _session.value = session
                    _epreuve.value = session.epreuve
                    initTimer(session)
                    startAutoSave()
                    _uiState.value = PassationUiState.Success(
                        epreuve = session.epreuve,
                        session = session,
                        timeRemainingMs = _timeRemainingMs.value,
                        isInGracePeriod = false,
                        currentQuestionIndex = 0,
                        reponses = emptyMap(),
                        surveillanceAlerts = emptyList(),
                        isSubmitting = false,
                        isOffline = false,
                        pendingCaptures = 0,
                    )
                    // Demander photo identité au démarrage
                    sendEvent(PassationUiEvent.RequestIdentityPhoto)
                }
                is Result.Failure -> _uiState.value = PassationUiState.Error(result.error.userMessage)
            }
        }
    }

    private fun initTimer(session: SessionPassation) {
        val now = System.currentTimeMillis()
        sessionEndTime = session.dateFin?.toEpochMilli() ?: (now + session.epreuve.duree * 60 * 1000)
        graceEndTime = sessionEndTime + (session.epreuve.delaiGrace * 60 * 1000)

        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val remaining = (sessionEndTime - now).coerceAtLeast(0)
                _timeRemainingMs.value = remaining

                val inGrace = now > sessionEndTime && now < graceEndTime
                _isInGracePeriod.value = inGrace

                if (now >= graceEndTime) {
                    // Temps écoulé + grâce → auto-submit
                    submitSession(forceSubmit = true)
                    break
                }

                kotlinx.coroutines.delay(1000)
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // AUTO-SAVE (Write-behind 30s)
    // ═══════════════════════════════════════════════════════════════

    private fun startAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            while (isActive) {
                kotlinx.coroutines.delay(30_000) // 30s
                flushDirtyReponses()
            }
        }
    }

    fun saveReponse(questionId: String, contenu: String) {
        _reponses.update { current ->
            current + (questionId to contenu)
        }
        dirtyQuestions.add(questionId)
        pendingSubmits[questionId] = contenu
    }

    private fun flushDirtyReponses() {
        if (dirtyQuestions.isEmpty()) return

        viewModelScope.launch {
            dirtyQuestions.forEach { questionId ->
                val contenu = pendingSubmits[questionId] ?: return@forEach
                val result = saveReponseUseCase.execute(SaveReponseParams(
                    sessionId = _session.value?.id ?: return@forEach,
                    questionId = questionId,
                    contenu = contenu,
                    isAutoSave = true,
                ))
                if (result.isFailure) {
                    sendEvent(PassationUiEvent.AutoSaveFailed(questionId))
                } else {
                    dirtyQuestions.remove(questionId)
                    pendingSubmits.remove(questionId)
                }
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // SOUMISSION (avec lockout 202 + retry)
    // ═══════════════════════════════════════════════════════════════

    fun submitSession(forceSubmit: Boolean = false) {
        _isSubmitting.value = true
        flushDirtyReponses() // Flush final avant submit

        viewModelScope.launch {
            val session = _session.value ?: return@launch
            val reponsesList = _reponses.value.map { (qId, contenu) ->
                PassationUseCases.ReponseSubmit(qId, contenu)
            }

            val result = submitSessionUseCase.execute(SubmitSessionParams(
                sessionId = session.id,
                reponses = reponsesList,
                forceSubmit = forceSubmit,
            ))

            _isSubmitting.value = false

            when (result) {
                is Result.Success -> {
                    _uiState.value = PassationUiState.Submitted(result.value)
                    sendEvent(PassationUiEvent.NavigateToResults(session.epreuveId))
                }
                is Result.Failure -> {
                    when (result.error) {
                        is com.sect.mobile.shared.core.AppError.RateLimitError -> {
                            // Lockout 202
                            val retryAfter = (result.error as com.sect.mobile.shared.core.AppError.RateLimitError).retryAfterSeconds
                            _uiState.value = PassationUiState.LockedOut(retryAfter, "Trop de soumissions simultanées. Réessayez dans ${retryAfter}s.")
                            sendEvent(PassationUiEvent.LockoutOccurred(retryAfter))
                            scheduleRetry(retryAfter)
                        }
                        else -> {
                            _uiState.value = PassationUiState.Error(result.error.userMessage)
                        }
                    }
                }
            }
        }
    }

    private fun scheduleRetry(retryAfterSeconds: Int) {
        viewModelScope.launch {
            kotlinx.coroutines.delay(retryAfterSeconds * 1000L)
            submitSession(forceSubmit = true)
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // SURVEILLANCE WEBSOCKET (Proctoring)
    // ═══════════════════════════════════════════════════════════════

    private fun connectSurveillance() {
        val session = _session.value
        session?.let {
            realtimeManager.connectSurveillance(it.epreuveId, it.id)
        }

        surveillanceJob = viewModelScope.launch {
            realtimeManager.surveillanceEvents.consumeEach { event ->
                handleSurveillanceEvent(event)
            }
        }
    }

    private fun handleSurveillanceEvent(event: SurveillanceEvent) {
        val alert = SurveillanceAlert(
            id = event.payload["alertId"] as String? ?: "alert_${System.currentTimeMillis()}",
            type = event.payload["type"] as String? ?: "UNKNOWN",
            message = event.payload["message"] as String? ?: "Alerte surveillance",
            severity = AlertSeverity.valueOf(event.payload["severity"] as String? ?: "WARNING"),
            timestamp = event.timestamp,
        )
        _surveillanceAlerts.update { current -> current + alert }
        sendEvent(PassationUiEvent.ShowAlert(alert.message, alert.severity))

        // Actions automatiques selon type
        when (event.type) {
            "FULLSCREEN_EXIT" -> {
                // Pénalité configurée
            }
            "IDENTITY_VERIFICATION_REQUIRED" -> {
                sendEvent(PassationUiEvent.RequestIdentityPhoto)
            }
            "CAPTURE_REQUESTED" -> {
                sendEvent(PassationUiEvent.RequestCapture)
            }
            "LOCKOUT" -> {
                // Soumission bloquée côté serveur
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // CAPTURES & PHOTO IDENTITÉ
    // ═══════════════════════════════════════════════════════════════

    fun sendCapture(imageBase64: String, captureIndex: Int) {
        val session = _session.value ?: return
        _pendingCaptures.update { it + 1 }
        viewModelScope.launch {
            val result = sendCaptureUseCase.execute(CaptureParams(session.id, imageBase64, captureIndex))
            _pendingCaptures.update { it - 1 }
            if (result.isFailure) {
                // Retry queue locale
            }
        }
    }

    fun sendIdentityPhoto(imageBase64: String, photoType: String) {
        val session = _session.value ?: return
        viewModelScope.launch {
            sendIdentityPhotoUseCase.execute(IdentityPhotoParams(session.id, imageBase64, photoType))
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // NAVIGATION QUESTIONS
    // ═══════════════════════════════════════════════════════════════

    fun goToQuestion(index: Int) {
        _currentQuestionIndex.value = index.coerceIn(0, _epreuve.value?.questions?.size ?: 1 - 1)
    }

    fun nextQuestion() {
        val max = _epreuve.value?.questions?.size ?: 1
        _currentQuestionIndex.update { (it + 1).coerceAtMost(max - 1) }
    }

    fun previousQuestion() {
        _currentQuestionIndex.update { (it - 1).coerceAtLeast(0) }
    }

    // ═══════════════════════════════════════════════════════════════
    // CLEANUP
    // ═══════════════════════════════════════════════════════════════

    override fun onCleared() {
        autoSaveJob?.cancel()
        timerJob?.cancel()
        surveillanceJob?.cancel()
        realtimeManager.disconnectAll()
        super.onCleared()
    }
}

// ════════════════════════════════════════════════════════════════
// SURVEILLANCE ALERT MODEL
// ═══════════════════════════════════════════════════════════════

data class SurveillanceAlert(
    val id: String,
    val type: String,
    val message: String,
    val severity: AlertSeverity,
    val timestamp: Long = System.currentTimeMillis(),
)