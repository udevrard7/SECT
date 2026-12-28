package com.sect.mobile.shared.di

import com.sect.mobile.shared.network.api.*
import com.sect.mobile.shared.network.api.ExamPrepApi
import io.ktor.client.*
import org.koin.dsl.module

/**
 * Koin module for network layer: HttpClient + API services.
 *
 * Platform-specific engines are provided by PlatformModule.
 * The HttpClient singleton must be provided by the platform module
 * before this module is loaded.
 *
 * Load order: platformModule → networkModule → dataModule → domainModule
 */
val networkModule = module {
    single<AuthApi> { AuthApi(get()) }
    single<UserApi> { UserApi(get()) }
    single<EpreuveApi> { EpreuveApi(get()) }
    single<SessionApi> { SessionApi(get()) }
    single<MessagerieApi> { MessagerieApi(get()) }
    single { PushApi(get()) }
    single<StatsApi> { StatsApi(get()) }
    single<ResultatsApi> { ResultatsApi(get()) }
    single<DevoirApi> { DevoirApi(get()) }
    single<CorrectionApi> { CorrectionApi(get()) }
    // SECT-EXAMPREP-CONTRACT-1 : API ExamPrep (28 endpoints)
    single<ExamPrepApi> { ExamPrepApi(get()) }
    // SECT-MOBILE-RESTORE-2 : version de l'app (distribution directe, update-check)
    single<AppApi> { AppApi(get()) }
    // SECT-MOBILE-PARITY-P0 : paiement Wave (GeniusPay) — routes publiques
    single<PaiementApi> { PaiementApi(get()) }
    // SECT-MOBILE-PARITY-P0 : upload de documents de cours (multipart, R2 côté serveur)
    single<DocumentApi> { DocumentApi(get()) }
}
