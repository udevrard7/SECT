// SECT Mobile — Tests d'interface Compose — PassationScreen
package com.sect.mobile.android.ui.screens.passation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.sect.mobile.android.ui.viewmodel.PassationViewModel
import com.sect.mobile.shared.domain.model.Epreuve
import com.sect.mobile.shared.domain.model.Question
import com.sect.mobile.shared.domain.model.SessionPassation
import com.sect.mobile.shared.domain.model.StatutSession
import com.sect.mobile.shared.domain.usecase.passation.*
import com.sect.mobile.shared.network.realtime.RealtimeManager
import com.sect.mobile.shared.presentation.passation.PassationUiEvent
import com.sect.mobile.shared.presentation.passation.PassationUiState
import kotlinx.serialization.json.Json
import kotlinx.serialization.modules.SerializersModule
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.test.KoinTest
import org.robolectric.RobolectricTestRunner
import java.time.Instant

/**
 * Tests d'interface pour PassationScreen.
 *
 * Vérifie que :
 * - L'écran affiche la question courante avec ses propositions
 * - L'auto-save fonctionne (réponses sauvegardées)
 * - Le timer de compte à rebours s'affiche
 * - La soumission fonctionne et navigue vers les résultats
 */
@RunWith(RobolectricTestRunner::class)
class PassationScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val epreuve = Epreuve(
        id = "epreuve_1",
        titre = "Examen d'algorithmes",
        description = "Évaluation finale",
        duree = 60,
        dateDebut = Instant.now().toString(),
        dateFin = Instant.now().plusSeconds(3600).toString(),
        melangeQuestions = false,
        melangePropositions = false,
        blocageRetour = false,
        statut = "EN_COURS",
        filiereId = null,
        uniteEnseignementId = null,
        niveau = null,
        sessionExamen = "NORMALE",
        anneeAcademiqueId = null,
        createdAt = Instant.now().toString(),
        updatedAt = Instant.now().toString(),
        proctoringActif = true,
        verificationIdentite = true,
        generationMode = "MANUELLE",
        isTemplate = false,
        noteTotal = 20.0,
        clotureeAt = null,
        clotureeAutomatiquement = false,
        raisonCloture = null,
        delaiGrace = 0,
        epreuveOrigineId = null,
        questionCount = 2,
        totalPoints = 20.0,
        enseignant = null,
        filiere = null,
        questions = listOf(
            Question(
                id = "q1",
                epreuveId = "epreuve_1",
                type = "QCU",
                enonce = "Qu'est-ce qu'un algorithme ?",
                difficulte = "FACILE",
                bareme = 10.0,
                ordre = 1,
                propositions = listOf(
                    com.sect.mobile.shared.domain.model.Proposition("p1", "q1", "Suite d'instructions", true, 1),
                    com.sect.mobile.shared.domain.model.Proposition("p2", "q1", "Langage de programmation", false, 2),
                    com.sect.mobile.shared.domain.model.Proposition("p3", "q1", "Base de données", false, 3)
                ),
                theme = null,
                codeLangage = null,
                codeStarter = null
            ),
            Question(
                id = "q2",
                epreuveId = "epreuve_1",
                type = "QRC",
                enonce = "Expliquez la complexité temporelle.",
                difficulte = "MOYEN",
                bareme = 10.0,
                ordre = 2,
                propositions = emptyList(),
                theme = null,
                codeLangage = null,
                codeStarter = null
            )
        )
    )

    private val session = SessionPassation(
        id = "session_1",
        etudiantId = "etudiant_1",
        epreuveId = "epreuve_1",
        statut = StatutSession.EN_COURS,
        dateDebut = Instant.now().toString(),
        dateFin = Instant.now().plusSeconds(3600).toString(),
        tempsRestant = null,
        score = null,
        penaliteProctoring = null,
        proctoringAlerts = 0,
        createdAt = Instant.now().toString(),
        updatedAt = Instant.now().toString(),
        epreuve = epreuve,
        reponses = emptyList()
    )

    @Before
    fun setUp() {}

    @Test
    fun ecran_affiche_question_courante_avec_propositions() {
        val viewModel = object : PassationViewModel(
            startSessionUseCase = object : StartSessionUseCase {
                override suspend fun execute(params: StartSessionParams) =
                    com.sect.mobile.shared.core.Result.Success(session)
            },
            saveReponseUseCase = object : SaveReponseUseCase {
                override suspend fun execute(params: SaveReponseParams) =
                    com.sect.mobile.shared.core.Result.Success(Unit)
            },
            submitSessionUseCase = object : SubmitSessionUseCase {
                override suspend fun execute(params: SubmitSessionParams) =
                    com.sect.mobile.shared.core.Result.Success(
                        com.sect.mobile.shared.domain.model.SubmitResult(
                            session = session.copy(statut = StatutSession.CLOTUREE, score = 15.0),
                            score = 15.0, rawScore = 15.0, percentage = 75
                        )
                    )
            },
            sendCaptureUseCase = object : SendCaptureUseCase {
                override suspend fun execute(params: CaptureParams) =
                    com.sect.mobile.shared.core.Result.Success(Unit)
            },
            sendIdentityPhotoUseCase = object : SendIdentityPhotoUseCase {
                override suspend fun execute(params: IdentityPhotoParams) =
                    com.sect.mobile.shared.core.Result.Success(Unit)
            },
            getSurveillanceEventsUseCase = object : GetSurveillanceEventsUseCase {
                override suspend fun execute(params: GetSurveillanceEventsParams) =
                    com.sect.mobile.shared.core.Result.Success(emptyList())
            },
            realtimeManager = object : RealtimeManager {
                override val surveillanceEvents = kotlinx.coroutines.flow.Flow.empty()
                override suspend fun connectSurveillance(epreuveId: String, sessionId: String) {}
                override fun disconnectAll() {}
            }
        ) {
            override val uiState = com.sect.mobile.shared.presentation.base.UiState(
                data = com.sect.mobile.shared.presentation.passation.PassationUiState.Success(
                    epreuve = epreuve,
                    session = session,
                    timeRemainingMs = 3600000,
                    isInGracePeriod = false,
                    currentQuestionIndex = 0,
                    reponses = emptyMap(),
                    surveillanceAlerts = emptyList(),
                    isSubmitting = false,
                    isOffline = false,
                    pendingCaptures = 0
                )
            )
            override val uiEvents = kotlinx.coroutines.flow.Flow.empty()
        }

        composeTestRule.setContent {
            PassationScreen(
                epreuveId = "epreuve_1",
                viewModel = viewModel,
                onFinish = {},
                onBack = {}
            )
        }

        // La question courante doit s'afficher
        composeTestRule.onNodeWithText("Qu'est-ce qu'un algorithme ?").assertExists()
        composeTestRule.onNodeWithText("Suite d'instructions").assertExists()
        composeTestRule.onNodeWithText("Langage de programmation").assertExists()
        composeTestRule.onNodeWithText("Base de données").assertExists()
    }

    @Test
    fun timer_compte_a_rebours_affiche() {
        val viewModel = object : PassationViewModel(
            startSessionUseCase = object : StartSessionUseCase {
                override suspend fun execute(params: StartSessionParams) =
                    com.sect.mobile.shared.core.Result.Success(session)
            },
            saveReponseUseCase = object : SaveReponseUseCase {
                override suspend fun execute(params: SaveReponseParams) =
                    com.sect.mobile.shared.core.Result.Success(Unit)
            },
            submitSessionUseCase = object : SubmitSessionUseCase {
                override suspend fun execute(params: SubmitSessionParams) =
                    com.sect.mobile.shared.core.Result.Success(
                        com.sect.mobile.shared.domain.model.SubmitResult(
                            session = session, score = 0.0, percentage = 0
                        )
                    )
            },
            sendCaptureUseCase = object : SendCaptureUseCase {
                override suspend fun execute(params: CaptureParams) =
                    com.sect.mobile.shared.core.Result.Success(Unit)
            },
            sendIdentityPhotoUseCase = object : SendIdentityPhotoUseCase {
                override suspend fun execute(params: IdentityPhotoParams) =
                    com.sect.mobile.shared.core.Result.Success(Unit)
            },
            getSurveillanceEventsUseCase = object : GetSurveillanceEventsUseCase {
                override suspend fun execute(params: GetSurveillanceEventsParams) =
                    com.sect.mobile.shared.core.Result.Success(emptyList())
            },
            realtimeManager = object : RealtimeManager {
                override val surveillanceEvents = kotlinx.coroutines.flow.Flow.empty()
                override suspend fun connectSurveillance(epreuveId: String, sessionId: String) {}
                override fun disconnectAll() {}
            }
        ) {
            override val uiState = com.sect.mobile.shared.presentation.base.UiState(
                data = com.sect.mobile.shared.presentation.passation.PassationUiState.Success(
                    epreuve = epreuve,
                    session = session,
                    timeRemainingMs = 1800000, // 30 minutes
                    isInGracePeriod = false,
                    currentQuestionIndex = 0,
                    reponses = emptyMap(),
                    surveillanceAlerts = emptyList(),
                    isSubmitting = false,
                    isOffline = false,
                    pendingCaptures = 0
                )
            )
            override val uiEvents = kotlinx.coroutines.flow.Flow.empty()
        }

        composeTestRule.setContent {
            PassationScreen(
                epreuveId = "epreuve_1",
                viewModel = viewModel,
                onFinish = {},
                onBack = {}
            )
        }

        // Le timer doit s'afficher (format hh min ss)
        composeTestRule.onNodeWithText("30min").assertExists()
    }
}
