package com.sect.mobile.shared.di

import com.sect.mobile.shared.cache.TokenCache
import com.sect.mobile.shared.data.repository.AuthRepositoryImpl
import com.sect.mobile.shared.data.repository.ExamPrepRepositoryImpl
import com.sect.mobile.shared.data.repository.MessagerieRepositoryImpl
import com.sect.mobile.shared.data.repository.SECTRepositoryImpl
import com.sect.mobile.shared.domain.repository.AuthRepository
import com.sect.mobile.shared.domain.repository.ExamPrepRepository
import com.sect.mobile.shared.domain.repository.MessagerieRepository
import com.sect.mobile.shared.domain.repository.SECTRepositoryInterface
import com.sect.mobile.shared.network.api.*
import org.koin.dsl.module

/**
 * Koin module for data layer (Repositories, API Services, Cache).
 *
 * Repositories implémentent les interfaces du domaine.
 * API Services wrappent le HttpClient.
 * TokenCache gère le stockage sécurisé des tokens.
 */
val dataModule = module {
    // ── Token Cache (expect/actual) ──
    single<TokenCache> { createTokenCache() }

    // ── API Services ──
    single<AuthApi> { AuthApi(get()) }
    single<UserApi> { UserApi(get()) }
    single<EpreuveApi> { EpreuveApi(get()) }
    single<SessionApi> { SessionApi(get()) }
    single<MessagerieApi> { MessagerieApi(get()) }
    single<StatsApi> { StatsApi(get()) }
    single<ResultatsApi> { ResultatsApi(get()) }
    single<DevoirApi> { DevoirApi(get()) }
    single<CorrectionApi> { CorrectionApi(get()) }
    single<ExamPrepApi> { ExamPrepApi(get()) }
    single<PushApi> { PushApi(get()) }

    // ── Repositories ──
    single<AuthRepository> { AuthRepositoryImpl(
        authApi = get(),
        tokenCache = get(),
    ) }

    single<ExamPrepRepository> { ExamPrepRepositoryImpl(
        examPrepApi = get(),
        tokenCache = get(),
    ) }

    single<MessagerieRepository> { MessagerieRepositoryImpl(
        messagerieApi = get(),
        tokenCache = get(),
    ) }

    single<SECTRepositoryInterface> { SECTRepositoryImpl(
        authApi = get(),
        userApi = get(),
        epreuveApi = get(),
        sessionApi = get(),
        messagerieApi = get(),
        statsApi = get(),
        resultatsApi = get(),
        devoirApi = get(),
        correctionApi = get(),
        uploadApi = get(),
        paiementApi = get(),
        tokenCache = get(),
    ) }
}

// Factory pour TokenCache (expect/actual)
expect fun createTokenCache(): TokenCache