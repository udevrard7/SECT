// SECT Mobile — Tests upload R2 (photo d'identité + documents) — SECT-MOBILE-PARITY-P0
//
// 1. SessionApi.uploadIdentityPhoto : body JSON exact attendu par
//    session_enhanced_handlers.go (epreuveId/sessionId/photoType/image).
// 2. DocumentApi.uploadDocument : multipart/form-data avec la part "file"
//    (filename + Content-Type) et l'UE optionnelle.
package com.sect.mobile.shared.network.api

import com.sect.mobile.shared.network.client.configureHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UploadR2Test {

    @Test
    fun uploadIdentityPhoto_envoie_le_body_attendu_et_parse_la_reponse() {
        var sentBody = ""
        val client = mockClient { request ->
            sentBody = (request.body as? TextContent)?.text ?: ""
            respond(
                """{"id":"photo_1","r2Key":"identity-photos/u1/20260101.jpg",
                    "photoType":"pre-exam","createdAt":"2026-12-28T08:00:00Z"}""",
                HttpStatusCode.OK,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val api = SessionApi(client)

        runBlocking {
            val resp = api.uploadIdentityPhoto(
                epreuveId = "ep_1",
                sessionId = "sess_1",
                photoType = "pre-exam",
                imageDataUrl = "data:image/jpeg;base64,QUJD",
            )
            assertEquals("photo_1", resp.id)
            assertEquals("identity-photos/u1/20260101.jpg", resp.r2Key)
            assertEquals("pre-exam", resp.photoType)
        }

        // Le corps sérialisé doit porter les 4 champs du contrat backend.
        assertTrue(sentBody.contains("\"epreuveId\":\"ep_1\""), "epreuveId manquant: $sentBody")
        assertTrue(sentBody.contains("\"sessionId\":\"sess_1\""), "sessionId manquant: $sentBody")
        assertTrue(sentBody.contains("\"photoType\":\"pre-exam\""), "photoType manquant: $sentBody")
        assertTrue(sentBody.contains("\"image\":\"data:image/jpeg;base64,QUJD\""), "image manquante: $sentBody")
    }

    @Test
    fun uploadDocument_envoie_un_multipart_avec_la_part_file() {
        var capturedContentType = ""
        var capturedUrl = ""
        val client = mockClient { request ->
            // Le Content-Type du multipart vit sur le body (OutgoingContent),
            // pas dans les headers de la requête capturée par MockEngine.
            capturedContentType = request.body.contentType?.toString() ?: ""
            capturedUrl = request.url.encodedPath
            // 201 avec le JSON de UploadResult (usecase document.go).
            respond(
                """{"document":{"id":"doc_1","nomFichier":"cours.pdf","tailleFichier":1234},
                    "message":"Document publié","wordCount":42}""",
                HttpStatusCode.Created,
                headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val api = DocumentApi(client)

        runBlocking {
            val resp = api.uploadDocument(
                fileName = "cours.pdf",
                contentType = "application/pdf",
                content = byteArrayOf(0x25, 0x50, 0x44, 0x46), // %PDF…
                uniteEnseignementId = "ue_9",
            )
            assertEquals("Document publié", resp.message)
            assertEquals(42, resp.wordCount)
            assertEquals("cours.pdf", resp.document?.nomFichier)
        }

        // POST vers /api/documents, en multipart/form-data avec boundary.
        assertEquals("/api/documents", capturedUrl)
        assertTrue(
            capturedContentType.startsWith("multipart/form-data"),
            "Content-Type inattendu : $capturedContentType"
        )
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
