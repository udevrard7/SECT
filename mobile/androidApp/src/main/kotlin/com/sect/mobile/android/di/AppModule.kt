// SECT Mobile — Dependency Injection (Koin) — Android platform module only
package com.sect.mobile.android.di

import com.sect.mobile.android.ui.viewmodel.*
import com.sect.mobile.shared.cache.TokenCache
import com.sect.mobile.shared.data.cache.AndroidPreferencesCache
import com.sect.mobile.shared.data.cache.PreferencesCache
import com.sect.mobile.shared.domain.repository.SECTRepositoryInterface
import com.sect.mobile.shared.network.realtime.MessagerieRealtimeService
import com.sect.mobile.shared.network.api.AppApi
import com.sect.mobile.shared.network.api.AuthApi
import com.sect.mobile.shared.network.api.SessionApi
import com.sect.mobile.shared.network.api.UserApi
import com.sect.mobile.shared.notification.PushSubscriptionManager
import com.sect.mobile.shared.platform.AndroidBiometricAuth
import com.sect.mobile.shared.platform.AndroidHttpClientFactory
import com.sect.mobile.shared.platform.AndroidNotificationService
import com.sect.mobile.shared.platform.AndroidTimeProvider
import com.sect.mobile.shared.platform.BiometricAuth
import com.sect.mobile.shared.platform.HttpClientFactory
import com.sect.mobile.shared.platform.NotificationService
import com.sect.mobile.shared.platform.TimeProvider
import com.sect.mobile.shared.cache.AndroidTokenCache
import io.ktor.client.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

/**
 * Android platform-specific Koin module.
 *
 * This module provides ONLY platform-specific singletons and Android ViewModels.
 * Shared DI (networkModule, dataModule, domainModule, presentationModule) is
 * loaded from sharedModules in SECTApplication.kt.
 *
 * Platform singletons provided:
 * - HttpClient (Ktor with OkHttp engine)
 * - TokenCache (EncryptedSharedPreferences)
 * - TimeProvider (System.currentTimeMillis)
 * - HttpClientFactory (OkHttp-based)
 * - NotificationService (FCM adapter)
 * - BiometricAuth (BiometricPrompt API 28+)
 * - PreferencesCache (DataStore<Preferences>)
 * - CoroutineScope (Main dispatcher + SupervisorJob)
 *
 * Load order:
 *   appModule (platform) → sharedModules (network → data → domain → presentation)
 */
val appModule = module {
    // ── Configuration ──
    single<String>(named("apiBaseUrl")) {
        "https://api.sect.ftci.fr"
    }

    // ── Platform-specific singletons ──

    single<HttpClientFactory> { AndroidHttpClientFactory() }

    // ⚠️ ATTENTION : AuthApi dépend de HttpClient → dépendance circulaire.
    // On ne peut pas faire get<AuthApi>() pendant la création de HttpClient.
    // Solution : résolution lazy via getKoin() dans le refreshHandler.
    single<HttpClient> {
        val factory = get<HttpClientFactory>()
        val tokenCache = get<TokenCache>()
        factory.create(
            baseUrl = get<String>(named("apiBaseUrl")),
            tokenProvider = { runBlocking { tokenCache.getAccessToken() } },
            refreshHandler = {
                try {
                    val rt = runBlocking { tokenCache.getRefreshToken() }
                    if (rt.isNotEmpty()) {
                        // Résolution lazy d'AuthApi pour éviter la dépendance circulaire
                        val apiAuthApi = getKoin().get<AuthApi>()
                        val dto = apiAuthApi.refresh(rt)
                        runBlocking {
                            tokenCache.saveAccessToken(dto.accessToken)
                            tokenCache.saveRefreshToken(dto.refreshToken)
                        }
                        dto.accessToken
                    } else ""
                } catch (_: Exception) { "" }
            }
        )
    }

    single<TokenCache> { AndroidTokenCache(androidContext()) }

    single<TimeProvider> { AndroidTimeProvider() }

    single<NotificationService> { AndroidNotificationService(androidContext() as android.app.Application) }

    single<BiometricAuth> { AndroidBiometricAuth(androidContext()) }

    single<PreferencesCache> { AndroidPreferencesCache(androidContext()) }

    single<CoroutineScope> { CoroutineScope(SupervisorJob() + Dispatchers.Main) }

    // ── Android ViewModels (depend on SECTRepositoryInterface, not SECTRepository) ──
    viewModel { AuthViewModel(get<SECTRepositoryInterface>(), get<PushSubscriptionManager>(), get<AppApi>()) } // SECT-MOBILE-RESTORE-2 : + update-check (distribution directe)
    // SECT-MOBILE-PARITY-P0 : paiement Wave (402 PAYMENT_REQUIRED au login)
    viewModel { PaiementViewModel(get<com.sect.mobile.shared.network.api.PaiementApi>()) }
    viewModel { DashboardViewModel(get<SECTRepositoryInterface>()) }
    viewModel { EpreuveViewModel(get<SECTRepositoryInterface>()) }
    viewModel { PassationViewModel(get<SECTRepositoryInterface>(), get<PushSubscriptionManager>(), get<SessionApi>()) } // SECT-MOBILE-PARITY-P0 : + photo d'identité pre-exam
    // SECT-MOBILE-PARITY-P0 : upload de documents de cours (enseignant, R2)
    viewModel { DocumentUploadViewModel(get<com.sect.mobile.shared.network.api.DocumentApi>()) }
    viewModel { MessagerieViewModel(get<SECTRepositoryInterface>(), get<PushSubscriptionManager>(), get()) }
    viewModel { ProfileViewModel(get<SECTRepositoryInterface>(), get<UserApi>()) } // SECT-ACCOUNT-SELF-DELETE-1 : + suppression self-service
    // ViewModels ajoutés (SECT-MOBILE-CI-FIX-1) : corrections, resultats, devoirs
    viewModel { CorrectionsViewModel(get<SECTRepositoryInterface>(), get<CorrectionSessionHolder>()) }
    viewModel { ResultatsViewModel(get<SECTRepositoryInterface>()) }
    viewModel { DevoirsViewModel(get<SECTRepositoryInterface>()) }
    // SECT-MOBILE-CORRECTION-1 : correction détail (notation + finalize + retourner)
    single { CorrectionSessionHolder() }
    viewModel { CorrectionDetailViewModel(get<SECTRepositoryInterface>(), get<CorrectionSessionHolder>()) }
    // SECT-MOBILE-PARITY-M2 : MessagerieRealtimeService
    single {
        MessagerieRealtimeService(
            client = get(),
            baseUrl = get<String>(named("apiBaseUrl")),
            tokenProvider = { runBlocking { get<com.sect.mobile.shared.cache.TokenCache>().getAccessToken() } }
        )
    }
}

// Helper for named qualifiers
private fun named(name: String) = org.koin.core.qualifier.named(name)
