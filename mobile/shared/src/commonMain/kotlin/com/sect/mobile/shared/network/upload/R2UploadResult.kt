// SECT Mobile — Résultat d'upload vers Cloudflare R2
package com.sect.mobile.shared.network.upload

import kotlinx.serialization.Serializable

/**
 * Résultat d'un upload de fichier vers R2 (via URL presignée).
 *
 * @param fileUrl URL publique d'accès au fichier stocké (à stocker en DB comme fichierUrl)
 * @param key Clé de l'objet dans le bucket R2
 * @param uploadUrl URL presignée utilisée pour l'upload
 */
@Serializable
data class R2UploadResult(
    val fileUrl: String,
    val key: String,
    val uploadUrl: String
)
