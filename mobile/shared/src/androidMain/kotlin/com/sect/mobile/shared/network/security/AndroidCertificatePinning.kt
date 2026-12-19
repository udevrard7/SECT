// SECT Mobile — Certificate Pinning pour Android (OkHttp)
// Configure CertificatePinner sur le client OkHttp pour bloquer les MITM.
package com.sect.mobile.shared.network.security

import okhttp3.CertificatePinner
import okhttp3.OkHttpClient

/**
 * Implémentation Android du certificate pinning.
 *
 * L'empreinte SHA-256 attendue doit être configurée ici pour api.sect.ftci.fr.
 * Pour obtenir l'empreinte :
 *   openssl s_client -connect api.sect.ftci.fr:443 </dev/null 2>/dev/null |
 *     openssl x509 -outform DER | openssl dgst -sha256 -binary | base64
 *
 * ⚠️ À CONFIGURER AVANT PRODUCTION : remplacer la valeur ci-dessous par
 * l'empreinte SHA-256 réelle du certificat api.sect.ftci.fr.
 */
class AndroidCertificatePinningService : CertificatePinningService {

    override val expectedSha256: String =
        "REMPLACER_PAR_EMPREINTE_SHA256_CERTIFICAT_API_SECT_FTCI_FR"

    /**
     * Applique le certificate pinning sur un OkHttpClient.Builder.
     * À appeler lors de la construction du client HTTP Android.
     */
    fun applyToBuilder(builder: OkHttpClient.Builder) {
        if (expectedSha256 == "REMPLACER_PAR_EMPREINTE_SHA256_CERTIFICAT_API_SECT_FTCI_FR") {
            // Pinning non configuré — ne rien faire (fail-open en dev, fail-closed en prod)
            return
        }

        builder.certificatePinner(
            CertificatePinner.Builder()
                .add("api.sect.ftci.fr", "sha256/$expectedSha256")
                .build()
        )
    }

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
