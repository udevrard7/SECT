package com.sect.mobile.shared.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * SECT Core — UseCase Base (Command Pattern)
 *
 * Encapsule la logique métier, gère threading, erreurs, cancellation.
 * Chaque UseCase = une action métier unique, testable, réutilisable.
 *
 * Architecture :
 * ViewModel → UseCase → Repository → API/Cache
 *
 * Usage :
 * ```kotlin
 * class LoginUseCase @Inject constructor(
 *     private val authRepository: AuthRepository
 * ) : UseCase<AuthSession, LoginParams>() {
 *     override suspend fun execute(params: LoginParams): Result<AuthSession> =
 *         safeExecute { authRepository.login(params.identifier, params.password) }
 * }
 * ```
 */

// ═══════════════════════════════════════════════════════════════
// PARAMS & RESULT — Types de base
// ═══════════════════════════════════════════════════════════════

/** Marqueur pour UseCase sans paramètre */
data class NoParams()

/** Marqueur pour UseCase sans retour (void) */
data class UnitResult()

// ═══════════════════════════════════════════════════════════════
// USE CASE BASE
// ═══════════════════════════════════════════════════════════════

/**
 * UseCase de base avec gestion d'erreur, threading, logging.
 *
 * @param P Type des paramètres d'entrée (NoParams si aucun)
 * @param R Type de résultat (UnitResult si void)
 */
abstract class UseCase<in P, out R> {

    /** Dispatcher par défaut (IO pour réseau/DB) */
    protected val defaultDispatcher = Dispatchers.IO

    /** Exécute le use case avec paramètres */
    abstract suspend fun execute(params: P): Result<R>

    /** Exécute avec dispatcher custom */
    final suspend fun executeOn(params: P, dispatcher: CoroutineDispatcher = defaultDispatcher): Result<R> =
        withContext(dispatcher) { execute(params) }

    /** Wrapper sécurisé : catch toutes exceptions → Result.Failure */
    protected final suspend fun <T> safeExecute(block: suspend () -> T): Result<T> =
        try {
            Result.Success(block())
        } catch (e: Throwable) {
            Result.Failure(e.toAppError())
        }

    /** Wrapper pour Result existant */
    protected final suspend fun <T> safeResult(block: suspend () -> Result<T>): Result<T> =
        try {
            block()
        } catch (e: Throwable) {
            Result.Failure(e.toAppError())
        }

    /** Combine plusieurs use cases en séquence (stop à la première erreur) */
    protected final suspend fun <A, B> sequence(
        first: suspend () -> Result<A>,
        second: suspend (A) -> Result<B>
    ): Result<B> = first().flatMap { second(it) }

    /** Combine en parallèle (tous doivent réussir) */
    protected final suspend fun <A, B, C> parallel(
        first: suspend () -> Result<A>,
        second: suspend () -> Result<B>,
        combine: (A, B) -> C
    ): Result<C> = kotlinx.coroutines.coroutineScope {
        val (res1, res2) = kotlinx.coroutines.awaitAll(
            kotlinx.coroutines.async { first() },
            kotlinx.coroutines.async { second() }
        )
        res1.flatMap { a -> res2.map { b -> combine(a, b) } }
    }

    /** Retry avec backoff exponentiel */
    protected final suspend fun <T> withRetry(
        maxAttempts: Int = 3,
        baseDelayMs: Long = 1000,
        block: suspend () -> Result<T>
    ): Result<T> {
        var attempt = 0
        var lastError: AppError? = null
        while (attempt < maxAttempts) {
            val result = safeExecute { block() }
            if (result.isSuccess) return result
            lastError = result.errorOrNull()
            attempt++
            if (attempt < maxAttempts) {
                val delay = baseDelayMs * (2.0.pow(attempt - 1)).toLong()
                kotlinx.coroutines.delay(delay)
            }
        }
        return Result.Failure(lastError ?: AppError.UnknownError())
    }

    /** Timeout global */
    protected final suspend fun <T> withTimeout(
        timeoutMs: Long,
        block: suspend () -> Result<T>
    ): Result<T> = kotlinx.coroutines.withTimeoutOrNull(timeoutMs) {
        block()
    } ?: Result.Failure(AppError.NetworkError(
        userMessage = "Délai d'attente dépassé.",
        code = "TIMEOUT",
        isTimeout = true,
    ))
}

/**
 * UseCase sans paramètre
 */
abstract class ParameterlessUseCase<out R> : UseCase<NoParams, R>() {
    final override suspend fun execute(params: NoParams): Result<R> = execute()

    abstract suspend fun execute(): Result<R>
}

/**
 * UseCase avec paramètre unique (simplification)
 */
abstract class SingleParamUseCase<in P, out R> : UseCase<P, R>()

// ═══════════════════════════════════════════════════════════════
// USE CASE FACTORY — Pour injection Koin
// ═══════════════════════════════════════════════════════════════

/**
 * Factory pour créer des UseCases avec paramètres runtime (ex: IDs)
 * Utile quand le use case a besoin de contexte dynamique.
 */
interface UseCaseFactory<in P, out R> {
    fun create(params: P): UseCase<P, R>
}

// ═══════════════════════════════════════════════════════════════
// EXTENSIONS — Flow/StateFlow integration
// ═══════════════════════════════════════════════════════════════

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * Extension pour convertir Flow<Result<T>> en Flow<T> + error handling
 */
fun <T> Flow<Result<T>>.onEachResult(
    onSuccess: suspend (T) -> Unit = {},
    onFailure: suspend (AppError) -> Unit = {},
): Flow<T> = this
    .catch { e -> emit(Result.Failure(e.toAppError())) }
    .map { result ->
        when (result) {
            is Result.Success -> {
                onSuccess(result.value)
                result.value
            }
            is Result.Failure -> {
                onFailure(result.error)
                throw result.error.toException()
            }
        }
    }

// ═══════════════════════════════════════════════════════════════
// PAGINATION — Support listes paginées
// ═══════════════════════════════════════════════════════════════

data class PageParams(
    val page: Int = 1,
    val limit: Int = 20,
) {
    companion object {
        val DEFAULT = PageParams()
    }
}

data class PagedResult<T>(
    val items: List<T>,
    val page: Int,
    val limit: Int,
    val total: Int,
    val totalPages: Int,
) {
    val hasNextPage: Boolean
        get() = page < totalPages

    val hasPreviousPage: Boolean
        get() = page > 1

    val isEmpty: Boolean
        get() = items.isEmpty()

    val isLastPage: Boolean
        get() = !hasNextPage
}

/**
 * UseCase pour listes paginées
 */
abstract class PagedUseCase<in P, out T> : UseCase<P, PagedResult<T>>() {
    abstract suspend fun loadPage(params: P, pageParams: PageParams): Result<PagedResult<T>>

    final override suspend fun execute(params: P): Result<PagedResult<T>> =
        loadPage(params, PageParams.DEFAULT)
}