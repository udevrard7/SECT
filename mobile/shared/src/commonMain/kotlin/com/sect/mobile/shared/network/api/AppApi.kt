// SECT Mobile — AppApi : version courante de l'app Android (distribution directe)
// SECT-MOBILE-RESTORE-2 : sans comptes Play/App Store, l'app est distribuée
// depuis la web app ; cet endpoint (public, statique) porte la version
// courante + l'URL du binaire — consommé par le bannière de mise à jour du
// LoginScreen ET par la page /download du web (même source de vérité).
package com.sect.mobile.shared.network.api

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import kotlinx.serialization.Serializable

@Serializable
data class AndroidAppVersionDto(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val downloadPageUrl: String? = null,
    val notesUrl: String? = null,
)

class AppApi(private val client: HttpClient) {

    /**
     * Version courante de l'app Android.
     * GET /api/app/android — public (consulté AVANT le login).
     */
    suspend fun androidVersion(): AndroidAppVersionDto {
        return client.get("/api/app/android").body()
    }
}
