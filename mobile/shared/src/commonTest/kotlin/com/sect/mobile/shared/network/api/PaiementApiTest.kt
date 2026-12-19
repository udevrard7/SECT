// SECT Mobile — Tests unitaires PaiementApi (KMP commonTest)
package com.sect.mobile.shared.network.api

import com.sect.mobile.shared.data.dto.PaiementDto.*
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Tests pour PaiementApi — endpoints B2C (GeniusPay / Wave).
 *
 * Utilise MockEngine de ktor-client-mock pour simuler le backend Go
 * sans appel réseau réel.
 */
class PaiementApiTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    // ═══════════════════════════════════════════════════════════════
    // createB2CSubscription
    // ═══════════════════════════════════════════════════════════════

    @Test
    fun createB2CSubscription_solo_returns_active_subscription() {
        val expected = B2CSubscriptionResponseDto(
            userId = "usr_123",
            userEmail = "prof@sect.ci",
            userName = "Koffi Jean",
            userRole = "ENSEIGNANT",
            etablissementId = "etab_456",
            etablissementNom = "Lycée Moderne",
            abonnementId = "abo_789",
            abonnementStatut = "ACTIF",
            abonnementMontant = 0.0,
            paymentRequired = false,
            message = "Compte enseignant créé avec succès."
        )

        val client = HttpClient(MockEngine) {
            addHandler {
                assertEquals(HttpMethod.Post, request.method)
                assertEquals("/api/subscriptions/b2c", request.url.encodedPath)
                respond(
                    HttpStatusCode.Created,
                    ContentType.Application.Json,
                    json.encodeToString(expected)
                )
            }
        }

        val api = PaiementApi(client)

        val result = runBlockingTest {
            api.createB2CSubscription(
                CreateB2CSubscriptionRequest(
                    planId = "plan_b2c_prof_solo",
                    name = "Koffi Jean",
                    email = "prof@sect.ci",
                    password = "Secret123!"
                )
            )
        }

        assertEquals("abo_789", result.abonnementId)
        assertEquals("ACTIF", result.abonnementStatut)
        assertEquals(false, result.paymentRequired)
        assertEquals("ENSEIGNANT", result.userRole)
    }

    @Test
    fun createB2CSubscription_premium_requires_payment() {
        val expected = B2CSubscriptionResponseDto(
            userId = "usr_124",
            userEmail = "prof2@sect.ci",
            userName = "Prof Premium",
            userRole = "ENSEIGNANT",
            etablissementId = "etab_456",
            etablissementNom = "Lycée Moderne",
            abonnementId = "abo_790",
            abonnementStatut = "EN_ATTENTE_PAIEMENT",
            abonnementMontant = 4900.0,
            paymentRequired = true,
            message = "Compte créé. Finalisez votre paiement pour activer votre abonnement Prof Premium."
        )

        val client = HttpClient(MockEngine) {
            addHandler {
                respond(
                    HttpStatusCode.Created,
                    ContentType.Application.Json,
                    json.encodeToString(expected)
                )
            }
        }

        val api = PaiementApi(client)

        val result = runBlockingTest {
            api.createB2CSubscription(
                CreateB2CSubscriptionRequest(
                    planId = "plan_b2c_prof_premium",
                    name = "Prof Premium",
                    email = "prof2@sect.ci",
                    password = "Secret123!"
                )
            )
        }

        assertEquals("abo_790", result.abonnementId)
        assertEquals("EN_ATTENTE_PAIEMENT", result.abonnementStatut)
        assertEquals(true, result.paymentRequired)
        assertEquals(4900.0, result.abonnementMontant)
    }

    @Test
    fun createB2CSubscription_invalid_email_throws() {
        val client = HttpClient(MockEngine) {
            addHandler {
                respond(
                    HttpStatusCode.BadRequest,
                    ContentType.Text.Plain,
                    "email invalide"
                )
            }
        }

        val api = PaiementApi(client)

        assertFailsWith<Exception> {
            runBlockingTest {
                api.createB2CSubscription(
                    CreateB2CSubscriptionRequest(
                        planId = "plan_b2c_prof_solo",
                        name = "Test",
                        email = "pas-un-email",
                        password = "Secret123!"
                    )
                )
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // initiateB2CPayment
    // ═══════════════════════════════════════════════════════════════

    @Test
    fun initiateB2CPayment_returns_wave_checkout_url() {
        val expected = InitiateB2CPaymentResponse(
            abonnementId = "abo_790",
            reference = "MTX-ABC123",
            paymentUrl = "https://wave.ci/checkout/MTX-ABC123",
            amount = 4900,
            currency = "XOF",
            status = "pending"
        )

        val client = HttpClient(MockEngine) {
            addHandler {
                assertEquals(HttpMethod.Post, request.method)
                assertEquals("/api/subscriptions/b2c/abo_790/initiate-payment", request.url.encodedPath)
                respond(
                    HttpStatusCode.OK,
                    ContentType.Application.Json,
                    json.encodeToString(expected)
                )
            }
        }

        val api = PaiementApi(client)

        val result = runBlockingTest {
            api.initiateB2CPayment(
                abonnementId = "abo_790",
                customerPhone = "+2250123456789",
                customerName = "Koffi Jean"
            )
        }

        assertEquals("abo_790", result.abonnementId)
        assertEquals("MTX-ABC123", result.reference)
        assertEquals("https://wave.ci/checkout/MTX-ABC123", result.paymentUrl)
        assertEquals(4900, result.amount)
        assertEquals("XOF", result.currency)
    }

    @Test
    fun initiateB2CPayment_geniuspay_unavailable_returns_503() {
        val client = HttpClient(MockEngine) {
            addHandler {
                respond(
                    HttpStatusCode.ServiceUnavailable,
                    ContentType.Text.Plain,
                    "GeniusPay indisponible"
                )
            }
        }

        val api = PaiementApi(client)

        assertFailsWith<Exception> {
            runBlockingTest {
                api.initiateB2CPayment(
                    abonnementId = "abo_790",
                    customerPhone = "+2250123456789"
                )
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // getB2CPaymentStatus
    // ═══════════════════════════════════════════════════════════════

    @Test
    fun getB2CPaymentStatus_completed_activates_subscription() {
        val expected = B2CPaymentStatusResponse(
            abonnementId = "abo_790",
            abonnementStatut = "ACTIF",
            paymentStatus = "completed",
            reference = "MTX-ABC123",
            amount = 4900.0,
            message = "Paiement confirmé"
        )

        val client = HttpClient(MockEngine) {
            addHandler {
                assertEquals(HttpMethod.Get, request.method)
                assertEquals("/api/subscriptions/b2c/abo_790/payment-status", request.url.encodedPath)
                respond(
                    HttpStatusCode.OK,
                    ContentType.Application.Json,
                    json.encodeToString(expected)
                )
            }
        }

        val api = PaiementApi(client)

        val result = runBlockingTest {
            api.getB2CPaymentStatus("abo_790")
        }

        assertEquals("abo_790", result.abonnementId)
        assertEquals("ACTIF", result.abonnementStatut)
        assertEquals("completed", result.paymentStatus)
        assertEquals("MTX-ABC123", result.reference)
    }

    @Test
    fun getB2CPaymentStatus_pending_still_processing() {
        val expected = B2CPaymentStatusResponse(
            abonnementId = "abo_790",
            abonnementStatut = "EN_ATTENTE_PAIEMENT",
            paymentStatus = "pending",
            reference = "MTX-ABC123",
            amount = 4900.0,
            message = "Paiement en cours..."
        )

        val client = HttpClient(MockEngine) {
            addHandler {
                respond(
                    HttpStatusCode.OK,
                    ContentType.Application.Json,
                    json.encodeToString(expected)
                )
            }
        }

        val api = PaiementApi(client)

        val result = runBlockingTest {
            api.getB2CPaymentStatus("abo_790")
        }

        assertEquals("EN_ATTENTE_PAIEMENT", result.abonnementStatut)
        assertEquals("pending", result.paymentStatus)
    }

    @Test
    fun getB2CPaymentStatus_failed() {
        val expected = B2CPaymentStatusResponse(
            abonnementId = "abo_790",
            abonnementStatut = "EN_ATTENTE_PAIEMENT",
            paymentStatus = "failed",
            reference = "MTX-ABC123",
            amount = 4900.0,
            message = "Paiement failed"
        )

        val client = HttpClient(MockEngine) {
            addHandler {
                respond(
                    HttpStatusCode.OK,
                    ContentType.Application.Json,
                    json.encodeToString(expected)
                )
            }
        }

        val api = PaiementApi(client)

        val result = runBlockingTest {
            api.getB2CPaymentStatus("abo_790")
        }

        assertEquals("failed", result.paymentStatus)
        assertEquals("Paiement failed", result.message)
    }

    // ═══════════════════════════════════════════════════════════════
    // Helper
    // ═══════════════════════════════════════════════════════════════

    private fun <T> runBlockingTest(block: suspend () -> T): T =
        kotlinx.coroutines.runBlocking { block() }
}
