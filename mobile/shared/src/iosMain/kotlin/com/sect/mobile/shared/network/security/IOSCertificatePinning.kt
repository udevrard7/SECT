// SECT Mobile — Certificate Pinning pour iOS (Darwin/Ktor)
// Configure la validation de certificat pour bloquer les MITM.
package com.sect.mobile.shared.network.security

/**
 * Implémentation iOS du certificate pinning.
 *
 * L'empreinte SHA-256 attendue doit être configurée ici pour api.sect.ftci.fr.
 * Pour obtenir l'empreinte :
 *   openssl s_client -connect api.sect.ftci.fr:443 </dev/null 2>/dev/null |
 *     openssl x509 -outform DER | openssl dgst -sha256 -binary | base64
 *
 * ⚠️ À CONFIGURER AVANT PRODUCTION : remplacer la valeur ci-dessous par
 * l'empreinte SHA-256 réelle du certificat api.sect.ftci.fr.
 */
class IOSCertificatePinningService : CertificatePinningService {

    override val expectedSha256: String =
        "REMPLACER_PAR_EMPREINTE_SHA256_CERTIFICAT_API_SECT_FTCI_FR"

    override suspend fun verifyPin(
        hostname: String,
        peerCertificates: List<String>
    ): PinVerificationResult {
        if (expectedSha256 == "REMPLACER_PAR_EMPREINTE_SHA256_CERTIFICAT_API_SECT_FTCI_FR") {
            return PinVerificationResult.Verified // Non configuré — fail-open
        }
        if (peerCertificates.any { it == expectedSha256 }) {
            return PinVerificationResult.Verified
        }
        return PinVerificationResult.Failed("Certificat non piné pour $hostname")
    }
}
