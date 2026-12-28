// SECT Mobile — PassationViewModel (passation d'épreuve, auto-save, timer)
package com.sect.mobile.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sect.mobile.shared.domain.model.Question
import com.sect.mobile.shared.domain.model.Reponse
import com.sect.mobile.shared.domain.model.SessionPassation
import com.sect.mobile.shared.domain.enum.TypeQuestion
import com.sect.mobile.shared.domain.repository.SECTRepositoryInterface
import com.sect.mobile.shared.network.api.SessionApi
import com.sect.mobile.shared.notification.PushSubscriptionManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** État de la photo d'identité pre-exam (SECT-MOBILE-PARITY-P0, verificationIdentite). */
sealed interface IdentityPhotoState {
    /** Pas encore capturée (l'épreuve exige la vérification ou l'utilisateur n'a pas encore agi). */
    data object Pending : IdentityPhotoState
    /** Upload en cours. */
    data object Uploading : IdentityPhotoState
    /** Enregistrée côté backend (R2 + IdentityPhoto). */
    data object Done : IdentityPhotoState
    /** Échec — message affichable, re-capture possible. */
    data class Failed(val message: String) : IdentityPhotoState
    /** Refusée par l'étudiant (autorisé par le web — « sera signalé »). */
    data object Skipped : IdentityPhotoState
}

/**
 * ViewModel pour la passation d'une épreuve.
 *
 * Gère :
 * - Démarrage/récupération de session
 * - Timer compte à rebours
 * - Navigation entre questions
 * - Sauvegarde des réponses (auto-save toutes les 30s)
 * - Soumission finale
 * - Proctoring (alertes, fullscreen)
 */
class PassationViewModel(
    private val repository: SECTRepositoryInterface,
    private val pushSubscriptionManager: PushSubscriptionManager,
    // SECT-MOBILE-PARITY-P0 : photo d'identité pre-exam (POST /api/sessions/identity-photo)
    private val sessionApi: SessionApi
) : ViewModel() {

    // ── État de la session ──
    private val _session = MutableStateFlow<UiState<SessionPassation>>(UiState.Loading)
    val session: StateFlow<UiState<SessionPassation>> = _session.asStateFlow()

    // ── Timer ──
    private val _remainingSeconds = MutableStateFlow(0)
    val remainingSeconds: StateFlow<Int> = _remainingSeconds.asStateFlow()

    private val _isTimeWarning = MutableStateFlow(false)
    val isTimeWarning: StateFlow<Boolean> = _isTimeWarning.asStateFlow()

    // ── Navigation questions ──
    private val _currentQuestionIndex = MutableStateFlow(0)
    val currentQuestionIndex: StateFlow<Int> = _currentQuestionIndex.asStateFlow()

    // ── Réponses locales (modifiées par l'étudiant, pas encore sauvegardées) ──
    private val _localReponses = MutableStateFlow<Map<String, String>>(emptyMap())
    val localReponses: StateFlow<Map<String, String>> = _localReponses.asStateFlow()

    // ── Auto-save ──
    private val _lastSaveTime = MutableStateFlow(0L)
    val lastSaveTime: StateFlow<Long> = _lastSaveTime.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    // ── Soumission ──
    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _submitError = MutableStateFlow<String?>(null)
    val submitError: StateFlow<String?> = _submitError.asStateFlow()

    // ── Photo d'identité pre-exam (SECT-MOBILE-PARITY-P0) ──
    private val _identityPhoto = MutableStateFlow<IdentityPhotoState>(IdentityPhotoState.Pending)
    val identityPhoto: StateFlow<IdentityPhotoState> = _identityPhoto.asStateFlow()

    /**
     * L'épreuve exige-t-elle la photo d'identité ? (miroir du web :
     * proctoringActif && verificationIdentite — passation-page.tsx:1680.)
     * Peut n'être évalué qu'une fois la session chargée (epreuve embarquée).
     */
    fun identityPhotoRequired(): Boolean {
        val epreuve = (_session.value as? UiState.Success)?.data?.epreuve ?: return false
        return epreuve.proctoringActif && epreuve.verificationIdentite
    }

    /**
     * Upload la photo capturée (JPEG). L'épreuve est déjà démarrée côté backend
     * au moment de la capture → sessionId transmis pour lier la photo.
     */
    fun uploadIdentityPhoto(jpegBytes: ByteArray) {
        val session = (_session.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _identityPhoto.value = IdentityPhotoState.Uploading
            try {
                // Data URL JPEG — le backend strip le préfixe « data:image/jpeg;base64, »
                // s'il est présent et accepte le base64 brut sinon.
                val dataUrl = "data:image/jpeg;base64," +
                    android.util.Base64.encodeToString(jpegBytes, android.util.Base64.NO_WRAP)
                sessionApi.uploadIdentityPhoto(
                    epreuveId = session.epreuveId,
                    sessionId = session.id,
                    photoType = "pre-exam",
                    imageDataUrl = dataUrl,
                )
                _identityPhoto.value = IdentityPhotoState.Done
            } catch (e: Exception) {
                _identityPhoto.value = IdentityPhotoState.Failed(
                    e.message ?: "Impossible d'envoyer la photo — réessayez"
                )
            }
        }
    }

    /** Refus (autorisé, miroir du web : « Vous n'avez pas fourni de photo… signalé »). */
    fun skipIdentityPhoto() {
        _identityPhoto.value = IdentityPhotoState.Skipped
    }

    /** Re-capture après un échec. */
    fun resetIdentityPhoto() {
        _identityPhoto.value = IdentityPhotoState.Pending
    }

    private var timerJob: Job? = null
    private var autoSaveJob: Job? = null

    /**
     * Démarrer ou récupérer une session de passation.
     */
    fun startSession(epreuveId: String) {
        viewModelScope.launch {
            _session.value = UiState.Loading
            try {
                val session = repository.startSession(epreuveId)
                _session.value = UiState.Success(session)

                // SECT-MOBILE-TOPIC-PUSH-1 : s'abonner aux notifications de cette épreuve
                // (rappels + résultats) pour recevoir les push en temps réel
                pushSubscriptionManager.subscribeToEpreuve(epreuveId)

                // Démarrer le timer
                val durationSeconds = (session.epreuve?.duree ?: 0) * 60
                _remainingSeconds.value = durationSeconds
                startTimer()

                // Charger les réponses existantes (reprise de session)
                session.reponses?.forEach { reponse ->
                    reponse.contenu?.let { contenu ->
                        _localReponses.value = _localReponses.value + (reponse.questionId to contenu)
                    }
                }

                // Démarrer l'auto-save
                startAutoSave(session.id)
            } catch (e: Exception) {
                _session.value = UiState.Error(e.message ?: "Erreur lors du démarrage")
            }
        }
    }

    /**
     * Timer compte à rebours.
     */
    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive && _remainingSeconds.value > 0) {
                delay(1000)
                _remainingSeconds.value -= 1

                // Alerte quand il reste moins de 5 minutes
                _isTimeWarning.value = _remainingSeconds.value in 1..300
            }
            // Temps écoulé — auto-submit
            if (_remainingSeconds.value <= 0) {
                submitSession()
            }
        }
    }

    /**
     * Auto-save : sauvegarde les réponses toutes les 30 secondes.
     */
    private fun startAutoSave(sessionId: String) {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            while (isActive) {
                delay(30_000) // 30 secondes
                saveAllReponses(sessionId)
            }
        }
    }

    /**
     * Sauvegarder la réponse à une question (locale + API).
     */
    fun onReponseChanged(questionId: String, contenu: String) {
        _localReponses.value = _localReponses.value + (questionId to contenu)

        // Sauvegarde immédiate sur l'API (debounced côté UI)
        val sessionId = (_session.value as? UiState.Success)?.data?.id ?: return
        viewModelScope.launch {
            try {
                repository.saveReponse(sessionId, questionId, contenu)
                _lastSaveTime.value = System.currentTimeMillis()
            } catch (_: Exception) {
                // L'auto-save retry à la prochaine itération
            }
        }
    }

    /**
     * Sauvegarder toutes les réponses en attente.
     */
    private suspend fun saveAllReponses(sessionId: String) {
        _isSaving.value = true
        try {
            for ((questionId, contenu) in _localReponses.value) {
                try {
                    repository.saveReponse(sessionId, questionId, contenu)
                } catch (_: Exception) { continue }
            }
            _lastSaveTime.value = System.currentTimeMillis()
        } finally {
            _isSaving.value = false
        }
    }

    /**
     * Naviguer à la question suivante.
     */
    fun nextQuestion(totalQuestions: Int) {
        if (_currentQuestionIndex.value < totalQuestions - 1) {
            _currentQuestionIndex.value += 1
        }
    }

    /**
     * Naviguer à la question précédente.
     */
    fun previousQuestion() {
        if (_currentQuestionIndex.value > 0) {
            _currentQuestionIndex.value -= 1
        }
    }

    /**
     * Naviguer à une question spécifique.
     */
    fun goToQuestion(index: Int) {
        _currentQuestionIndex.value = index
    }

    /**
     * Soumettre la session (fin de l'épreuve).
     */
    fun submitSession() {
        val sessionId = (_session.value as? UiState.Success)?.data?.id ?: return

        viewModelScope.launch {
            _isSubmitting.value = true
            _submitError.value = null

            // Sauvegarder toutes les réponses d'abord
            saveAllReponses(sessionId)

            try {
                val reponses = _localReponses.value.map { (questionId, contenu) ->
                    mapOf("questionId" to questionId, "contenu" to contenu)
                }
                // FIX-API-2 : submitSession retourne maintenant un SubmitResult (et non
                // un SessionPassation). On récupère la session mise à jour renvoyée par
                // le backend (statut=SOUMISE ou CORRIGEE + score si auto-graded), avec
                // un fallback local si le backend ne renvoie pas la session.
                val result = repository.submitSession(sessionId, reponses)
                val currentSession = (_session.value as UiState.Success).data
                val updatedSession = result.session ?: currentSession.copy(
                    statut = com.sect.mobile.shared.domain.enum.StatutSession.SOUMISE
                )
                _session.value = UiState.Success(updatedSession)
            } catch (e: Exception) {
                _submitError.value = e.message ?: "Erreur lors de la soumission"
            } finally {
                _isSubmitting.value = false
                timerJob?.cancel()
                autoSaveJob?.cancel()
            }
        }
    }

    /**
     * Formater le temps restant en MM:SS.
     */
    fun formatTime(seconds: Int): String {
        val min = seconds / 60
        val sec = seconds % 60
        return "%02d:%02d".format(min, sec)
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        autoSaveJob?.cancel()
    }
}
