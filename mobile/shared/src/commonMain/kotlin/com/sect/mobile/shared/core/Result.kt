package com.sect.mobile.shared.core

/**
 * SECT Core — Result Monad (Kotlin Result wrapper)
 *
 * Alternative aux exceptions pour le contrôle de flux.
 * Utilisé dans tous les UseCases et Repository pour gérer succès/échec.
 *
 * Usage :
 * ```kotlin
 * val result = loginUseCase.execute(credentials)
 * when (result) {
 *     is Result.Success -> handleSuccess(result.value)
 *     is Result.Failure -> handleError(result.error)
 * }
 * ```
 */
sealed interface Result<out T> {
    /** Succès avec valeur */
    data class Success<out T>(val value: T) : Result<T>

    /** Échec avec erreur typée */
    data class Failure(val error: AppError) : Result<Nothing>

    /** Vérifie si succès */
    val isSuccess: Boolean
        get() = this is Success<*>

    /** Vérifie si échec */
    val isFailure: Boolean
        get() = this is Failure

    /** Extrait la valeur ou lance exception */
    fun getOrThrow(): T = when (this) {
        is Success -> value
        is Failure -> throw error.toException()
    }

    /** Extrait la valeur ou null */
    fun getOrNull(): T? = when (this) {
        is Success -> value
        is Failure -> null
    }

    /** Extrait l'erreur ou null */
    fun errorOrNull(): AppError? = when (this) {
        is Success -> null
        is Failure -> error
    }

    /** Map sur succès */
    fun <R> map(transform: (T) -> R): Result<R> = when (this) {
        is Success -> Success(transform(value))
        is Failure -> this
    }

    /** FlatMap sur succès */
    fun <R> flatMap(transform: (T) -> Result<R>): Result<R> = when (this) {
        is Success -> transform(value)
        is Failure -> this
    }

    /** Map sur échec */
    fun mapError(transform: (AppError) -> AppError): Result<T> = when (this) {
        is Success -> this
        is Failure -> Failure(transform(error))
    }

    /** Récupération d'erreur */
    fun recover(recovery: (AppError) -> Result<T>): Result<T> = when (this) {
        is Success -> this
        is Failure -> recovery(error)
    }

    /** Exécution side-effect sur succès */
    fun onSuccess(action: (T) -> Unit): Result<T> = when (this) {
        is Success -> { action(value); this }
        is Failure -> this
    }

    /** Exécution side-effect sur échec */
    fun onFailure(action: (AppError) -> Unit): Result<T> = when (this) {
        is Success -> this
        is Failure -> { action(error); this }
    }
}

// ═══════════════════════════════════════════════════════════════
// APP ERROR — Erreurs typées domaine
// ═══════════════════════════════════════════════════════════════

sealed interface AppError {
    /** Message utilisateur localisé */
    val userMessage: String

    /** Code technique pour logging/debug */
    val code: String

    /** Cause racine (optionnel) */
    val cause: Throwable? = null

    /** Convertit en Exception pour interop */
    fun toException(): Exception = AppException(this)

    /** Erreur réseau / connectivité */
    data class NetworkError(
        override val userMessage: String = "Problème de connexion. Vérifiez votre réseau.",
        override val code: String = "NETWORK_ERROR",
        override val cause: Throwable? = null,
        val isOffline: Boolean = false,
        val isTimeout: Boolean = false,
    ) : AppError

    /** Erreur serveur (5xx) */
    data class ServerError(
        override val userMessage: String = "Erreur serveur. Réessayez plus tard.",
        override val code: String = "SERVER_ERROR",
        override val cause: Throwable? = null,
        val statusCode: Int = 500,
        val responseBody: String? = null,
    ) : AppError

    /** Erreur authentification (401) */
    data class AuthError(
        override val userMessage: String = "Session expirée. Reconnectez-vous.",
        override val code: String = "AUTH_ERROR",
        override val cause: Throwable? = null,
        val requiresReauth: Boolean = true,
    ) : AppError

    /** Erreur autorisation (403) */
    data class ForbiddenError(
        override val userMessage: String = "Accès non autorisé.",
        override val code: String = "FORBIDDEN",
        override val cause: Throwable? = null,
    ) : AppError

    /** Erreur validation (400) */
    data class ValidationError(
        override val userMessage: String = "Données invalides.",
        override val code: String = "VALIDATION_ERROR",
        override val cause: Throwable? = null,
        val fieldErrors: Map<String, List<String>> = emptyMap(),
    ) : AppError

    /** Erreur non trouvée (404) */
    data class NotFoundError(
        override val userMessage: String = "Ressource introuvable.",
        override val code: String = "NOT_FOUND",
        override val cause: Throwable? = null,
        val resourceType: String? = null,
        val resourceId: String? = null,
    ) : AppError

    /** Erreur conflit (409) */
    data class ConflictError(
        override val userMessage: String = "Conflit : la ressource existe déjà.",
        override val code: String = "CONFLICT",
        override val cause: Throwable? = null,
    ) : AppError

    /** Erreur rate limit (429) */
    data class RateLimitError(
        override val userMessage: String = "Trop de requêtes. Patientez un instant.",
        override val code: String = "RATE_LIMIT",
        override val cause Throwable? = null,
        val retryAfterSeconds: Int = 60,
    ) : AppError

    /** Erreur cache / stockage local */
    data class CacheError(
        override val userMessage: String = "Erreur de stockage local.",
        override val code: String = "CACHE_ERROR",
        override val cause: Throwable? = null,
    ) : AppError

    /** Erreur sérialisation / parsing */
    data class SerializationError(
        override val userMessage: String = "Erreur de format de données.",
        override val code: String = "SERIALIZATION_ERROR",
        override val cause: Throwable? = null,
    ) : AppError

    /** Erreur inconnue / générique */
    data class UnknownError(
        override val userMessage: String = "Une erreur inattendue s'est produite.",
        override val code: String = "UNKNOWN_ERROR",
        override val cause: Throwable? = null,
    ) : AppError

    /** Erreur annulation (utilisateur a annulé) */
    data class CancelledError(
        override val userMessage: String = "Opération annulée.",
        override val code: String = "CANCELLED",
        override val cause: Throwable? = null,
    ) : AppError

    /** Erreur biométrique */
    data class BiometricError(
        override val userMessage: String = "Échec de l'authentification biométrique.",
        override val code: String = "BIOMETRIC_ERROR",
        override val cause: Throwable? = null,
        val type: BiometricErrorType = BiometricErrorType.Unknown,
    ) : AppError

    enum class BiometricErrorType {
        NotEnrolled, NotAvailable, LockedOut, PermanentLockout, UserCancel, SystemCancel, Timeout, Unknown
    }
}

/**
 * Exception wrapper pour interop Java/autres
 */
class AppException(val error: AppError) : Exception(error.userMessage, error.cause) {
    override fun toString(): String = "AppException(code=${error.code}, message=${error.userMessage})"
}

// ═══════════════════════════════════════════════════════════════
// EXTENSIONS — Helpers
// ═══════════════════════════════════════════════════════════════

/** Conversion depuis Throwable */
fun Throwable.toAppError(): AppError = when (this) {
    is java.io.IOException -> AppError.NetworkError(cause = this, isOffline = true)
    is java.net.SocketTimeoutException -> AppError.NetworkError(cause = this, isTimeout = true)
    is kotlinx.serialization.SerializationException -> AppError.SerializationError(cause = this)
    is AppException -> error
    else -> AppError.UnknownError(cause = this)
}

/** Conversion depuis Result Kotlin stdlib */
fun <T> kotlin.Result<T>.toAppResult(): Result<T> = when (this) {
    is kotlin.Result.Success -> Result.Success(value)
    is kotlin.Result.Failure -> Result.Failure(exception.toAppError())
}

/** Conversion vers Result Kotlin stdlib */
fun <T> Result<T>.toKotlinResult(): kotlin.Result<T> = when (this) {
    is Result.Success -> kotlin.Result.success(value)
    is Result.Failure -> kotlin.Result.failure(error.toException())
}