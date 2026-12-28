// SECT Mobile — Service API Paiement B2C (GeniusPay / Wave)
// SECT-MOBILE-PARITY-P0 : routes PUBLIQUES du backend (aucune auth requise —
// l'utilisateur ne peut pas se connecter tant que le paiement est en attente).
//
// Contrat (SECT-GENIUSPAY-WAVE, miroir de use-payment.ts) :
//   POST /api/subscriptions/b2c/{id}/initiate-payment → { paymentUrl, reference, amount }
//   GET  /api/subscriptions/b2c/{id}/payment-status    → { abonnementStatut, paymentStatus }
//   POST /api/subscriptions/b2c/{id}/downgrade         → rétrograde vers Prof Solo (gratuit)
package com.sect.mobile.shared.network.api

import com.sect.mobile.shared.data.dto.*
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*

class PaiementApi(private val client: HttpClient) {

    /**
     * Initialise un paiement Wave pour un abonnement EN_ATTENTE_PAIEMENT.
     * POST /api/subscriptions/b2c/{abonnementId}/initiate-payment
     *
     * @param customerPhone format international +225XXXXXXXXXX (validé côté VM)
     * @param customerName optionnel — pré-rempli si connu
     * @return paymentUrl (checkout Wave à ouvrir dans le navigateur), reference, montant.
     * Erreurs possibles : 400 téléphone invalide, 404 abonnement introuvable,
     * 409 abonnement non en attente de paiement, 502 GeniusPay indisponible.
     */
    suspend fun initiatePayment(
        abonnementId: String,
        customerPhone: String,
        customerName: String? = null,
    ): InitiateB2CPaymentResponseDto {
        return client.post("/api/subscriptions/b2c/$abonnementId/initiate-payment") {
            setBody(
                InitiateB2CPaymentRequestDto(
                    customerPhone = customerPhone,
                    customerName = customerName?.trim()?.ifEmpty { null },
                )
            )
        }.body()
    }

    /**
     * Statut du paiement d'un abonnement (polling après retour de Wave).
     * GET /api/subscriptions/b2c/{abonnementId}/payment-status
     *
     * Le backend double-checke chez GeniusPay : quand le webhook a déjà activé
     * l'abonnement, abonnementStatut = ACTIF / paymentStatus = completed.
     */
    suspend fun paymentStatus(abonnementId: String): B2CPaymentStatusResponseDto {
        return client.get("/api/subscriptions/b2c/$abonnementId/payment-status").body()
    }

    /**
     * Rétrograde un abonnement Premium EXPIRE vers Prof Solo (gratuit).
     * POST /api/subscriptions/b2c/{abonnementId}/downgrade
     *
     * Idempotent (fonction SQL downgrade_b2c_to_solo) — public, sans auth :
     * l'utilisateur reçoit le lien de relance par email, il n'est pas connecté.
     */
    suspend fun downgradeToSolo(abonnementId: String): DowngradeResponseDto {
        return client.post("/api/subscriptions/b2c/$abonnementId/downgrade").body()
    }
}
