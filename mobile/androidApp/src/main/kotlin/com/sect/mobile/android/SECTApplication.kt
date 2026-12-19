package com.sect.mobile.android

import android.app.Application
import android.content.Context
import com.sect.mobile.android.di.AppModule
import com.sect.mobile.shared.di.AndroidModule
import com.sect.mobile.shared.di.DataModule
import com.sect.mobile.shared.di.DomainModule
import com.sect.mobile.shared.di.NetworkModule
import com.sect.mobile.shared.di.PresentationModule
import com.sect.mobile.shared.platform.BiometricAuth
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.scope.Scope

/**
 * SECT Android Application — Point d'entrée Koin DI
 *
 * Modules :
 * - AndroidModule : Context, BiometricAuth, Database, Preferences
 * - NetworkModule : HttpClient, TokenProvider, Real-time clients
 * - DataModule : Repositories, Cache, Mappers
 * - DomainModule : UseCases
 * - PresentationModule : ViewModels
 * - AppModule : Android-specific (ViewModelFactory, Navigation)
 */

class SECTApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidLogger()
            androidContext(this@SECTApplication)
            modules(
                AndroidModule,
                NetworkModule,
                DataModule,
                DomainModule,
                PresentationModule,
                AppModule,
            )
        }
    }

    companion object {
        /** Récupère le scope Koin global */
        val koinScope: Scope by lazy { org.koin.core.context.getKoin().getScope() }
    }
}

// ═══════════════════════════════════════════════════════════════
// ANDROID MODULE — Platform implementations
// ═══════════════════════════════════════════════════════════════

object AndroidModule : Module() {
    init {
        single<BiometricAuth> {
            BiometricAuth(androidContext(), androidContext() as androidx.fragment.app.FragmentActivity)
        }

        single<androidx.datastore.preferences.core.PreferencesDataStore<*>> {
            androidx.datastore.preferences.core.PreferencesDataStoreFactory.create(
                androidContext(),
                "sect_preferences",
            )
        }

        // SQLDelight Database Driver
        single<com.sect.mobile.shared.database.DatabaseDriverFactory> {
            com.sect.mobile.shared.database.DatabaseDriverFactory(androidContext())
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// NETWORK MODULE — HttpClient, TokenProvider, Real-time
// ═══════════════════════════════════════════════════════════════

object NetworkModule : Module() {
    init {
        // Config selon build variant
        single<com.sect.mobile.shared.network.client.HttpClientConfig> {
            com.sect.mobile.shared.network.client.HttpClientConfig.DEV
        }

        // Token Provider (implémentation Android avec DataStore + Keychain)
        single<com.sect.mobile.shared.network.client.TokenProvider> {
            AndroidTokenProvider(
                androidContext(),
                get<androidx.datastore.preferences.core.PreferencesDataStore<*>>(),
            )
        }

        // HttpClient
        single<io.ktor.client.HttpClient> {
            com.sect.mobile.shared.network.client.HttpClientFactory.create(
                config = get(),
                tokenProvider = get(),
                dispatcher = kotlinx.coroutines.Dispatchers.IO,
            )
        }

        // Real-time Manager
        single<com.sect.mobile.shared.network.realtime.RealtimeManager> {
            com.sect.mobile.shared.network.realtime.RealtimeManager(
                config = get(),
                tokenProvider = { get<com.sect.mobile.shared.network.client.TokenProvider>().getAccessToken() },
                dispatcher = kotlinx.coroutines.Dispatchers.IO,
            )
        }

        // API Services
        single<com.sect.mobile.shared.network.api.AuthApi> {
            com.sect.mobile.shared.network.api.AuthApi(get<io.ktor.client.HttpClient>())
        }
        single<com.sect.mobile.shared.network.api.UserApi> {
            com.sect.mobile.shared.network.api.UserApi(get<io.ktor.client.HttpClient>())
        }
        single<com.sect.mobile.shared.network.api.EpreuveApi> {
            com.sect.mobile.shared.network.api.EpreuveApi(get<io.ktor.client.HttpClient>())
        }
        single<com.sect.mobile.shared.network.api.SessionApi> {
            com.sect.mobile.shared.network.api.SessionApi(get<io.ktor.client.HttpClient>())
        }
        single<com.sect.mobile.shared.network.api.MessagerieApi> {
            com.sect.mobile.shared.network.api.MessagerieApi(get<io.ktor.client.HttpClient>())
        }
        single<com.sect.mobile.shared.network.api.StatsApi> {
            com.sect.mobile.shared.network.api.StatsApi(get<io.ktor.client.HttpClient>())
        }
        single<com.sect.mobile.shared.network.api.ResultatsApi> {
            com.sect.mobile.shared.network.api.ResultatsApi(get<io.ktor.client.HttpClient>())
        }
        single<com.sect.mobile.shared.network.api.DevoirApi> {
            com.sect.mobile.shared.network.api.DevoirApi(get<io.ktor.client.HttpClient>())
        }
        single<com.sect.mobile.shared.network.api.CorrectionApi> {
            com.sect.mobile.shared.network.api.CorrectionApi(get<io.ktor.client.HttpClient>())
        }
        single<com.sect.mobile.shared.network.api.ExamPrepApi> {
            com.sect.mobile.shared.network.api.ExamPrepApi(get<io.ktor.client.HttpClient>())
        }
        single<com.sect.mobile.shared.network.api.PushApi> {
            com.sect.mobile.shared.network.api.PushApi(get<io.ktor.client.HttpClient>())
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// TOKEN PROVIDER ANDROID — DataStore + EncryptedSharedPreferences
// ═══════════════════════════════════════════════════════════════

class AndroidTokenProvider(
    private val context: Context,
    private val dataStore: androidx.datastore.preferences.core.PreferencesDataStore<*>,
) : com.sect.mobile.shared.network.client.TokenProvider {

    private val ACCESS_TOKEN_KEY = "access_token"
    private val REFRESH_TOKEN_KEY = "refresh_token"
    private val EXPIRES_AT_KEY = "expires_at"

    override suspend fun getAccessToken(): String? = dataStore.data
        .map { it[ACCESS_TOKEN_KEY] as? String }
        .first()

    override suspend fun getRefreshToken(): String? = dataStore.data
        .map { it[REFRESH_TOKEN_KEY] as? String }
        .first()

    override suspend fun refreshTokens(): Result<AuthTokens> = kotlinx.coroutines.runCatching {
        val refreshToken = getRefreshToken() ?: throw AppError.AuthError()
        val client = io.ktor.client.HttpClient(io.ktor.client.engine.okhttp.OkHttp)
        val response = client.post("${getBaseUrl()}/api/auth/refresh") {
            setBody(mapOf("refreshToken" to refreshToken))
        }.body<AuthResponse>()

        saveTokens(response.accessToken, response.refreshToken, response.expiresAt)
        AuthTokens(response.accessToken, response.refreshToken, response.expiresAt)
    }.fold(
        onSuccess = { Result.Success(it) },
        onFailure = { Result.Failure(it.toAppError()) }
    )

    private suspend fun saveTokens(access: String, refresh: String, expiresAt: Long) {
        dataStore.edit {
            it[ACCESS_TOKEN_KEY] = access
            it[REFRESH_TOKEN_KEY] = refresh
            it[EXPIRES_AT_KEY] = expiresAt
        }
    }

    private fun getBaseUrl(): String = "https://sect-zead.onrender.com"
}

private data class AuthResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Long,
)