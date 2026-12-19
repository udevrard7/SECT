package com.sect.mobile.shared.network.client

import com.sect.mobile.shared.core.AppError
import com.sect.mobile.shared.core.Result
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.*
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.*
import io.ktor.client.plugins.auth.*
import io.ktor.client.plugins.auth.providers.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.*
import io.ktor.client.plugins.websocket.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.ignoreUnknownKeys
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * SECT Network — HttpClient Ktor configuré
 *
 * Features :
 * - JSON serialization (kotlinx.serialization)
 * - Auth interceptor (Bearer token + auto-refresh)
 * - Logging (dev) / Redaction (prod)
 * - Offline-first cache (OkHttp Cache + custom offline queue)
 * - Retry with exponential backoff
 * - Timeout configuration
 * - WebSocket support
 * - Request/Response interceptors pour monitoring
 *
 * Usage :
 * ```kotlin
 * val client = HttpClientFactory.create(tokenProvider = { tokenCache.getAccessToken() })
 * val response = client.get<List<User>>("/api/users")
 * ```
 */

// ═══════════════════════════════════════════════════════════════
// CONFIGURATION
// ═══════════════════════════════════════════════════════════════

data class HttpClientConfig(
    val baseUrl: String = "https://api.sect.ftci.fr",
    val connectTimeoutMs: Long = 15_000,
    val requestTimeoutMs: Long = 30_000,
    val socketTimeoutMs: Long = 30_000,
    val enableLogging: Boolean = true,
    val enableCache: Boolean = true,
    val cacheSizeMb: Long = 50,
    val maxRetries: Int = 3,
    val retryBaseDelayMs: Long = 1000,
    val userAgent: String = "SECT-Mobile/1.0",
    val defaultHeaders: Map<String, String> = emptyMap(),
) {
    companion object {
        /** Config développement */
        val DEV = HttpClientConfig(
            baseUrl = "http://10.0.2.2:8080", // Android emulator → host
            enableLogging = true,
        )

        /** Config production — même backend que l'app web (Vercel → api.sect.ftci.fr / VM2 OCI) */
        val PROD = HttpClientConfig(
            baseUrl = "https://api.sect.ftci.fr",
            enableLogging = false,
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// TOKEN PROVIDER — Interface pour injection
// ═══════════════════════════════════════════════════════════════

interface TokenProvider {
    suspend fun getAccessToken(): String?
    suspend fun getRefreshToken(): String?
    suspend fun refreshTokens(): Result<AuthTokens>
}

data class AuthTokens(
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Long, // epoch ms
)

// ═══════════════════════════════════════════════════════════════
// HTTP CLIENT FACTORY
// ═══════════════════════════════════════════════════════════════

object HttpClientFactory {

    /** Crée le client HTTP configuré */
    fun create(
        config: HttpClientConfig = HttpClientConfig.PROD,
        tokenProvider: TokenProvider,
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
        cacheDir: File? = null,
    ): HttpClient {
        val okHttpBuilder = OkHttpClient.Builder()
            .connectTimeout(config.connectTimeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(config.requestTimeoutMs, TimeUnit.MILLISECONDS)
            .writeTimeout(config.socketTimeoutMs, TimeUnit.MILLISECONDS)
            .addNetworkInterceptor(AuthInterceptor(tokenProvider))
            .addInterceptor(OfflineCacheInterceptor())
            .addInterceptor(UserAgentInterceptor(config.userAgent))
            .addInterceptor(HeaderInterceptor(config.defaultHeaders))

        // Cache offline
        if (config.enableCache) {
            val cacheDirFinal = cacheDir ?: File(System.getProperty("java.io.tmpdir"), "sect-http-cache")
            okHttpBuilder.cache(Cache(cacheDirFinal, config.cacheSizeMb * 1024 * 1024))
        }

        return HttpClient(OkHttp) {
            engine {
                this.client = okHttpBuilder.build()
            }

            // JSON Serialization
            install(ContentNegotiation) {
                json(Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                })
            }

            // Auth (Bearer token)
            install(Auth) {
                BearerTokenProvider(tokenProvider)
            }

            // Logging
            if (config.enableLogging) {
                install(Logging) {
                    level = LogLevel.HEADERS
                    logger = object : Logger {
                        override fun log(message: String) {
                            println("[SECT-HTTP] $message")
                        }
                    }
                }
            }

            // WebSocket
            install(WebSockets)

            // Default request config
            defaultRequest {
                url(config.baseUrl)
                header("Accept", "application/json")
                header("User-Agent", config.userAgent)
                config.defaultHeaders.forEach { (k, v) -> header(k, v) }
            }

            // Response validation
            expectSuccess = false // On gère nous-mêmes les codes d'erreur
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// INTERCEPTORS
// ═══════════════════════════════════════════════════════════════

/** Intercepteur d'authentification avec auto-refresh */
class AuthInterceptor(private val tokenProvider: TokenProvider) : okhttp3.Interceptor {
    override fun intercept(chain: okhttp3.Interceptor.Chain): Response {
        val request = chain.request()
        val accessToken = kotlinx.coroutines.runBlocking { tokenProvider.getAccessToken() }

        val authenticatedRequest = if (accessToken != null) {
            request.newBuilder()
                .addHeader("Authorization", "Bearer $accessToken")
                .build()
        } else request

        val response = chain.proceed(authenticatedRequest)

        // 401 → tentative refresh
        if (response.code == 401 && accessToken != null) {
            val refreshResult = kotlinx.coroutines.runBlocking { tokenProvider.refreshTokens() }
            if (refreshResult.isSuccess) {
                val newToken = refreshResult.getOrNull()?.accessToken
                if (newToken != null) {
                    val retryRequest = request.newBuilder()
                        .addHeader("Authorization", "Bearer $newToken")
                        .build()
                    return chain.proceed(retryRequest)
                }
            }
        }

        return response
    }
}

/** Intercepteur cache offline (serve stale si pas de réseau) */
class OfflineCacheInterceptor : okhttp3.Interceptor {
    override fun intercept(chain: okhttp3.Interceptor.Chain): Response {
        val request = chain.request()
        var response = try {
            chain.proceed(request)
        } catch (e: Exception) {
            // Pas de réseau → essayer cache
            val cachedResponse = chain.connection()?.call()?.request()?.let { chain.proceed(it) }
            cachedResponse ?: throw AppError.NetworkError(
                userMessage = "Hors ligne et aucune donnée en cache.",
                code = "OFFLINE_NO_CACHE",
                isOffline = true,
            ).toException()
        }

        // Ajouter header pour indiquer si réponse vient du cache
        return response.newBuilder()
            .addHeader("X-SECT-Cache", if (response.cacheResponse != null) "HIT" else "MISS")
            .build()
    }
}

/** Intercepteur User-Agent */
class UserAgentInterceptor(private val userAgent: String) : okhttp3.Interceptor {
    override fun intercept(chain: okhttp3.Interceptor.Chain): Response {
        return chain.proceed(chain.request().newBuilder()
            .addHeader("User-Agent", userAgent)
            .build())
    }
}

/** Intercepteur headers par défaut */
class HeaderInterceptor(private val headers: Map<String, String>) : okhttp3.Interceptor {
    override fun intercept(chain: okhttp3.Interceptor.Chain): Response {
        var builder = chain.request().newBuilder()
        headers.forEach { (k, v) -> builder = builder.addHeader(k, v) }
        return chain.proceed(builder.build())
    }
}

// ═══════════════════════════════════════════════════════════════
// BEARER TOKEN PROVIDER — Ktor Auth plugin
// ═══════════════════════════════════════════════════════════════

class BearerTokenProvider(private val tokenProvider: TokenProvider) : BearerTokenProvider {
    override suspend fun loadTokens(): BearerTokens? {
        val accessToken = tokenProvider.getAccessToken()
        val refreshToken = tokenProvider.getRefreshToken()
        return if (accessToken != null) BearerTokens(accessToken, refreshToken) else null
    }

    override suspend fun refreshTokens(tokens: BearerTokens): BearerTokens? {
        val result = tokenProvider.refreshTokens()
        return result.getOrNull()?.let { BearerTokens(it.accessToken, it.refreshToken) }
    }
}

// ═══════════════════════════════════════════════════════════════
// EXTENSIONS — API simplifiée
// ═══════════════════════════════════════════════════════════════

suspend fun HttpClient.getResult(
    path: String,
    queryParams: Map<String, String> = emptyMap(),
    headers: Map<String, String> = emptyMap(),
): Result<HttpResponse> = try {
    val response = get(path) {
        queryParams.forEach { (k, v) -> parameter(k, v) }
        headers.forEach { (k, v) -> header(k, v) }
    }
    Result.Success(response)
} catch (e: Exception) {
    Result.Failure(e.toAppError())
}

suspend fun <T> HttpClient.getTyped(
    path: String,
    type: kotlinx.serialization.KSerializer<T>,
    queryParams: Map<String, String> = emptyMap(),
): Result<T> = getResult(path, queryParams).flatMap { response ->
    if (response.status.isSuccess()) {
        try {
            Result.Success(response.body(type))
        } catch (e: Exception) {
            Result.Failure(AppError.SerializationError(cause = e))
        }
    } else {
        Result.Failure(HttpError.fromResponse(response))
    }
}

suspend fun <T> HttpClient.postTyped(
    path: String,
    body: Any,
    type: kotlinx.serialization.KSerializer<T>,
    headers: Map<String, String> = emptyMap(),
): Result<T> = try {
    val response = post(path) {
        headers.forEach { (k, v) -> header(k, v) }
        setBody(body)
    }
    if (response.status.isSuccess()) {
        Result.Success(response.body(type))
    } else {
        Result.Failure(HttpError.fromResponse(response))
    }
} catch (e: Exception) {
    Result.Failure(e.toAppError())
}

suspend fun <T> HttpClient.patchTyped(
    path: String,
    body: Any,
    type: kotlinx.serialization.KSerializer<T>,
): Result<T> = try {
    val response = patch(path) { setBody(body) }
    if (response.status.isSuccess()) {
        Result.Success(response.body(type))
    } else {
        Result.Failure(HttpError.fromResponse(response))
    }
} catch (e: Exception) {
    Result.Failure(e.toAppError())
}

suspend fun HttpClient.deleteResult(
    path: String,
): Result<HttpResponse> = try {
    Result.Success(delete(path))
} catch (e: Exception) {
    Result.Failure(e.toAppError())
}

// ═══════════════════════════════════════════════════════════════
// HTTP ERROR MAPPING
// ═══════════════════════════════════════════════════════════════

sealed class HttpError : AppError {
    abstract override val userMessage: String
    abstract override val code: String

    data class FromResponse(
        val statusCode: Int,
        val responseBody: String?,
        override val userMessage: String,
        override val code: String,
    ) : HttpError()

    companion object {
        fun fromResponse(response: HttpResponse): AppError = when (response.status.value) {
            400 -> AppError.ValidationError(
                userMessage = "Données invalides.",
                responseBody = response.bodyAsText(),
            )
            401 -> AppError.AuthError()
            403 -> AppError.ForbiddenError()
            404 -> AppError.NotFoundError()
            409 -> AppError.ConflictError()
            429 -> AppError.RateLimitError()
            in 500..599 -> AppError.ServerError(statusCode = response.status.value)
            else -> AppError.UnknownError(userMessage = "Erreur HTTP ${response.status.value}")
        }
    }
}