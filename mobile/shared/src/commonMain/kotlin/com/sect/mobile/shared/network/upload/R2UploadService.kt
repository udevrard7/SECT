// SECT Mobile — Service d'upload vers Cloudflare R2
// Interface commune (KMP). Les implémentations plateforme utilisent l'HTTP client natif
// (OkHttp sur Android, URLSession sur iOS) pour effectuer un PUT vers
// l'URL presignée retournée par POST /api/upload/presigned.
package com.sect.mobile.shared.network.upload

interface R2UploadService {
    /**
     * Upload un fichier vers R2 via l'URL presignée.
     *
     * @param uploadUrl URL presignée retournée par le backend (POST /api/upload/presigned)
     * @param fileUrl URL publique d'accès au fichier (retournée par le presigned, à persister)
     * @param fileName Nom original du fichier
     * @param content Octets du fichier à uploader
     * @param contentType Type MIME du fichier (ex: "application/pdf", "image/jpeg")
     * @return Résultat contenant fileUrl (à persister), key et uploadUrl
     */
    suspend fun uploadFile(
        uploadUrl: String,
        fileUrl: String,
        fileName: String,
        content: ByteArray,
        contentType: String
    ): R2UploadResult
}
