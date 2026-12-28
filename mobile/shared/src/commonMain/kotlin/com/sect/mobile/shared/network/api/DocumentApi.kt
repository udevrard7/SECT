// SECT Mobile — Service API Documents (upload de cours vers R2)
// SECT-MOBILE-PARITY-P0 : POST /api/documents (document_handlers.go:74 uploadDocument)
// — multipart form-data, champ "file" (+ uniteEnseignementId optionnel).
//
// Le backend fait l'upload R2 côté serveur (50 MB max, extraction de texte
// PDF/DOCX) et notifie les étudiants de la filière de l'UE rattachée.
// Réservé aux ENSEIGNANT / ADMIN / RESPONSABLE.
package com.sect.mobile.shared.network.api

import com.sect.mobile.shared.data.dto.UploadDocumentResponseDto
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.http.*

class DocumentApi(private val client: HttpClient) {

    /**
     * Upload un document de cours (PDF, DOCX, TXT, MD… max 50 MB).
     * POST /api/documents — multipart/form-data, champ "file".
     *
     * @param fileName nom d'origine du fichier (ex. "cours-algebre.pdf")
     * @param contentType type MIME (ex. "application/pdf")
     * @param content octets du fichier
     * @param uniteEnseignementId UE de rattachement (optionnel — si fournie,
     *        les étudiants de la filière de l'UE sont notifiés de la publication)
     */
    suspend fun uploadDocument(
        fileName: String,
        contentType: String,
        content: ByteArray,
        uniteEnseignementId: String? = null,
    ): UploadDocumentResponseDto {
        return client.post("/api/documents") {
            setBody(
                MultiPartFormDataContent(
                    formData {
                        append(
                            key = "file",
                            value = content,
                            headers = Headers.build {
                                append(HttpHeaders.ContentDisposition, "filename=\"$fileName\"")
                                append(HttpHeaders.ContentType, contentType)
                            },
                        )
                        uniteEnseignementId?.let { ueId ->
                            append("uniteEnseignementId", ueId)
                        }
                    }
                )
            )
        }.body()
    }
}
