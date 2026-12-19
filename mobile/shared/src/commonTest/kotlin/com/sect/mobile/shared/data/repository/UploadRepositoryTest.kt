// SECT Mobile — Tests unitaires Repository Upload R2 (KMP commonTest)
package com.sect.mobile.shared.data.repository

import com.sect.mobile.shared.cache.TokenCache
import com.sect.mobile.shared.data.dto.PresignedUrlResponse
import com.sect.mobile.shared.domain.model.UploadedFile
import com.sect.mobile.shared.network.api.UploadApi
import com.sect.mobile.shared.network.upload.R2UploadResult
import com.sect.mobile.shared.network.upload.R2UploadService
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Tests pour SECTRepositoryImpl — méthodes d'upload R2.
 *
 * Vérifie que :
 * - uploadFile orchestre : presigned (backend) → upload (R2 service) → UploadedFile
 * - uploadAndSubmitDevoir orchestre : upload → submitDevoir
 * - Les erreurs se propagent correctement
 */
class UploadRepositoryTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    // ═══════════════════════════════════════════════════════════════
    // Doubles (mocks) pour UploadApi et TokenCache
    // ═══════════════════════════════════════════════════════════════

    private class FakeUploadApi : UploadApi(
        client = HttpClient(MockEngine),
        r2UploadService = object : R2UploadService {
            override suspend fun uploadFile(
                uploadUrl: String,
                fileUrl: String,
                fileName: String,
                content: ByteArray,
                contentType: String
            ): R2UploadResult = throw UnsupportedOperationException()
        }
    ) {
        var lastPresignedRequest: Pair<String, String>? = null
        var lastUploadRequest: Tuple5<String, String, String, ByteArray, String>? = null

        override suspend fun getPresignedUrl(fileName: String, contentType: String): PresignedUrlResponse {
            lastPresignedRequest = Pair(fileName, contentType)
            return PresignedUrlResponse(
                uploadUrl = "https://r2.example.com/upload?token=$fileName",
                fileUrl = "https://pub.example.com/$fileName",
                key = "sect/uploads/$fileName"
            )
        }

        override suspend fun uploadToR2(
            uploadUrl: String,
            fileUrl: String,
            fileName: String,
            content: ByteArray,
            contentType: String
        ): R2UploadResult {
            lastUploadRequest = Tuple5(uploadUrl, fileUrl, fileName, content, contentType)
            return R2UploadResult(
                fileUrl = fileUrl,
                key = fileName,
                uploadUrl = uploadUrl
            )
        }
    }

    private class FakeTokenCache : TokenCache {
        override suspend fun saveSession(accessToken: String, refreshToken: String, expiresAt: String) {}
        override suspend fun saveAccessToken(accessToken: String) {}
        override suspend fun saveRefreshToken(refreshToken: String) {}
        override suspend fun getAccessToken(): String = "access_token"
        override suspend fun getRefreshToken(): String = "refresh_token"
        override suspend fun clear() {}
        override suspend fun isAuthenticated(): Boolean = true
    }

    private fun fakeRepository(uploadApi: FakeUploadApi): SECTRepositoryImpl {
        return SECTRepositoryImpl(
            authApi = com.sect.mobile.shared.network.api.AuthApi(
                HttpClient(MockEngine)
            ),
            userApi = com.sect.mobile.shared.network.api.UserApi(HttpClient(MockEngine)),
            epreuveApi = com.sect.mobile.shared.network.api.EpreuveApi(HttpClient(MockEngine)),
            sessionApi = com.sect.mobile.shared.network.api.SessionApi(HttpClient(MockEngine)),
            messagerieApi = com.sect.mobile.shared.network.api.MessagerieApi(HttpClient(MockEngine)),
            statsApi = com.sect.mobile.shared.network.api.StatsApi(HttpClient(MockEngine)),
            resultatsApi = com.sect.mobile.shared.network.api.ResultatsApi(HttpClient(MockEngine)),
            devoirApi = com.sect.mobile.shared.network.api.DevoirApi(HttpClient(MockEngine)),
            correctionApi = com.sect.mobile.shared.network.api.CorrectionApi(HttpClient(MockEngine)),
            uploadApi = uploadApi,
            tokenCache = FakeTokenCache()
        )
    }

    // ═══════════════════════════════════════════════════════════════
    // uploadFile
    // ═══════════════════════════════════════════════════════════════

    @Test
    fun uploadFile_returns_uploaded_file_with_file_url_from_presigned() {
        val uploadApi = FakeUploadApi()
        val repo = fakeRepository(uploadApi)

        val content = "mon devoir pdf".toByteArray(io.ktor.utils.io.charsets.Charsets.UTF_8)

        val result = runBlockingTest {
            repo.uploadFile(
                fileName = "devoir_algo.pdf",
                contentType = "application/pdf",
                content = content
            )
        }

        // Vérifie que le presigned a été demandé avec les bons params
        assertEquals("devoir_algo.pdf", uploadApi.lastPresignedRequest!!.first)
        assertEquals("application/pdf", uploadApi.lastPresignedRequest!!.second)

        // Vérifie que l'upload a utilisé l'URL presignée et le fileUrl retourné
        val (uploadUrl, fileUrl, fileName, uploadedContent, contentType) = uploadApi.lastUploadRequest!!
        assertEquals("https://r2.example.com/upload?token=devoir_algo.pdf", uploadUrl)
        assertEquals("https://pub.example.com/devoir_algo.pdf", fileUrl)
        assertEquals("devoir_algo.pdf", fileName)
        assertEquals(content.size, uploadedContent.size)
        assertEquals("application/pdf", contentType)

        // Vérifie le UploadedFile retourné : fileUrl = l'URL publique du presigned
        assertEquals("https://pub.example.com/devoir_algo.pdf", result.fileUrl)
        assertEquals("sect/uploads/devoir_algo.pdf", result.key)
    }

    @Test
    fun uploadFile_presigned_error_propagates() {
        val uploadApi = object : FakeUploadApi() {
            override suspend fun getPresignedUrl(fileName: String, contentType: String): PresignedUrlResponse {
                throw Exception("Backend indisponible")
            }
        }
        val repo = fakeRepository(uploadApi)

        assertFailsWith<Exception> {
            runBlockingTest {
                repo.uploadFile("x.pdf", "application/pdf", byteArrayOf(1))
            }
        }
    }

    @Test
    fun uploadFile_upload_error_propagates() {
        val uploadApi = object : FakeUploadApi() {
            override suspend fun uploadToR2(
                uploadUrl: String,
                fileUrl: String,
                fileName: String,
                content: ByteArray,
                contentType: String
            ): R2UploadResult {
                throw Exception("R2 rejeté")
            }
        }
        val repo = fakeRepository(uploadApi)

        assertFailsWith<Exception> {
            runBlockingTest {
                repo.uploadFile("x.pdf", "application/pdf", byteArrayOf(1))
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // uploadAndSubmitDevoir
    // ═══════════════════════════════════════════════════════════════

    @Test
    fun uploadAndSubmitdevoir_uploads_then_submits() {
        val uploadApi = object : FakeUploadApi() {
            override suspend fun uploadToR2(
                uploadUrl: String,
                fileUrl: String,
                fileName: String,
                content: ByteArray,
                contentType: String
            ): R2UploadResult {
                return R2UploadResult(
                    fileUrl = "https://pub.example.com/mon-fichier.pdf",
                    key = "sect/uploads/mon-fichier.pdf",
                    uploadUrl = uploadUrl
                )
            }
        }
        val repo = fakeRepository(uploadApi)

        val content = "PDF du devoir".toByteArray(io.ktor.utils.io.charsets.Charsets.UTF_8)

        // Soumission : on intercepte au niveau du repository via un wrapper
        // (le submitDevoir réel appelle DevoirApi qui fait un appel réseau —
        //  ici on vérifie juste que uploadFile a été appelé avec les bons params)
        val captured = mutableMapOf<String, Any?>()
        val wrappingRepo = object : SECTRepositoryImpl(
            authApi = com.sect.mobile.shared.network.api.AuthApi(HttpClient(MockEngine)),
            userApi = com.sect.mobile.shared.network.api.UserApi(HttpClient(MockEngine)),
            epreuveApi = com.sect.mobile.shared.network.api.EpreuveApi(HttpClient(MockEngine)),
            sessionApi = com.sect.mobile.shared.network.api.SessionApi(HttpClient(MockEngine)),
            messagerieApi = com.sect.mobile.shared.network.api.MessagerieApi(HttpClient(MockEngine)),
            statsApi = com.sect.mobile.shared.network.api.StatsApi(HttpClient(MockEngine)),
            resultatsApi = com.sect.mobile.shared.network.api.ResultatsApi(HttpClient(MockEngine)),
            devoirApi = com.sect.mobile.shared.network.api.DevoirApi(HttpClient(MockEngine)),
            correctionApi = com.sect.mobile.shared.network.api.CorrectionApi(HttpClient(MockEngine)),
            uploadApi = uploadApi,
            tokenCache = FakeTokenCache()
        ) {
            override suspend fun uploadFile(
                fileName: String,
                contentType: String,
                content: ByteArray
            ): UploadedFile {
                captured["fileName"] = fileName
                captured["contentType"] = contentType
                captured["contentSize"] = content.size
                return UploadedFile(fileUrl = "https://pub.example.com/mon-fichier.pdf", key = "sect/uploads/mon-fichier.pdf")
            }
        }

        val result = runBlockingTest {
            wrappingRepo.uploadAndSubmitDevoir(
                devoirId = "devoir_456",
                fileName = "mon-fichier.pdf",
                contentType = "application/pdf",
                content = content,
                commentaire = "Rendu TD"
            )
        }

        assertEquals("mon-fichier.pdf", captured["fileName"])
        assertEquals("application/pdf", captured["contentType"])
        assertEquals(content.size, captured["contentSize"])
        assertEquals("https://pub.example.com/mon-fichier.pdf", result.fichierUrl)
    }

    // ═══════════════════════════════════════════════════════════════
    // Helper
    // ═══════════════════════════════════════════════════════════════

    private fun <T> runBlockingTest(block: suspend () -> T): T =
        kotlinx.coroutines.runBlocking { block() }
}
