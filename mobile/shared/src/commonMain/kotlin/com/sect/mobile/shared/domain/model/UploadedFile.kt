// SECT Mobile — Modèle domain pour un fichier uploadé vers R2
package com.sect.mobile.shared.domain.model

/**
 * Fichier uploadé vers Cloudflare R2.
 *
 * @param fileUrl URL d'accès au fichier (à persister en base comme fichierUrl)
 * @param key Clé de l'objet dans le bucket R2
 */
data class UploadedFile(
    val fileUrl: String,
    val key: String
)
