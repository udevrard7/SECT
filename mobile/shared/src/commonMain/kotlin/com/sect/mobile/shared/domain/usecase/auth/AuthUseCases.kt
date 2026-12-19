package com.sect.mobile.shared.domain.usecase.auth

import com.sect.mobile.shared.core.AppError
import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.AuthSession
import com.sect.mobile.shared.domain.model.User
import com.sect.mobile.shared.domain.repository.AuthRepository

/**
 * SECT Domain — Auth UseCases
 *
 * Chaque UseCase = une action métier unique, testable, réutilisable.
 * Architecture : ViewModel → UseCase → Repository → API/Cache
 */

// ═══════════════════════════════════════════════════════════════
// PARAMS
// ═══════════════════════════════════════════════════════════════

data class LoginParams(
    val identifier: String,
    val password: String,
    val rememberMe: Boolean = false,
)

data class RequestPasswordResetParams(val email: String)
data class ConfirmPasswordResetParams(val token: String, val newPassword: String)
data class ChangePasswordParams(val currentPassword: String, val newPassword: String)

// ═══════════════════════════════════════════════════════════════
// RESULT WRAPPER
// ═══════════════════════════════════════════════════════════════

data class AuthResult(
    val session: AuthSession,
    val user: User,
)

// ═══════════════════════════════════════════════════════════════
// USE CASES
// ═══════════════════════════════════════════════════════════════

/** Login email/password ou matricule */
class LoginUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) : UseCase<LoginParams, AuthResult>() {
    override suspend fun execute(params: LoginParams): Result<AuthResult> = safeExecute {
        val session = authRepository.login(params.identifier, params.password).getOrThrow()
        val user = authRepository.getCurrentUser().getOrThrow()
        AuthResult(session, user)
    }
}

/** Refresh access token (auto, transparent) */
class RefreshTokenUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) : UseCase<NoParams, AuthSession>() {
    override suspend fun execute(params: NoParams): Result<AuthSession> = safeExecute {
        authRepository.refreshToken().getOrThrow()
    }
}

/** Logout (local + serveur best-effort) */
class LogoutUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) : UseCase<NoParams, Unit>() {
    override suspend fun execute(params: NoParams): Result<Unit> = safeExecute {
        authRepository.logout().getOrThrow()
    }
}

/** Récupère utilisateur courant */
class GetCurrentUserUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) : UseCase<NoParams, User>() {
    override suspend fun execute(params: NoParams): Result<User> = safeExecute {
        authRepository.getCurrentUser().getOrThrow()
    }
}

/** Restaure session au démarrage (cold start) */
class RestoreSessionUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) : UseCase<NoParams, AuthResult>() {
    override suspend fun execute(params: NoParams): Result<AuthResult> = safeExecute {
        if (!authRepository.isAuthenticated()) {
            throw AppError.AuthError(userMessage = "Aucune session valide", code = "NO_SESSION")
        }
        val session = authRepository.refreshToken().getOrThrow()
        val user = authRepository.getCurrentUser().getOrThrow()
        AuthResult(session, user)
    }
}

/** Demande réinitialisation mot de passe (email) */
class RequestPasswordResetUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) : UseCase<RequestPasswordResetParams, Unit>() {
    override suspend fun execute(params: RequestPasswordResetParams): Result<Unit> = safeExecute {
        authRepository.requestPasswordReset(params.email).getOrThrow()
    }
}

/** Confirme réinitialisation avec token email */
class ConfirmPasswordResetUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) : UseCase<ConfirmPasswordResetParams, Unit>() {
    override suspend fun execute(params: ConfirmPasswordResetParams): Result<Unit> = safeExecute {
        authRepository.confirmPasswordReset(params.token, params.newPassword).getOrThrow()
    }
}

/** Change mot de passe (utilisateur connecté) */
class ChangePasswordUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) : UseCase<ChangePasswordParams, Unit>() {
    override suspend fun execute(params: ChangePasswordParams): Result<Unit> = safeExecute {
        authRepository.changePassword(params.currentPassword, params.newPassword).getOrThrow()
    }
}

/** Active biométrique */
class EnableBiometricUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) : UseCase<NoParams, Unit>() {
    override suspend fun execute(params: NoParams): Result<Unit> = safeExecute {
        authRepository.enableBiometric().getOrThrow()
    }
}

/** Désactive biométrique */
class DisableBiometricUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) : UseCase<NoParams, Unit>() {
    override suspend fun execute(params: NoParams): Result<Unit> = safeExecute {
        authRepository.disableBiometric().getOrThrow()
    }
}

/** Vérifie si biométrique activé */
class IsBiometricEnabledUseCase @Inject constructor(
    private val authRepository: AuthRepository,
) : UseCase<NoParams, Boolean>() {
    override suspend fun execute(params: NoParams): Result<Boolean> = safeExecute {
        authRepository.isBiometricEnabled()
    }
}

/** Authentification biométrique + session */
class BiometricAuthUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val biometricAuth: com.sect.mobile.shared.platform.BiometricAuth,
) : UseCase<NoParams, AuthResult>() {
    override suspend fun execute(params: NoParams): Result<AuthResult> = safeExecute {
        val authResult = biometricAuth.authenticate("Connexion SECT")
        if (!authResult.success) throw authResult.error ?: AppError.BiometricError()
        val session = authRepository.refreshToken().getOrThrow()
        val user = authRepository.getCurrentUser().getOrThrow()
        AuthResult(session, user)
    }

    suspend fun setup(): Result<Unit> = safeExecute {
        biometricAuth.enable()
    }
}