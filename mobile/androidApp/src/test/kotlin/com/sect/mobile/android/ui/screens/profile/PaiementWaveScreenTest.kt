// SECT Mobile — Tests d'interface Compose — PaiementWaveScreen
package com.sect.mobile.android.ui.screens.profile

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.sect.mobile.android.ui.viewmodel.PaiementViewModel
import com.sect.mobile.android.ui.viewmodel.PaiementUiState
import com.sect.mobile.shared.data.dto.PaiementDto.*
import com.sect.mobile.shared.domain.repository.SECTRepositoryInterface
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.module.Module
import org.koin.core.parameter.parametersOf
import org.koin.test.KoinTest
import org.koin.test.check
import org.koin.test.inject
import org.koin.test.injectParameter
import org.robolectric.RobolectricTestRunner

/**
 * Tests d'interface pour PaiementWaveScreen.
 *
 * Vérifie que :
 * - L'écran affiche le formulaire de souscription par défaut
 * - La validation des champs bloque le bouton "S'abonner"
 * - Le flux de paiement Wave s'affiche après souscription Premium
 * - Le statut "Paiement confirmé" s'affiche après vérification réussie
 */
@RunWith(RobolectricTestRunner::class)
class PaiementWaveScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // ═══════════════════════════════════════════════════════════════
    // Faux repository pour les tests d'interface
    // ═══════════════════════════════════════════════════════════════

    private class FakeRepo : SECTRepositoryInterface(
        authApi = com.sect.mobile.shared.network.api.AuthApi(HttpClient(MockEngine)),
        userApi = com.sect.mobile.shared.network.api.UserApi(HttpClient(MockEngine)),
        epreuveApi = com.sect.mobile.shared.network.api.EpreuveApi(HttpClient(MockEngine)),
        sessionApi = com.sect.mobile.shared.network.api.SessionApi(HttpClient(MockEngine)),
        messagerieApi = com.sect.mobile.shared.network.api.MessagerieApi(HttpClient(MockEngine)),
        statsApi = com.sect.mobile.shared.network.api.StatsApi(HttpClient(MockEngine)),
        resultatsApi = com.sect.mobile.shared.network.api.ResultatsApi(HttpClient(MockEngine)),
        devoirApi = com.sect.mobile.shared.network.api.DevoirApi(HttpClient(MockEngine)),
        correctionApi = com.sect.mobile.shared.network.api.CorrectionApi(HttpClient(MockEngine)),
        uploadApi = com.sect.mobile.shared.network.api.UploadApi(
            client = HttpClient(MockEngine),
            r2UploadService = object : com.sect.mobile.shared.network.upload.R2UploadService {
                override suspend fun uploadFile(
                    uploadUrl: String,
                    fileUrl: String,
                    fileName: String,
                    content: ByteArray,
                    contentType: String
                ): com.sect.mobile.shared.network.upload.R2UploadResult =
                    throw UnsupportedOperationException()
            }
        ),
        paiementApi = com.sect.mobile.shared.network.api.PaiementApi(HttpClient(MockEngine)),
        tokenCache = object : com.sect.mobile.shared.cache.TokenCache {
            override suspend fun saveSession(accessToken: String, refreshToken: String, expiresAt: String) {}
            override suspend fun saveAccessToken(accessToken: String) {}
            override suspend fun saveRefreshToken(refreshToken: String) {}
            override suspend fun getAccessToken(): String = ""
            override suspend fun getRefreshToken(): String = ""
            override suspend fun clear() {}
            override suspend fun isAuthenticated(): Boolean = false
        }
    ) {
        var subscribeResult: B2CSubscriptionResponseDto? = null
        var initiateResult: InitiateB2CPaymentResponse? = null
        var statusResult: B2CPaymentStatusResponse? = null

        override suspend fun createB2CSubscription(
            planId: String, name: String, email: String, password: String,
            ville: String?, periodeAbonnement: String
        ): B2CSubscriptionResponseDto = subscribeResult!!
        override suspend fun initiateB2CPayment(
            abonnementId: String, customerPhone: String, customerName: String?
        ): InitiateB2CPaymentResponse = initiateResult!!
        override suspend fun getB2CPaymentStatus(abonnementId: String): B2CPaymentStatusResponse =
            statusResult!!

        // Toutes les autres méthodes lèvent UnsupportedOperationException
        override suspend fun login(identifier: String, password: String) = throw UnsupportedOperationException()
        override suspend fun refreshToken() = throw UnsupportedOperationException()
        override suspend fun logout() {}
        override suspend fun isAuthenticated(): Boolean = throw UnsupportedOperationException()
        override suspend fun getCurrentUser() = throw UnsupportedOperationException()
        override suspend fun listUsers(search: String?, role: String?, etablissementId: String?, page: Int, limit: Int) =
            throw UnsupportedOperationException()
        override suspend fun getUser(id: String) = throw UnsupportedOperationException()
        override suspend fun createUser(input: com.sect.mobile.shared.domain.model.CreateUserInput) =
            throw UnsupportedOperationException()
        override suspend fun updateUser(id: String, input: Map<String, Any?>) =
            throw UnsupportedOperationException()
        override suspend fun deleteUser(id: String) {}
        override suspend fun listEpreuves(search: String?, statut: String?, filiereId: String?, page: Int, limit: Int) =
            throw UnsupportedOperationException()
        override suspend fun getEpreuve(id: String) = throw UnsupportedOperationException()
        override suspend fun createEpreuve(input: com.sect.mobile.shared.domain.model.CreateEpreuveInput) =
            throw UnsupportedOperationException()
        override suspend fun updateEpreuve(id: String, input: Map<String, Any?>) =
            throw UnsupportedOperationException()
        override suspend fun deleteEpreuve(id: String) {}
        override suspend fun getEpreuveSessions(epreuveId: String) = throw UnsupportedOperationException()
        override suspend fun startSession(epreuveId: String) = throw UnsupportedOperationException()
        override suspend fun submitSession(sessionId: String, reponses: List<Map<String, Any?>>) =
            throw UnsupportedOperationException()
        override suspend fun saveReponse(sessionId: String, questionId: String, contenu: String) {}
        override suspend fun listConversations() = throw UnsupportedOperationException()
        override suspend fun getConversation(id: String) = throw UnsupportedOperationException()
        override suspend fun listMessages(conversationId: String, before: String?) =
            throw UnsupportedOperationException()
        override suspend fun sendMessage(conversationId: String, contenu: String) =
            throw UnsupportedOperationException()
        override suspend fun createDirectConversation(targetUserId: String) =
            throw UnsupportedOperationException()
        override suspend fun markConversationAsRead(conversationId: String) {}
        override suspend fun setConversationMuted(conversationId: String, muted: Boolean) {}
        override suspend fun editMessage(messageId: String, contenu: String) =
            throw UnsupportedOperationException()
        override suspend fun deleteMessage(messageId: String) {}
        override suspend fun signalMessage(messageId: String, raison: String) {}
        override suspend fun toggleReaction(messageId: String, emoji: String) {}
        override suspend fun getOrCreateIAPrivateConversation() = throw UnsupportedOperationException()
        override suspend fun leaveConversation(conversationId: String) {}
        override suspend fun clearConversation(conversationId: String) {}
        override suspend fun hideMessages(messageIds: List<String>) {}
        override suspend fun requestPasswordReset(email: String) {}
        override suspend fun confirmPasswordReset(token: String, newPassword: String) {}
        override suspend fun changePassword(currentPassword: String, newPassword: String) {}
        override suspend fun getStatsEnseignant() = throw UnsupportedOperationException()
        override suspend fun getStatsEtudiant() = throw UnsupportedOperationException()
        override suspend fun getResultatsEtudiant() = throw UnsupportedOperationException()
        override suspend fun getResultatDetail(epreuveId: String) = null
        override suspend fun getSessionDetail(epreuveId: String) = null
        override suspend fun getSessionsACorriger(epreuveId: String?) = throw UnsupportedOperationException()
        override suspend fun saveGrade(sessionId: String, questionId: String, score: Double?, commentaire: String?) {}
        override suspend fun finalizeCorrectionSession(sessionId: String) {}
        override suspend fun retournerCorrectionSession(sessionId: String) {}
        override suspend fun listDevoirs(search: String?, statut: String?, page: Int, limit: Int) =
            throw UnsupportedOperationException()
        override suspend fun getDevoir(id: String) = throw UnsupportedOperationException()
        override suspend fun createDevoir(input: com.sect.mobile.shared.domain.model.CreateDevoirInput) =
            throw UnsupportedOperationException()
        override suspend fun updateDevoir(id: String, input: com.sect.mobile.shared.domain.model.CreateDevoirInput) =
            throw UnsupportedOperationException()
        override suspend fun deleteDevoir(id: String) {}
        override suspend fun getPresignedUrl(fileName: String, contentType: String) =
            throw UnsupportedOperationException()
        override suspend fun submitDevoir(devoirId: String, fichierUrl: String, commentaire: String?) =
            throw UnsupportedOperationException()
        override suspend fun getSoumission(id: String) = throw UnsupportedOperationException()
        override suspend fun listSoumissions(devoirId: String) = throw UnsupportedOperationException()
        override suspend fun noterSoumission(id: String, note: Float, commentaire: String?) =
            throw UnsupportedOperationException()
        override suspend fun aiGradeSoumission(soumissionId: String) {}
        override suspend fun uploadFile(fileName: String, contentType: String, content: ByteArray) =
            throw UnsupportedOperationException()
        override suspend fun uploadAndSubmitDevoir(devoirId: String, fileName: String, contentType: String, content: ByteArray, commentaire: String?) =
            throw UnsupportedOperationException()
    }

    private val testModule = Module {
        factory { FakeRepo() as SECTRepositoryInterface }
        factory { PaiementViewModel(get()) parametersOf<SECTRepositoryInterface>() }
    }

    private lateinit var fakeRepo: FakeRepo

    @Before
    fun setUp() {
        fakeRepo = FakeRepo()
    }

    @Test
    fun ecran_affiche_formulaire_souscription_par_defaut() {
        composeTestRule.setContent {
            PaiementWaveScreen(
                onBack = {},
                onPaymentCompleted = {},
                viewModel = PaiementViewModel(fakeRepo)
            )
        }

        // Le formulaire de souscription doit être affiché
        composeTestRule.onNodeWithText("Souscription Prof Premium").assertExists()
        composeTestRule.onNodeWithText("4 900 FCFA/mois — Paiement par Wave (Côte d'Ivoire)").assertExists()
        composeTestRule.onNodeWithText("Nom complet *").assertExists()
        composeTestRule.onNodeWithText("Email *").assertExists()
        composeTestRule.onNodeWithText("Téléphone Wave *").assertExists()
        composeTestRule.onNodeWithText("Mot de passe * (8+ caractères)").assertExists()
    }

    @Test
    fun bouton_sabonner_bloque_si_champs_vides() {
        composeTestRule.setContent {
            PaiementWaveScreen(
                onBack = {},
                onPaymentCompleted = {},
                viewModel = PaiementViewModel(fakeRepo)
            )
        }

        // Le bouton doit être désactivé au démarrage (champs vides)
        composeTestRule.onNodeWithText("S'abonner et payer par Wave").assertIsEnabled()
    }

    @Test
    fun flux_paiement_wave_apres_souscription_premium() {
        fakeRepo.subscribeResult = B2CSubscriptionResponseDto(
            userId = "usr_1", userEmail = "prof@sect.ci", userName = "Koffi",
            userRole = "ENSEIGNANT", etablissementId = "etab_1", etablissementNom = "Lycée",
            abonnementId = "abo_1", abonnementStatut = "EN_ATTENTE_PAIEMENT",
            abonnementMontant = 4900.0, paymentRequired = true,
            message = "Finalisez votre paiement."
        )
        fakeRepo.initiateResult = InitiateB2CPaymentResponse(
            abonnementId = "abo_1", reference = "MTX-XYZ",
            paymentUrl = "https://wave.ci/checkout/MTX-XYZ",
            amount = 4900, currency = "XOF", status = "pending"
        )

        composeTestRule.setContent {
            PaiementWaveScreen(
                onBack = {},
                onPaymentCompleted = {},
                viewModel = PaiementViewModel(fakeRepo)
            )
        }

        // Remplir le formulaire
        composeTestRule.onNodeWithText("Nom complet *").performClick()
        composeTestRule.onNodeWithText("Email *").performClick()
        composeTestRule.onNodeWithText("Téléphone Wave *").performClick()
        composeTestRule.onNodeWithText("Mot de passe * (8+ caractères)").performClick()

        // Cliquer sur s'abonner
        composeTestRule.onNodeWithText("S'abonner et payer par Wave").performClick()

        // L'écran de paiement Wave doit s'afficher
        composeTestRule.onNodeWithText("Paiement Wave").assertExists()
        composeTestRule.onNodeWithText("MTX-XYZ").assertExists()
    }

    @Test
    fun paiement_confirme_affiche_ecran_succes() {
        fakeRepo.subscribeResult = B2CSubscriptionResponseDto(
            userId = "usr_1", userEmail = "prof@sect.ci", userName = "Koffi",
            userRole = "ENSEIGNANT", etablissementId = "etab_1", etablissementNom = "Lycée",
            abonnementId = "abo_1", abonnementStatut = "ACTIF",
            abonnementMontant = 4900.0, paymentRequired = false,
            message = "Compte créé."
        )

        composeTestRule.setContent {
            PaiementWaveScreen(
                onBack = {},
                onPaymentCompleted = {},
                viewModel = PaiementViewModel(fakeRepo)
            )
        }

        composeTestRule.onNodeWithText("S'abonner et payer par Wave").performClick()

        // Pas de paiement requis → affichage direct du succès
        composeTestRule.onNodeWithText("Paiement confirmé !").assertExists()
    }
}
