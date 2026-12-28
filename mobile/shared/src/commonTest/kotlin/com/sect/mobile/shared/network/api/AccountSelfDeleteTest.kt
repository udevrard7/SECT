// SECT Mobile — Tests de la suppression de compte self-service — SECT-ACCOUNT-SELF-DELETE-1
// UserApi.deleteOwnAccount : DELETE /api/users/me avec body { password }.
package com.sect.mobile.shared.network.api

import com.sect.mobile.shared.network.client.configureHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.delete
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

class AccountSelfDeleteTest {

    @Test
    fun deleteOwnAccount_requete_exacte_et_succes() {
        var method = ""
        var url = ""
        var body = ""
        val client = mockClient { request ->
            method = request.method.value
            url = request.url.encodedPath
            body = (request.body as? TextContent)?.text ?: ""
            respond(
                """{"message":"compte supprimé","corbeilleJours":90,"sessionsRevoked":true}""",
                HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val api = UserApi(client)

        runBlocking { api.deleteOwnAccount("MotDePasse1!") }

        assertEquals("DELETE", method, "le contrat exige la méthode DELETE")
        assertEquals("/api/users/me", url, "le contrat exige /api/users/me (self, pas /{id})")
        assertTrue(body.contains("\"password\":\"MotDePasse1!\""), "password manquant: $body")
    }

    @Test
    fun deleteOwnAccount_mot_de_passe_faux_leve_l_erreur_401() {
        val client = mockClient { _ ->
            respond(
                """{"error":"identifiants incorrects"}""",
                HttpStatusCode.Unauthorized,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val api = UserApi(client)

        runBlocking {
            try {
                api.deleteOwnAccount("mauvais")
                fail("une ClientRequestException devait être levée (401)")
            } catch (e: io.ktor.client.plugins.ClientRequestException) {
                assertEquals(401, e.response.status.value)
            }
        }
    }

    /** Client mock configuré par configureHttpClient (commonMain) — config de prod. */
    private fun mockClient(handler: MockRequestHandler): HttpClient =
        configureHttpClient(
            HttpClient(MockEngine(handler)),
            baseUrl = "http://localhost",
            tokenProvider = { "" },
            refreshHandler = { "" },
        )
}
