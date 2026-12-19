// SECT Mobile — DTOs de paiement B2C (GeniusPay / Wave)
// Miroir des endpoints backend (backend/internal/transport/http/geniuspay_handlers.go)
package com.sect.mobile.shared.data.dto

import kotlinx.serialization.Serializable

/**
 * Réponse de POST /api/subscriptions/b2c — création d'abonnement B2C.
 * Champs selon backend b2cSubscriptionResponse.
 */
@Serializable
data class B2CSubscriptionResponseDto(
    val userId: String,
    val userEmail: String,
    val userName: String,
    val userRole: String,
    val etablissementId: String,
    val etablissementNom: String,
    val abonnementId: String,
    val abonnementStatut: String, // EN_ATTENTE_PAIEMENT | ACTIF | EXPIRE ...
    val abonnementDateFin: String? = null,
    val abonnementMontant: Double,
    val paymentRequired: Boolean,
    val message: String
)

/**
 * Requête de POST /api/subscriptions/b2c/{id}/initiate-payment.
 * Selon backend initiatePaymentRequest.
 */
@Serializable
data class InitiateB2CPaymentRequest(
    val customerPhone: String, // format international +225XXXXXXXXX
    val customerName: String? = null,
    val paymentMethod: String = "wave_ci"
)

/**
 * Réponse de POST /api/subscriptions/b2c/{id}/initiate-payment.
 * Selon backend initiatePaymentResponse.
 */
@Serializable
data class InitiateB2CPaymentResponse(
    val abonnementId: String,
    val reference: String,     // MTX-XXXXXX
    val paymentUrl: String,    // URL checkout Wave (redirection utilisateur)
    val amount: Int,           // 4900 pour Prof Premium
    val currency: String,      // XOF
    val status: String         // pending
)

/**
 * Réponse de GET /api/subscriptions/b2c/{id}/payment-status.
 * Selon backend paymentStatusResponse.
 */
@Serializable
data class B2CPaymentStatusResponse(
    val abonnementId: String,
    val abonnementStatut: String,       // EN_ATTENTE_PAIEMENT | ACTIF | EXPIRE
    val paymentStatus: String?,         // pending | completed | failed | cancelled | null
    val reference: String?,             // MTX-XXX ou null
    val amount: Double,
    val message: String
)

/**
 * Requête de POST /api/subscriptions/b2c (création compte + abonnement).
 * Selon backend b2cSubscriptionRequest.
 */
@Serializable
data class CreateB2CSubscriptionRequest(
    val planId: String,          // plan_b2c_prof_premium ou plan_b2c_prof_solo
    val name: String,
    val email: String,
    val password: String,        // min 8 caractères
    val ville: String? = null,
    val periodeAbonnement: String = "mensuel" // mensuel | auto
)

/**
 * Modèle domain pour un abonnement B2C (enseignant).
 */
@Serializable
data class B2CSubscription(
    val id: String,
    val statut: String,           // EN_ATTENTE_PAIEMENT | ACTIF | EXPIRE | ANNULE
    val montant: Double,          // 4900 pour Premium
    val devise: String = "XOF",
    val paymentRequired: Boolean,
    val dateFin: String? = null,
    val message: String? = null
)
