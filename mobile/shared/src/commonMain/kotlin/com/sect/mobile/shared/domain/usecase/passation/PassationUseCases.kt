package com.sect.mobile.shared.domain.usecase.passation

import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.SessionPassation
import com.sect.mobile.shared.domain.model.SubmitResult
import com.sect.mobile.shared.domain.repository.SECTRepositoryInterface

/**
 * SECT Domain — Passation UseCases
 *
 * Gestion complète d'une session d'examen :
 * - Démarrage (création ou reprise)
 * - Sauvegarde réponses (auto-save local + flush serveur)
 * - Soumission finale (avec lockout/retry 202)
 * - Surveillance temps réel (WebSocket proctoring)
 * - Captures d'écran, photo identité
 */

// ═══════════════════════════════════════════════════════════════
// PARAMS
// ═══════════════════════════════════════════════════════════════

data class StartSessionParams(
    val epreuveId: String,
)

data class SaveReponseParams(
    val sessionId: String,
    val questionId: String,
    val contenu: String,
    val isAutoSave: Boolean = true, // true = local only, false = flush serveur
)

data class SubmitSessionParams(
    val sessionId: String,
    val reponses: List<ReponseSubmit>,
    val forceSubmit: Boolean = false, // bypass lockout si true
)

data class ReponseSubmit(
    val questionId: String,
    val contenu: String,
)

data class CaptureParams(
    val sessionId: String,
    val imageBase64: String,
    val captureIndex: Int,
)

data class IdentityPhotoParams(
    val sessionId: String,
    val imageBase64: String,
    val photoType: String, // DEBUT, FIN, VERIFICATION
)

// ═══════════════════════════════════════════════════════════════
// USE CASES
// ═══════════════════════════════════════════════════════════════

/** Démarre ou reprend une session de passation */
class StartSessionUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<StartSessionParams, SessionPassation>() {
    override suspend fun execute(params: StartSessionParams): Result<SessionPassation> = safeExecute {
        repository.startSession(params.epreuveId)
    }
}

/** Sauvegarde une réponse (auto-save local ou flush serveur) */
class SaveReponseUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<SaveReponseParams, Unit>() {
    override suspend fun execute(params: SaveReponseParams): Result<Unit> = safeExecute {
        repository.saveReponse(params.sessionId, params.questionId, params.contenu)
    }
}

/** Soumet la session (avec gestion lockout 202 + retry) */
class SubmitSessionUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<SubmitSessionParams, SubmitResult>() {
    override suspend fun execute(params: SubmitSessionParams): Result<SubmitResult> = safeExecute {
        repository.submitSession(params.sessionId, params.reponses.map { it.toJson() })
    }
}

/** Récupère les événements de surveillance (WebSocket) */
class GetSurveillanceEventsUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<NoParams, kotlin.Unit>() {
    override suspend fun execute(params: NoParams): Result<kotlin.Unit> = safeExecute {
        // Les événements sont push via WebSocket, pas de REST
        Unit
    }
}

/** Envoie une capture d'écran (proctoring) */
class SendCaptureUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<CaptureParams, Unit>() {
    override suspend fun execute(params: CaptureParams): Result<Unit> = safeExecute {
        repository.sendCapture(params.sessionId, params.imageBase64, params.captureIndex)
    }
}

/** Envoie photo d'identité */
class SendIdentityPhotoUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<IdentityPhotoParams, Unit>() {
    override suspend fun execute(params: IdentityPhotoParams): Result<Unit> = safeExecute {
        repository.sendIdentityPhoto(params.sessionId, params.imageBase64, params.photoType)
    }
}

/** Récupère la session courante (pour reprise) */
class GetCurrentSessionUseCase @Inject constructor(
    private val repository: SECTRepositoryInterface,
) : UseCase<String, SessionPassation?>() {
    override suspend fun execute(params: String): Result<SessionPassation?> = safeExecute {
        repository.getSession(params)
    }
}