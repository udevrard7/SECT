// SECT Mobile — ViewModel Paiement B2C (GeniusPay / Wave) — Enseignant uniquement
package com.sect.mobile.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sect.mobile.shared.data.dto.PaiementDto.*
import com.sect.mobile.shared.domain.repository.SECTRepositoryInterface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * États du flux de paiement B2C (Wave).
 *
 * Flux enseignant :
 *   1. Souscription (création compte + abonnement) → Idle → Loading → Subscribed
 *   2. Initiation paiement → PaymentUrl (redirection vers checkout Wave)
 *   3. Polling statut → Pending → Completed (actif) / Failed / Cancelled
 */
sealed class PaiementUiState {
    data object Idle : PaiementUiState()
    data object Loading : PaiementUiState()
    data class Subscribed(
        val abonnement: B2CSubscriptionResponseDto
    ) : PaiementUiState()
    data class PaymentUrlReady(
        val abonnementId: String,
        val paymentUrl: String,
        val reference: String,
        val amount: Int,
        val currency: String
    ) : PaiementUiState()
    data class PaymentCompleted(
        val abonnementId: String,
        val statut: String,
        val message: String
    ) : PaiementUiState()
    data class PaymentFailed(val message: String) : PaiementUiState()
    data class Error(val message: String) : PaiementUiState()
}

class PaiementViewModel(
    private val repository: SECTRepositoryInterface
) : ViewModel() {

    private val _uiState = MutableStateFlow<PaiementUiState>(PaiementUiState.Idle)
    val uiState: StateFlow<PaiementUiState> = _uiState.asStateFlow()

    // ═══════════════════════════════════════════════════════════════
    // SOUSCRIPTION B2C (création compte + abonnement)
    // ═══════════════════════════════════════════════════════════════

    /**
     * Crée un compte enseignant + abonnement B2C.
     * POST /api/subscriptions/b2c (PUBLIC)
     *
     * @param planId "plan_b2c_prof_premium" (4 900 FCFA/mois) ou "plan_b2c_prof_solo" (gratuit)
     * @param name Nom de l'enseignant
     * @param email Email de l'enseignant
     * @param password Mot de passe (min 8 caractères)
     * @param ville Ville (optionnel)
     */
    fun subscribe(
        planId: String,
        name: String,
        email: String,
        password: String,
        ville: String? = null
    ) {
        require(planId.isNotBlank()) { "planId requis" }
        require(name.isNotBlank()) { "name requis" }
        require(email.contains("@")) { "email invalide" }
        require(password.length >= 8) { "mot de passe : 8 caractères minimum" }

        viewModelScope.launch {
            _uiState.value = PaiementUiState.Loading
            try {
                val result = repository.createB2CSubscription(
                    planId = planId,
                    name = name,
                    email = email,
                    password = password,
                    ville = ville,
                    periodeAbonnement = "mensuel"
                )

                _uiState.value = PaiementUiState.Subscribed(result)
            } catch (e: Exception) {
                _uiState.value = PaiementUiState.Error(
                    e.message ?: "Erreur lors de la souscription"
                )
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // INITIATION PAIEMENT WAVE (GeniusPay)
    // ═══════════════════════════════════════════════════════════════

    /**
     * Initialise un paiement Wave pour un abonnement EN_ATTENTE_PAIEMENT.
     * POST /api/subscriptions/b2c/{id}/initiate-payment
     *
     * Retourne l'URL de checkout Wave à ouvrir dans un WebView ou navigateur.
     *
     * @param abonnementId ID de l'abonnement à payer
     * @param customerPhone Téléphone au format international (+225XXXXXXXXX)
     * @param customerName Nom du client (optionnel)
     */
    fun initiatePayment(
        abonnementId: String,
        customerPhone: String,
        customerName: String? = null
    ) {
        require(abonnementId.isNotBlank()) { "abonnementId requis" }
        require(customerPhone.startsWith("+")) { "téléphone format international (+225...)" }

        viewModelScope.launch {
            _uiState.value = PaiementUiState.Loading
            try {
                val result = repository.initiateB2CPayment(
                    abonnementId = abonnementId,
                    customerPhone = customerPhone,
                    customerName = customerName
                )

                _uiState.value = PaiementUiState.PaymentUrlReady(
                    abonnementId = result.abonnementId,
                    paymentUrl = result.paymentUrl,
                    reference = result.reference,
                    amount = result.amount,
                    currency = result.currency
                )
            } catch (e: Exception) {
                _uiState.value = PaiementUiState.Error(
                    e.message ?: "Erreur lors de l'initiation du paiement"
                )
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // POLLING STATUT PAIEMENT
    // ═══════════════════════════════════════════════════════════════

    /**
     * Récupère le statut du paiement (appel unique, à utiliser en polling).
     * GET /api/subscriptions/b2c/{id}/payment-status
     *
     * À appeler après redirection Wave, toutes les 5-10s max.
     *
     * @param abonnementId ID de l'abonnement
     */
    fun checkPaymentStatus(abonnementId: String) {
        require(abonnementId.isNotBlank()) { "abonnementId requis" }

        viewModelScope.launch {
            _uiState.value = PaiementUiState.Loading
            try {
                val result = repository.getB2CPaymentStatus(abonnementId)

                when (result.paymentStatus) {
                    "completed" -> {
                        _uiState.value = PaiementUiState.PaymentCompleted(
                            abonnementId = result.abonnementId,
                            statut = result.abonnementStatut,
                            message = result.message
                        )
                    }
                    "failed", "cancelled" -> {
                        _uiState.value = PaiementUiState.PaymentFailed(
                            message = result.message
                        )
                    }
                    else -> {
                        // pending ou null → paiement encore en cours
                        _uiState.value = PaiementUiState.PaymentUrlReady(
                            abonnementId = result.abonnementId,
                            paymentUrl = "", // déjà initié
                            reference = result.reference ?: "",
                            amount = result.amount.toInt(),
                            currency = "XOF"
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.value = PaiementUiState.Error(
                    e.message ?: "Erreur lors de la vérification du statut"
                )
            }
        }
    }

    /** Remet l'état à Idle. */
    fun reset() {
        _uiState.value = PaiementUiState.Idle
    }
}
