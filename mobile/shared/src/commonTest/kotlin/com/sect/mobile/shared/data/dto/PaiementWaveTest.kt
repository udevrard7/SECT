// SECT Mobile — Tests du paiement Wave (GeniusPay) — SECT-MOBILE-PARITY-P0
//
// 1. WavePhone : normalisation + validation (miroir des règles de use-payment.ts)
// 2. PaymentRequiredErrorDto : parse du body 402 PAYMENT_REQUIRED (MapDomainError)
// 3. AuthApi.login : 402 → PaymentRequiredException typée (MockEngine)
// 4. PaiementApi : désérialisation initiate/payment-status (MockEngine)
package com.sect.mobile.shared.data.dto

import com.sect.mobile.shared.domain.model.PaymentRequiredException
import com.sect.mobile.shared.domain.model.WavePhone
import com.sect.mobile.shared.network.api.AuthApi
import com.sect.mobile.shared.network.client.configureHttpClient
import com.sect.mobile.shared.network.api.PaiementApi
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PaiementWaveTest {

    // ═════════════════════════════════════════════════════════════════
    // 1. WavePhone — miroir exact de normalizeWavePhone / isValidWavePhone
    // ═════════════════════════════════════════════════════════════════

    @Test
    fun normalise_les_formats_locaux_vers_plus225() {
        // « 07 77 12 34 56 » sans indicatif → +2250777123456
        assertEquals("+2250777123456", WavePhone.normalize("07 77 12 34 56"))
        assertEquals("+2250707010203", WavePhone.normalize("0707010203"))
        assertEquals("+2250777123456", WavePhone.normalize("2250777123456"))
        assertEquals("+2250777123456", WavePhone.normalize("00 225 0777123456"))
        assertEquals("+2250777123456", WavePhone.normalize("+225 07 77 12 34 56"))
        // Séparateurs . et - également tolérés
        assertEquals("+2250777123456", WavePhone.normalize("07-77-12-34-56"))
    }

    @Test
    fun valide_le_format_apres_normalisation() {
        assertTrue(WavePhone.isValid("+2250777123456"))
        // Numéro étranger : refusé
        assertEquals(false, WavePhone.isValid("+33612345678"))
        // Trop court / trop long
        assertEquals(false, WavePhone.isValid("+225077712345"))
        assertEquals(false, WavePhone.isValid("+2250777123456789"))
    }

    @Test
    fun normalizeAndValidate_renvoie_null_si_invalide() {
        assertEquals("+2250777123456", WavePhone.normalizeAndValidate("07 77 12 34 56"))
        assertNull(WavePhone.normalizeAndValidate("+33612345678"))
        assertNull(WavePhone.normalizeAndValidate("abc"))
        assertNull(WavePhone.normalizeAndValidate(""))
    }

    // ═════════════════════════════════════════════════════════════════
    // 2. PaymentRequiredErrorDto — parse du body 402 du login
    // ═════════════════════════════════════════════════════════════════

    @Test
    fun parse_le_body_402_avec_abonnement() {
        // Body exact renvoyé par MapDomainError (middleware/auth.go)
        val body = """
            {"error":"paiement requis — finalisez votre paiement pour activer votre compte",
             "code":"PAYMENT_REQUIRED","reason":"pending",
             "abonnementId":"abo_123","retryUrl":"/souscrire-b2c"}
        """.trimIndent()

        val dto = PaymentRequiredErrorDto.parse(body)
        assertEquals("PAYMENT_REQUIRED", dto?.code)
        assertEquals("pending", dto?.reason)
        assertEquals("abo_123", dto?.abonnementId)
        assertEquals("/souscrire-b2c", dto?.retryUrl)
    }

    @Test
    fun parse_tolerant_aux_champs_inconnus_et_null_si_invalide() {
        // Champs futurs du backend → ignorés sans casser le parse
        val futur = """{"code":"PAYMENT_REQUIRED","reason":"expired",
                       "abonnementId":"abo_9","nouveauChamp":42}"""
        assertEquals("expired", PaymentRequiredErrorDto.parse(futur)?.reason)
        // JSON cassé → null (l'appelant relance l'exception HTTP d'origine)
        assertNull(PaymentRequiredErrorDto.parse("{pas du json"))
    }

    // ═════════════════════════════════════════════════════════════════
    // 3. AuthApi.login — 402 PAYMENT_REQUIRED → exception typée
    // ═════════════════════════════════════════════════════════════════

    @Test
    fun login_402_leve_PaymentRequiredException() {
        val client = mockClient { _ ->
            respond(
                """{"error":"paiement requis","code":"PAYMENT_REQUIRED",
                    "reason":"pending","abonnementId":"abo_123"}""",
                HttpStatusCode.PaymentRequired,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val api = AuthApi(client)

        val ex = runCatching {
            runBlocking { api.login(CredentialsDto("prof@sect.ci", "secret")) }
        }.exceptionOrNull()

        val paymentEx = assertIs<PaymentRequiredException>(ex)
        assertEquals("abo_123", paymentEx.abonnementId)
        assertEquals("pending", paymentEx.reason)
    }

    @Test
    fun login_402_body_defectueux_relanse_l_erreur_http() {
        val client = mockClient { _ ->
            respond("oops", HttpStatusCode.PaymentRequired)
        }
        val api = AuthApi(client)

        val ex = runCatching {
            runBlocking { api.login(CredentialsDto("prof@sect.ci", "secret")) }
        }.exceptionOrNull()

        // Aucun PaymentRequiredException → l'erreur HTTP d'origine remonte
        assertTrue(ex !is PaymentRequiredException)
    }

    // ═════════════════════════════════════════════════════════════════
    // 4. PaiementApi — contrats initiate-payment / payment-status
    // ═════════════════════════════════════════════════════════════════

    @Test
    fun paymentStatus_deserialise_la_reponse_du_backend() {
        val client = mockClient { request ->
            val url = request.url.encodedPath
            when {
                url.endsWith("/payment-status") -> respond(
                    """{"abonnementId":"abo_123","abonnementStatut":"EN_ATTENTE_PAIEMENT",
                        "paymentStatus":"pending","reference":"MTX-ABC123","amount":4900,
                        "message":"en attente"}""",
                    HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"),
                )

                url.endsWith("/initiate-payment") -> respond(
                    """{"abonnementId":"abo_123","reference":"MTX-ABC123",
                        "paymentUrl":"https://gateway.genius.ci/pay/MTX-ABC123",
                        "amount":4900,"currency":"XOF","status":"pending"}""",
                    HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"),
                )

                else -> respond("not found", HttpStatusCode.NotFound)
            }
        }
        val api = PaiementApi(client)

        runBlocking {
            val initiated = api.initiatePayment("abo_123", "+2250777123456")
            assertEquals("https://gateway.genius.ci/pay/MTX-ABC123", initiated.paymentUrl)
            assertEquals(4900, initiated.amount)
            assertEquals("MTX-ABC123", initiated.reference)

            val status = api.paymentStatus("abo_123")
            assertEquals("EN_ATTENTE_PAIEMENT", status.abonnementStatut)
            assertEquals("pending", status.paymentStatus)
            assertEquals(4900.0, status.amount)
        }
    }

    /**
     * Client mock configuré par configureHttpClient (commonMain) — exactement
     * la configuration de l'app : ContentNegotiation + defaultRequest JSON +
     * expectSuccess. Les 402/200 du MockEngine traversent donc le même chemin
     * de code que la production.
     */
    private fun mockClient(handler: MockRequestHandler): HttpClient =
        configureHttpClient(
            HttpClient(MockEngine(handler)),
            baseUrl = "http://localhost",
            tokenProvider = { "" },
            refreshHandler = { "" },
        )
}
