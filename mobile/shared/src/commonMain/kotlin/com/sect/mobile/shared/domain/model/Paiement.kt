// SECT Mobile — Domaine paiement Wave (GeniusPay)
// SECT-MOBILE-PARITY-P0 : modèles et règles du flux de paiement mobile.
//
// Le flux miroir celui du web (use-payment.ts) :
//   login → 402 PAYMENT_REQUIRED (abonnementId) → écran de paiement →
//   initiate-payment (téléphone Wave) → paymentUrl dans un navigateur →
//   polling payment-status → ACTIF → reconnexion.
package com.sect.mobile.shared.domain.model

/**
 * Levée quand le login est refusé avec 402 PAYMENT_REQUIRED
 * (usecase/auth.go : abonnement EN_ATTENTE_PAIEMENT ou EXPIRE bloquant).
 * Transporte l'identifiant d'abonnement + la raison pour rediriger l'utilisateur
 * vers le bon écran (pending → paiement Wave ; expired → downgrade/renouvellement).
 */
class PaymentRequiredException(
    val abonnementId: String,
    val reason: String, // "pending" | "expired"
) : Exception("paiement requis — finalisez votre paiement pour activer votre compte")

/**
 * Règles de validation du numéro de téléphone Wave (Côte d'Ivoire).
 * Miroir exact de frontend/src/hooks/use-payment.ts (isValidWavePhone /
 * normalizeWavePhone) pour garantir une UX identique web/mobile.
 */
object WavePhone {

    /** Valide un numéro déjà normalisé : +225 suivi de 10 chiffres. */
    fun isValid(phone: String): Boolean =
        Regex("^\\+225\\d{10}$").matches(phone.trim().replace("\\s+".toRegex(), ""))

    /**
     * Normalise vers le format international +225XXXXXXXXXX :
     * accepte « 07 77 12 34 56 », « 0707010203 », « 00 225… », « 225… », « +225… ».
     */
    fun normalize(phone: String): String {
        var cleaned = phone.trim().replace(Regex("[\\s.\\-]"), "")
        if (cleaned.isNotEmpty() && !cleaned.startsWith("+")) {
            cleaned = when {
                cleaned.startsWith("00") -> "+" + cleaned.drop(2)
                cleaned.startsWith("225") -> "+" + cleaned
                cleaned.startsWith("0") -> "+225" + cleaned
                else -> "+$cleaned"
            }
        }
        return cleaned
    }

    /** Normalise puis valide en un appel. */
    fun normalizeAndValidate(phone: String): String? {
        val normalized = normalize(phone)
        return if (isValid(normalized)) normalized else null
    }
}
