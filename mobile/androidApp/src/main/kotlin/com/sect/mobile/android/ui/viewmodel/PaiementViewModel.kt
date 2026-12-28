// SECT Mobile — PaiementViewModel (paiement Wave GeniusPay / gestion abonnement)
// SECT-MOBILE-PARITY-P0 : parité du flux web (use-payment.ts) —
//   initiate → navigateur Wave → polling payment-status → ACTIF → re-login.
//
// Deux cas d'entrée (AuthState.PaymentRequired.reason) :
//   - "pending" : abonnement EN_ATTENTE_PAIEMENT → paiement Wave complet.
//   - "expired" : abonnement EXPIRE → downgrade vers Prof Solo (gratuit,
//     endpoint public idempotent) OU renouvellement via le site web.
package com.sect.mobile.android.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sect.mobile.shared.data.dto.B2CPaymentStatusResponseDto
import com.sect.mobile.shared.data.dto.InitiateB2CPaymentResponseDto
import com.sect.mobile.shared.domain.model.WavePhone
import com.sect.mobile.shared.network.api.PaiementApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Étape du flux de paiement affichée par PaiementScreen. */
sealed interface PaiementStep {
    /** Saisie du numéro Wave (pending) / choix downgrade|renouvellement (expired). */
    data object Entry : PaiementStep

    /** Paiement créé : URL Wave disponible + vérification en cours. */
    data class AwaitingPayment(
        val paymentUrl: String,
        val reference: String,
        val amount: Int,
        val currency: String,
    ) : PaiementStep

    /** Paiement confirmé — abonnement ACTIF. */
    data object Paid : PaiementStep

    /** Rétrogradé vers Prof Solo (gratuit) — compte utilisable. */
    data object Downgraded : PaiementStep
}

data class PaiementUiState(
    val step: PaiementStep = PaiementStep.Entry,
    val reason: String = "pending",        // "pending" | "expired"
    val abonnementId: String = "",
    val phone: String = "",
    val phoneError: Boolean = false,        // numéro Wave invalide
    val isBusy: Boolean = false,            // appel réseau en cours (initiate/downgrade)
    val checkingPayment: Boolean = false,   // polling en cours
    val error: String? = null,
)

class PaiementViewModel(
    private val paiementApi: PaiementApi,
) : ViewModel() {

    private val _state = MutableStateFlow(PaiementUiState())
    val state: StateFlow<PaiementUiState> = _state.asStateFlow()

    /** Branché au moment de la navigation (args de route) ; idempotent. */
    fun attach(abonnementId: String, reason: String) {
        val cur = _state.value
        if (cur.abonnementId == abonnementId) return
        _state.value = PaiementUiState(
            reason = if (reason == "expired") "expired" else "pending",
            abonnementId = abonnementId,
        )
    }

    fun updatePhone(value: String) {
        _state.value = _state.value.copy(phone = value, phoneError = false, error = null)
    }

    fun dismissError() {
        _state.value = _state.value.copy(error = null)
    }

    /**
     * Initie le paiement Wave. Valide/normalise le téléphone avant l'appel
     * (miroir de normalizeWavePhone du web) — 400 backend évité côté client.
     */
    fun initiatePayment() {
        val s = _state.value
        if (s.isBusy || s.abonnementId.isEmpty()) return
        val phone = WavePhone.normalizeAndValidate(s.phone)
        if (phone == null) {
            _state.value = s.copy(phoneError = true)
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true, error = null)
            try {
                val resp: InitiateB2CPaymentResponseDto =
                    paiementApi.initiatePayment(_state.value.abonnementId, phone)
                _state.value = _state.value.copy(
                    isBusy = false,
                    step = PaiementStep.AwaitingPayment(
                        paymentUrl = resp.paymentUrl,
                        reference = resp.reference,
                        amount = resp.amount,
                        currency = resp.currency,
                    ),
                )
                startPolling()
            } catch (e: Exception) {
                val message = mapInitiateError(e)
                _state.value = _state.value.copy(isBusy = false, error = message)
            }
        }
    }

    /**
     * Polling du statut : toutes les 5 s pendant 10 min max (le webhook
     * GeniusPay active l'abonnement côté serveur ; le double-check backend
     * interroge GeniusPay si nécessaire). Annulé par la sortie de l'écran
     * (viewModelScope) ou l'échec définitif.
     */
    private fun startPolling() {
        viewModelScope.launch {
            _state.value = _state.value.copy(checkingPayment = true)
            var attempts = 0
            val maxAttempts = 120 // 120 × 5 s = 10 minutes
            while (isActive && attempts < maxAttempts) {
                delay(5_000)
                attempts++
                try {
                    val status: B2CPaymentStatusResponseDto =
                        paiementApi.paymentStatus(_state.value.abonnementId)
                    when {
                        status.abonnementStatut == "ACTIF" || status.paymentStatus == "completed" -> {
                            _state.value = _state.value.copy(
                                checkingPayment = false,
                                step = PaiementStep.Paid,
                            )
                            return@launch
                        }

                        status.paymentStatus == "failed" || status.paymentStatus == "cancelled" -> {
                            _state.value = _state.value.copy(
                                checkingPayment = false,
                                step = PaiementStep.Entry,
                                error = "Paiement ${status.paymentStatus} — vous pouvez réessayer.",
                            )
                            return@launch
                        }
                        // pending → on continue de scruter.
                    }
                } catch (_: Exception) {
                    // Réseau instable pendant le polling : on retente au tour suivant.
                }
            }
            _state.value = _state.value.copy(
                checkingPayment = false,
                error = "Vérification du paiement arrêtée — utilisez « Vérifier maintenant » après avoir payé.",
            )
        }
    }

    /** Vérification ponctuelle (bouton manuel) — même logique qu'un tour de polling. */
    fun checkNow() {
        viewModelScope.launch {
            if (_state.value.abonnementId.isEmpty()) return@launch
            _state.value = _state.value.copy(error = null)
            try {
                val status = paiementApi.paymentStatus(_state.value.abonnementId)
                if (status.abonnementStatut == "ACTIF" || status.paymentStatus == "completed") {
                    _state.value = _state.value.copy(
                        checkingPayment = false,
                        step = PaiementStep.Paid,
                    )
                } else {
                    _state.value = _state.value.copy(
                        error = status.message ?: "Paiement pas encore confirmé (${status.paymentStatus ?: "en attente"}).",
                    )
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = e.message ?: "Vérification impossible")
            }
        }
    }

    /** Rétrograde un abonnement EXPIRE vers Prof Solo (gratuit, idempotent). */
    fun downgradeToSolo() {
        val s = _state.value
        if (s.isBusy || s.abonnementId.isEmpty()) return
        viewModelScope.launch {
            _state.value = _state.value.copy(isBusy = true, error = null)
            try {
                paiementApi.downgradeToSolo(s.abonnementId)
                _state.value = _state.value.copy(isBusy = false, step = PaiementStep.Downgraded)
            } catch (e: Exception) {
                // 409 : abonnement non expiré/déjà Solo — message utile à l'utilisateur.
                _state.value = _state.value.copy(isBusy = false, error = mapDowngradeError(e))
            }
        }
    }

    private fun mapInitiateError(e: Exception): String = when {
        e.message?.contains("400") == true ->
            "Numéro de téléphone Wave invalide (format +225…)."
        e.message?.contains("404") == true ->
            "Abonnement introuvable — réessayez de vous connecter."
        e.message?.contains("409") == true ->
            "L'abonnement n'est plus en attente de paiement. Reconnectez-vous."
        e.message?.contains("502") == true || e.message?.contains("503") == true ->
            "Service de paiement indisponible — réessayez dans un instant."
        else -> e.message ?: "Erreur inconnue — réessayez."
    }

    private fun mapDowngradeError(e: Exception): String = when {
        e.message?.contains("409") == true ->
            "Le downgrade n'est possible que pour un abonnement expiré (ou déjà Solo)."
        else -> e.message ?: "Erreur inconnue — réessayez."
    }
}
