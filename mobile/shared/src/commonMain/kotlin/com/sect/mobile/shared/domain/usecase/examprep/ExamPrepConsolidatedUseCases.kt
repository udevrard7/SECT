package com.sect.mobile.shared.domain.usecase.examprep

import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.examprep.*
import com.sect.mobile.shared.domain.repository.ExamPrepRepository

/**
 * SECT Domain — ExamPrep Consolidated UseCases
 *
 * Remplace les 11 UseCases individuels par des UseCases par onglet.
 * Chaque onglet charge ses données en une fois (dashboard agrégé).
 */

// ═══════════════════════════════════════════════════════════════
// ONGLET 1 : AUJOURD'HUI (SRS + Sessions + Lacunes)
// ═══════════════════════════════════════════════════════════════

data class AujourdhuiParams(
    val forceRefresh: Boolean = false,
)

class GetAujourdhuiDashboardUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<AujourdhuiParams, AujourdhuiDashboard>() {
    override suspend fun execute(params: AujourdhuiParams): Result<AujourdhuiDashboard> = safeExecute {
        repository.getAujourdhuiDashboard()
    }
}

/** Démarre une session de révision SRS */
class StartReviewSessionUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<StartReviewParams, ReviewSession>() {
    override suspend fun execute(params: StartReviewParams): Result<ReviewSession> = safeExecute {
        repository.startReviewSession(params.limit, params.documentIds)
    }
}

data class StartReviewParams(
    val limit: Int = 20,
    val documentIds: List<String> = emptyList(),
)

/** Soumet une réponse de révision (calcul SM-2) */
class SubmitReviewAnswerUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<SubmitReviewParams, ReviewAnswerResult>() {
    override suspend fun execute(params: SubmitReviewParams): Result<ReviewAnswerResult> = safeExecute {
        repository.submitReviewAnswer(params.reviewItemId, params.quality, params.responseTimeMs)
    }
}

data class SubmitReviewParams(
    val reviewItemId: String,
    val quality: Int, // 0-5 SM-2
    val responseTimeMs: Long,
)

// ═══════════════════════════════════════════════════════════════
// ONGLET 2 : COURS (Documents + Lecteur + Flashcards)
// ═══════════════════════════════════════════════════════════════

data class CoursParams(
    val search: String? = null,
    val uniteEnseignementId: String? = null,
    val page: Int = 1,
    val limit: Int = 20,
)

class GetCoursDashboardUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<CoursParams, CoursDashboard>() {
    override suspend fun execute(params: CoursParams): Result<CoursDashboard> = safeExecute {
        repository.getCoursDashboard(params.search, params.uniteEnseignementId, params.page, params.limit)
    }
}

/** Génère flashcards depuis un document (surlignage → IA) */
class GenerateFlashcardsUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<GenerateFlashcardsParams, List<Flashcard>>() {
    override suspend fun execute(params: GenerateFlashcardsParams): Result<List<Flashcard>> = safeExecute {
        repository.generateFlashcards(params.documentId, params.highlightedText, params.context)
    }
}

data class GenerateFlashcardsParams(
    val documentId: String,
    val highlightedText: String,
    val context: String?, // chapitre, UE, etc.
)

/** Liste flashcards d'un document */
class GetFlashcardsUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<String, List<Flashcard>>() {
    override suspend fun execute(params: String): Result<List<Flashcard>> = safeExecute {
        repository.getFlashcards(params)
    }
}

// ═══════════════════════════════════════════════════════════════
// ONGLET 3 : PROGRESSION (Stats + Graphiques + Heatmap)
// ═══════════════════════════════════════════════════════════════

data class ProgressionParams(
    val period: String = "30d", // 7d, 30d, 90d, all
)

class GetProgressionDashboardUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<ProgressionParams, ProgressionDashboard>() {
    override suspend fun execute(params: ProgressionParams): Result<ProgressionDashboard> = safeExecute {
        repository.getProgressionDashboard(params.period)
    }
}

/** Exporte progression en PDF */
class ExportProgressionPdfUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<String, String>() { // returns local file path
    override suspend fun execute(params: String): Result<String> = safeExecute {
        repository.exportProgressionPdf(params)
    }
}

// ═══════════════════════════════════════════════════════════════
// ONGLET 4 : OUTILS (Pratique + Q&A + Planning + Audio + Aide)
// ═══════════════════════════════════════════════════════════════

// --- PRATIQUE ---
data class PratiqueParams(
    val documentId: String?,
    val questionCount: Int = 10,
    val types: List<String> = emptyList(), // QCU, QCM, QRC, CODE
    val difficulte: String? = null,
)

class StartPracticeSessionUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<PratiqueParams, PracticeSession>() {
    override suspend fun execute(params: PratiqueParams): Result<PracticeSession> = safeExecute {
        repository.startPracticeSession(params.documentId, params.questionCount, params.types, params.difficulte)
    }
}

class SubmitPracticeAnswerUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<SubmitPracticeParams, PracticeAnswerResult>() {
    override suspend fun execute(params: SubmitPracticeParams): Result<PracticeAnswerResult> = safeExecute {
        repository.submitPracticeAnswer(params.sessionId, params.questionId, params.answer, params.responseTimeMs)
    }
}

data class SubmitPracticeParams(
    val sessionId: String,
    val questionId: String,
    val answer: String,
    val responseTimeMs: Long,
)

// --- Q&A IA (RAG) ---
data class AskQuestionParams(
    val question: String,
    val documentIds: List<String> = emptyList(), // empty = all user docs
    val mode: String = "RAG", // RAG, DIRECT, HYBRID
)

class AskQuestionUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<AskQuestionParams, QaResponse>() {
    override suspend fun execute(params: AskQuestionParams): Result<QaResponse> = safeExecute {
        repository.askQuestion(params.question, params.documentIds, params.mode)
    }
}

// --- PLANNING ---
data class CreateStudySessionParams(
    val titre: String,
    val typeSeance: String, // LECTURE, EXERCICES, REVISION
    val dateDebut: String,
    val dateFin: String,
    val documentIds: List<String> = emptyList(),
    val notes: String?,
)

class CreateStudySessionUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<CreateStudySessionParams, StudySession>() {
    override suspend fun execute(params: CreateStudySessionParams): Result<StudySession> = safeExecute {
        repository.createStudySession(params.titre, params.typeSeance, params.dateDebut, params.dateFin, params.documentIds, params.notes)
    }
}

class GetStudySessionsUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<NoParams, List<StudySession>>() {
    override suspend fun execute(params: NoParams): Result<List<StudySession>> = safeExecute {
        repository.getStudySessions()
    }
}

// --- AUDIO (TTS Podcasts) ---
data class GenerateAudioParams(
    val documentId: String,
    val voice: String = "default", // voice ID
    val speed: Float = 1.0f,
    val includeChapterTitles: Boolean = true,
)

class GenerateAudioUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<GenerateAudioParams, DocumentAudio>() {
    override suspend fun execute(params: GenerateAudioParams): Result<DocumentAudio> = safeExecute {
        repository.generateAudio(params.documentId, params.voice, params.speed, params.includeChapterTitles)
    }
}

class GetAudioListUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<NoParams, List<DocumentAudio>>() {
    override suspend fun execute(params: NoParams): Result<List<DocumentAudio>> = safeExecute {
        repository.getAudioList()
    }
}

// --- AIDE (Help Threads) ---
data class CreateHelpThreadParams(
    val documentId: String,
    val chapterId: String?,
    val question: String,
)

class CreateHelpThreadUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<CreateHelpThreadParams, HelpThread>() {
    override suspend fun execute(params: CreateHelpThreadParams): Result<HelpThread> = safeExecute {
        repository.createHelpThread(params.documentId, params.chapterId, params.question)
    }
}

class GetHelpThreadsUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<String, List<HelpThread>>() { // documentId
    override suspend fun execute(params: String): Result<List<HelpThread>> = safeExecute {
        repository.getHelpThreads(params)
    }
}
// ════════════════════════════════════════════════════════════════
// OUTILS DASHBOARD (Agrégé)
// ═══════════════════════════════════════════════════════════════

class GetOutilsDashboardUseCase @Inject constructor(
    private val repository: ExamPrepRepository,
) : UseCase<NoParams, OutilsDashboard>() {
    override suspend fun execute(params: NoParams): Result<OutilsDashboard> = safeExecute {
        repository.getOutilsDashboard()
    }
}
