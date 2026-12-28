// SECT Mobile — DTOs de paiement B2C (GeniusPay / Wave)
// SECT-MOBILE-PARITY-P0 : miroir STRICT du backend réel :
//   - 402 du login : middleware.MapDomainError (PaymentPendingError)
//   - POST /api/subscriptions/b2c/{id}/initiate-payment : geniuspay_handlers.go
//   - GET  /api/subscriptions/b2c/{id}/payment-status : geniuspay_handlers.go
//   - POST /api/subscriptions/b2c/{id}/downgrade : geniuspay_handlers.go
// (L'archive du 19 déc. contenait un UploadApi « presigned » inexistant —
// ici chaque DTO est vérifié contre le handler Go correspondant.)
package com.sect.mobile.shared.data.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Body d'erreur renvoyé par POST /api/auth/login quand un abonnement bloque
 * la connexion (HTTP 402 Payment Required — MapDomainError, PaymentPendingError).
 *
 * ```
 * { "error": "...", "code": "PAYMENT_REQUIRED",
 *   "reason": "pending"|"expired", "abonnementId": "...", "retryUrl": "/souscrire-b2c" }
 * ```
 */
@Serializable
data class PaymentRequiredErrorDto(
    val error: String = "",
    val code: String = "",
    val reason: String = "",
    val abonnementId: String = "",
    val retryUrl: String? = null,
) {
    companion object {
        // Instance privée : lenient + ignoreUnknownKeys pour tolérer les champs
        // ajoutés côté backend sans casser la désérialisation mobile.
        private val json = Json {
            isLenient = true
            ignoreUnknownKeys = true
        }

        /** Parse le body d'une 402 PAYMENT_REQUIRED ; null si non décodable. */
        fun parse(body: String): PaymentRequiredErrorDto? =
            runCatching { json.decodeFromString<PaymentRequiredErrorDto>(body) }.getOrNull()
    }
}

/**
 * Body de POST /api/subscriptions/b2c/{id}/initiate-payment.
 * Miroir de initiatePaymentRequest (geniuspay_handlers.go).
 */
@Serializable
data class InitiateB2CPaymentRequestDto(
    val customerPhone: String, // requis, format +225XXXXXXXXXX
    val customerName: String? = null,
    val paymentMethod: String = "wave_ci",
)

/**
 * Réponse 200 de initiate-payment.
 * Miroir de initiatePaymentResponse (geniuspay_handlers.go).
 */
@Serializable
data class InitiateB2CPaymentResponseDto(
    val abonnementId: String,
    val reference: String,  // MTX-XXXXXX
    val paymentUrl: String, // URL checkout Wave (à ouvrir dans un navigateur)
    val amount: Int,        // ex. 4900 pour Prof Premium
    val currency: String = "XOF",
    val status: String = "pending",
)

/**
 * Réponse 200 de GET payment-status.
 * Miroir de paymentStatusResponse (geniuspay_handlers.go) :
 * abonnementStatut passe à ACTIF quand le paiement est confirmé
 * (webhook GeniusPay ou polling « double-check »).
 */
@Serializable
data class B2CPaymentStatusResponseDto(
    val abonnementId: String,
    val abonnementStatut: String,          // EN_ATTENTE_PAIEMENT | ACTIF
    val paymentStatus: String? = null,     // pending | completed | failed | cancelled | null
    val reference: String? = null,         // MTX-XXX ou null
    val amount: Double? = null,
    val message: String? = null,
)

/**
 * Réponse 200 de POST /api/subscriptions/b2c/{id}/downgrade
 * (SECT-B2C-EXPIRE, Option C — rétrograde vers Prof Solo gratuit).
 */
@Serializable
data class DowngradeResponseDto(
    val success: Boolean = false,
    val abonnementId: String = "",
    val newPlanId: String = "",
    val newPlanNom: String = "",
    val message: String? = null,
)
