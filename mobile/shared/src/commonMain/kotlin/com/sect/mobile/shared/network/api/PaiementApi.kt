// SECT Mobile — API de paiement B2C (GeniusPay / Wave)
// Endpoints backend : geniuspay_handlers.go + b2c_subscription_handlers.go
package com.sect.mobile.shared.network.api

import com.sect.mobile.shared.data.dto.PaiementDto.*
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*

class PaiementApi(private val client: HttpClient) {

    // ═══════════════════════════════════════════════════════════════
    // SOUSCRIPTION B2C (enseignant)
    // ═══════════════════════════════════════════════════════════════

    /**
     * Crée un compte enseignant + abonnement B2C.
     * POST /api/subscriptions/b2c (PUBLIC — pas d'auth requise)
     *
     * Retourne l'abonnement avec son statut :
     * - Prof Solo (gratuit) → ACTIF directement
     * - Prof Premium (payant) → EN_ATTENTE_PAIEMENT, paymentRequired = true
     */
    suspend fun createB2CSubscription(
        request: CreateB2CSubscriptionRequest
    ): B2CSubscriptionResponseDto {
        return client.post("/api/subscriptions/b2c") {
            setBody(request)
        }.body()
    }

    // ═══════════════════════════════════════════════════════════════
    // INITIATION PAIEMENT WAVE (GeniusPay)
    // ═══════════════════════════════════════════════════════════════

    /**
     * Initialise un paiement Wave pour un abonnement EN_ATTENTE_PAIEMENT.
     * POST /api/subscriptions/b2c/{id}/initiate-payment
     *
     * Retourne l'URL de checkout Wave (paymentUrl) vers laquelle rediriger
     * l'utilisateur pour finaliser le paiement.
     *
     * @param abonnementId ID de l'abonnement à payer
     * @param customerPhone Téléphone au format international (+225XXXXXXXXX)
     * @param customerName Nom du client (optionnel)
     */
    suspend fun initiateB2CPayment(
        abonnementId: String,
        customerPhone: String,
        customerName: String? = null
    ): InitiateB2CPaymentResponse {
        return client.post("/api/subscriptions/b2c/$abonnementId/initiate-payment") {
            setBody(InitiateB2CPaymentRequest(
                customerPhone = customerPhone,
                customerName = customerName,
                paymentMethod = "wave_ci"
            ))
        }.body()
    }

    // ═══════════════════════════════════════════════════════════════
    // POLLING STATUT PAIEMENT
    // ═══════════════════════════════════════════════════════════════

    /**
     * Récupère le statut du paiement d'un abonnement.
     * GET /api/subscriptions/b2c/{id}/payment-status
     *
     * À appeler en polling après redirection Wave (toutes les 5-10s max).
     * Le backend interroge GeniusPay pour le statut réel (double-check).
     *
     * @param abonnementId ID de l'abonnement
     */
    suspend fun getB2CPaymentStatus(abonnementId: String): B2CPaymentStatusResponse {
        return client.get("/api/subscriptions/b2c/$abonnementId/payment-status").body()
    }
}
