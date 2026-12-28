// SECT Mobile — Common DTOs (1:1 with backend JSON)
package com.sect.mobile.shared.data.dto

import kotlinx.serialization.Serializable

@Serializable
data class ApiErrorDto(
    val error: String,
    val code: Int? = null,
    val details: String? = null
)

@Serializable
data class PaginatedResultDto<T>(
    val items: List<T>,
    val total: Int,
    val page: Int,
    val limit: Int
)

@Serializable
data class AbonnementDto(
    val id: String,
    val etablissementId: String,
    val planId: String,
    val statut: String,
    val dateDebut: InstantDto,
    val dateFin: InstantDto? = null,
    val createdAt: InstantDto,
    val updatedAt: InstantDto
)

// ═══════════════════════════════════════════════════════════════════
// SECT-MOBILE-PARITY-P0 : upload de document de cours (POST /api/documents)
// ═══════════════════════════════════════════════════════════════════

/**
 * Réponse 201 de POST /api/documents — usecase UploadResult :
 * { document: {...}, message: "...", wordCount: N }.
 * On ne capture que le minimum utile côté mobile (message + titre du doc) ;
 * les autres champs du document sont ignorés (ignoreUnknownKeys).
 */
@Serializable
data class UploadDocumentResponseDto(
    val message: String = "",
    val wordCount: Int = 0,
    val document: UploadedDocumentRefDto? = null,
)

/** Référence minimale au document créé (miroir domain.Document : nomFichier/tailleFichier). */
@Serializable
data class UploadedDocumentRefDto(
    val id: String = "",
    val nomFichier: String = "",
    val tailleFichier: Long? = null,
)
