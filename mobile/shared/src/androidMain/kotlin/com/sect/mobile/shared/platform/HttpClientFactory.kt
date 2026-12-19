// SECT Mobile — HttpClientFactory Android (OkHttp engine)
// Avec Certificate Pinning pour sécuriser les connexions HTTPS (paiements Wave).
package com.sect.mobile.shared.platform

import com.sect.mobile.shared.network.client.configureHttpClient
import com.sect.mobile.shared.network.security.AndroidCertificatePinningService
import io.ktor.client.*
import io.ktor.client.engine.okhttp.*
import okhttp3.OkHttpClient

/**
 * Android implementation of HttpClientFactory using OkHttp engine.
 *
 * Provided via Koin DI in platformModule:
 *   single<HttpClientFactory> { AndroidHttpClientFactory() }
 *
 * Replaces the deprecated expect/actual createHttpClient() function.
 *
 * Certificate Pinning : un AndroidCertificatePinningService est configuré
 * sur le builder OkHttp pour bloquer les attaques MITM sur api.sect.ftci.fr.
 * L'empreinte SHA-256 doit être configurée dans AndroidCertificatePinningService
 * avant la mise en production.
 */
class AndroidHttpClientFactory : HttpClientFactory {

    private val pinningService = AndroidCertificatePinningService()

    override fun create(
        baseUrl: String,
        tokenProvider: () -> String,
        refreshHandler: suspend () -> String
    ): HttpClient {
        // Construire OkHttpClient avec certificate pinning
        val okHttpBuilder = OkHttpClient.Builder()
        pinningService.applyToBuilder(okHttpBuilder)
        val okHttpClient = okHttpBuilder.build()

        val client = HttpClient(OkHttp) {
            engine {
                this.client = okHttpClient
            }
        }
        return configureHttpClient(client, baseUrl, tokenProvider, refreshHandler)
    }
}
