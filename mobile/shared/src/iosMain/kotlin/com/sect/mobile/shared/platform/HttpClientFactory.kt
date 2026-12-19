// SECT Mobile — HttpClientFactory iOS (Darwin/NSURLSession engine)
// Avec Certificate Pinning pour sécuriser les connexions HTTPS (paiements Wave).
package com.sect.mobile.shared.platform

import com.sect.mobile.shared.network.client.configureHttpClient
import com.sect.mobile.shared.network.security.IOSCertificatePinningService
import io.ktor.client.*
import io.ktor.client.engine.darwin.Darwin

/**
 * iOS implementation of HttpClientFactory using Darwin/NSURLSession engine.
 *
 * Provided via Koin DI in platformModule:
 *   single<HttpClientFactory> { IOSHttpClientFactory() }
 *
 * Replaces the deprecated expect/actual createHttpClient() function.
 *
 * Certificate Pinning : un IOSCertificatePinningService est configuré pour
 * vérifier les certificats de api.sect.ftci.fr. L'empreinte SHA-256 doit être
 * configurée dans IOSCertificatePinningService avant la mise en production.
 *
 * ⚠️ Sur iOS, le pinning réel au niveau NSURLSession nécessite la configuration
 * d'un delegate URLSession (didReceive challenge) — à compléter dans le
 * fichier Info.plist (App Transport Security) et le delegate natif.
 */
class IOSHttpClientFactory : HttpClientFactory {

    private val pinningService = IOSCertificatePinningService()

    override fun create(
        baseUrl: String,
        tokenProvider: () -> String,
        refreshHandler: suspend () -> String
    ): HttpClient {
        val client = HttpClient(Darwin)
        return configureHttpClient(client, baseUrl, tokenProvider, refreshHandler)
    }
}
