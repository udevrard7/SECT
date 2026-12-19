// SECT Mobile — Certificate Pinning (sécurité HTTPS)
// Empêche les attaques Man-in-the-Middle sur les appels API et paiements Wave.
package com.sect.mobile.shared.network.security

/**
 * Résultat de la vérification de certificat.
 */
sealed class PinVerificationResult {
    data object Verified : PinVerificationResult()
    data class Failed(val reason: String) : PinVerificationResult()
}

/**
 * Service de certificate pinning pour les connexions HTTPS vers le backend SECT.
 *
 * Les implémentations plateforme doivent :
 * - Vérifier que le certificat serveur correspond à l'empreinte attendue (SHA-256)
 * - Rejeter la connexion si le certificat ne correspond pas (fail-closed)
 *
 * L'empreinte SHA-256 du certificat api.sect.ftci.fr doit être configurée
 * côté plateforme (Android : res/xml/network_security_config + code,
 * iOS : App Transport Security + delegate NSUrlSession).
 */
interface CertificatePinningService {
    /**
     * Vérifie que le certificat du serveur est conforme au pinning attendu.
     *
     * @param hostname Nom d'hôte du serveur (ex: "api.sect.ftci.fr")
     * @param peerCertificates Chaîne de certificats présentée par le serveur
     * @return [PinVerificationResult.Verified] si le certificat est valide,
     *         [PinVerificationResult.Failed] sinon.
     */
    suspend fun verifyPin(
        hostname: String,
        peerCertificates: List<String> // Empreintes SHA-256 des certificats peers
    ): PinVerificationResult

    /**
     * Empreinte SHA-256 attendue du certificat api.sect.ftci.fr.
     * Doit être configurée côté plateforme.
     */
    val expectedSha256: String
}
