// SECT Mobile — Tests unitaires UploadApi (KMP commonTest)
package com.sect.mobile.shared.network.api

import com.sect.mobile.shared.data.dto.PresignedUrlResponse
import com.sect.mobile.shared.network.upload.R2UploadResult
import com.sect.mobile.shared.network.upload.R2UploadService
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Tests pour UploadApi — orchestration presigned URL + upload R2.
 *
 * Utilise MockEngine de ktor-client-mock pour simuler le backend Go
 * sans appel réseau réel.
 */
class UploadApiTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    // ═══════════════════════════════════════════════════════════════
    // getPresignedUrl
    // ═══════════════════════════════════════════════════════════════

    @Test
    fun getPresignedUrl_returns_presigned_and_file_url() {
        // Données attendues du backend (POST /api/upload/presigned → { upload_url, file_url, key })
        val expected = PresignedUrlResponse(
            uploadUrl = "https://sect-documents.r2.cloudflarestorage.com/sect/uploads/devoir_123.pdf?x-id=presigned",
            fileUrl = "https://pub-abc123.r2.dev/devoir_123.pdf",
            key = "sect/uploads/devoir_123.pdf"
        )

        val client = HttpClient(MockEngine) {
            // Intercepte POST /api/upload/presigned
            addHandler {
                assertEquals(HttpMethod.Post, request.method)
                assertEquals("/api/upload/presigned", request.url.encodedPath)
                val body = json.encodeToString(mapOf(
                    "file_name" to "devoir_123.pdf",
                    "content_type" to "application/pdf"
                ))
                assertEquals(body, request.content?.readText() ?: "")
                respond(
                    HttpStatusCode.OK,
                    ContentType.Application.Json,
                    json.encodeToString(expected)
                )
            }
        }

        val service = object : R2UploadService {
            override suspend fun uploadFile(
                uploadUrl: String,
                fileUrl: String,
                fileName: String,
                content: ByteArray,
                contentType: String
            ): R2UploadResult {
                throw AssertionError("uploadFile ne devrait pas être appelé dans ce test")
            }
        }

        val api = UploadApi(client, service)

        val result = runBlockingTest {
            api.getPresignedUrl("devoir_123.pdf", "application/pdf")
        }

        assertEquals(expected.uploadUrl, result.uploadUrl)
        assertEquals(expected.fileUrl, result.fileUrl)
        assertEquals(expected.key, result.key)
    }

    @Test
    fun getPresignedUrl_server_error_throws() {
        val client = HttpClient(MockEngine) {
            addHandler {
                respond(
                    HttpStatusCode.InternalServerError,
                    ContentType.Text.Plain,
                    "Erreur serveur presigned"
                )
            }
        }

        val service = object : R2UploadService {
            override suspend fun uploadFile(
                uploadUrl: String,
                fileUrl: String,
                fileName: String,
                content: ByteArray,
                contentType: String
            ): R2UploadResult = throw AssertionError()
        }

        val api = UploadApi(client, service)

        assertFailsWith<Exception> {
            runBlockingTest {
                api.getPresignedUrl("x.pdf", "application/pdf")
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // uploadToR2
    // ═══════════════════════════════════════════════════════════════

    @Test
    fun uploadToR2_delegates_to_r2_upload_service() {
        val captured = mutableMapOf<String, Any?>()

        val client = HttpClient(MockEngine)

        val service = object : R2UploadService {
            override suspend fun uploadFile(
                uploadUrl: String,
                fileUrl: String,
                fileName: String,
                content: ByteArray,
                contentType: String
            ): R2UploadResult {
                captured["uploadUrl"] = uploadUrl
                captured["fileUrl"] = fileUrl
                captured["fileName"] = fileName
                captured["contentSize"] = content.size
                captured["contentType"] = contentType
                return R2UploadResult(
                    fileUrl = fileUrl,
                    key = fileName,
                    uploadUrl = uploadUrl
                )
            }
        }

        val api = UploadApi(client, service)
        val content = "contenu du fichier".toByteArray(io.ktor.utils.io.charsets.Charsets.UTF_8)

        val result = runBlockingTest {
            api.uploadToR2(
                uploadUrl = "https://r2.example.com/upload?token=abc",
                fileUrl = "https://pub.example.com/fichier.pdf",
                fileName = "fichier.pdf",
                content = content,
                contentType = "application/pdf"
            )
        }

        assertEquals("https://r2.example.com/upload?token=abc", captured["uploadUrl"])
        assertEquals("https://pub.example.com/fichier.pdf", captured["fileUrl"])
        assertEquals("fichier.pdf", captured["fileName"])
        assertEquals(content.size, captured["contentSize"])
        assertEquals("application/pdf", captured["contentType"])
        assertEquals("https://pub.example.com/fichier.pdf", result.fileUrl)
        assertEquals("fichier.pdf", result.key)
    }

    @Test
    fun uploadToR2_upload_service_error_propagates() {
        val client = HttpClient(MockEngine)

        val service = object : R2UploadService {
            override suspend fun uploadFile(
                uploadUrl: String,
                fileUrl: String,
                fileName: String,
                content: ByteArray,
                contentType: String
            ): R2UploadResult {
                throw Exception("R2 rejeté : clé déjà existante")
            }
        }

        val api = UploadApi(client, service)

        assertFailsWith<Exception> {
            runBlockingTest {
                api.uploadToR2(
                    uploadUrl = "https://r2.example.com/upload",
                    fileUrl = "https://pub.example.com/f.pdf",
                    fileName = "f.pdf",
                    content = byteArrayOf(1, 2, 3),
                    contentType = "application/pdf"
                )
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // R2UploadResult serialization
    // ═══════════════════════════════════════════════════════════════

    @Test
    fun r2_upload_result_roundtrip_json() {
        val original = R2UploadResult(
            fileUrl = "https://pub.r2.dev/fichier.pdf",
            key = "sect/uploads/fichier.pdf",
            uploadUrl = "https://r2.example.com/upload?token=abc"
        )

        val jsonStr = json.encodeToString(R2UploadResult.serializer(), original)
        val parsed = json.decodeFromString(R2UploadResult.serializer(), jsonStr)

        assertEquals(original.fileUrl, parsed.fileUrl)
        assertEquals(original.key, parsed.key)
        assertEquals(original.uploadUrl, parsed.uploadUrl)
    }

    // ═══════════════════════════════════════════════════════════════
    // Helper : runBlocking dans commonTest (multiplatform)
    // ═══════════════════════════════════════════════════════════════

    private fun <T> runBlockingTest(block: suspend () -> T): T =
        kotlinx.coroutines.runBlocking { block() }
}
