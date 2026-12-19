// SECT Mobile — API d'upload vers Cloudflare R2
// Orchestration : (1) demande URL presignée au backend, (2) upload du fichier vers R2.
package com.sect.mobile.shared.network.api

import com.sect.mobile.shared.data.dto.PresignedUrlResponse
import com.sect.mobile.shared.network.upload.R2UploadResult
import com.sect.mobile.shared.network.upload.R2UploadService
import io.ktor.client.*

class UploadApi(
    private val client: HttpClient,
    private val r2UploadService: R2UploadService
) {

    /**
     * Obtient une URL presignée pour upload vers R2.
     * POST /api/upload/presigned
     */
    suspend fun getPresignedUrl(fileName: String, contentType: String): PresignedUrlResponse {
        return client.post("/api/upload/presigned") {
            setBody(mapOf(
                "file_name" to fileName,
                "content_type" to contentType
            ))
        }.body()
    }

    /**
     * Upload un fichier vers R2 via URL presignée.
     * Délègue à l'implémentation plateforme (OkHttp Android / URLSession iOS).
     *
     * @param uploadUrl URL presignée pour le PUT vers R2
     * @param fileUrl URL publique d'accès au fichier (retournée par le presigned, à persister)
     * @param fileName Nom original du fichier
     * @param content Octets du fichier à uploader
     * @param contentType Type MIME du fichier (ex: "application/pdf", "image/jpeg")
     */
    suspend fun uploadToR2(
        uploadUrl: String,
        fileUrl: String,
        fileName: String,
        content: ByteArray,
        contentType: String
    ): R2UploadResult {
        return r2UploadService.uploadFile(uploadUrl, fileUrl, fileName, content, contentType)
    }
}
