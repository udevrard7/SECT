package com.sect.mobile.shared.data.repository

import com.sect.mobile.shared.cache.TokenCache
import com.sect.mobile.shared.core.AppError
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.safeExecute
import com.sect.mobile.shared.data.dto.AuthDto
import com.sect.mobile.shared.data.mapper.AuthMapper
import com.sect.mobile.shared.domain.model.AuthSession
import com.sect.mobile.shared.domain.model.User
import com.sect.mobile.shared.domain.repository.AuthRepository
import com.sect.mobile.shared.network.api.AuthApi
import kotlinx.coroutines.runCatching

/**
 * SECT Data — Auth Repository Implementation
 *
 * Orchestre : API calls → DTOs → Mappers → Domain Models → TokenCache
 * Gère : Offline queue, Token refresh automatique, Biometric flags
 */
class AuthRepositoryImpl(
    private val authApi: AuthApi,
    private val tokenCache: TokenCache,
) : AuthRepository {

    // ═══════════════════════════════════════════════════════════════
    // LOGIN / SESSION
    // ═══════════════════════════════════════════════════════════════

    override suspend fun login(identifier: String, password: String): Result<AuthSession> = safeExecute {
        val credentials = AuthDto.CredentialsDto(identifier, password)
        val response = authApi.login(credentials)
        val session = response.toDomain()
        tokenCache.saveSession(session.accessToken, session.refreshToken, session.expiresAt)
        session
    }

    override suspend fun refreshToken(): Result<AuthSession> = safeExecute {
        val refreshToken = tokenCache.getRefreshToken()
            ?: throw AppError.AuthError(userMessage = "Aucun refresh token", code = "NO_REFRESH_TOKEN")

        val response = authApi.refresh(refreshToken)
        val session = response.toDomain()
        tokenCache.saveSession(session.accessToken, session.refreshToken, session.expiresAt)
        session
    }

    override suspend fun logout(): Result<Unit> = safeExecute {
        val refreshToken = tokenCache.getRefreshToken()
        // Appel serveur (best effort) puis nettoyage local
        if (refreshToken != null) {
            runCatching { authApi.logout(refreshToken) }
        }
        tokenCache.clear()
    }

    override suspend fun isAuthenticated(): Boolean = tokenCache.isAuthenticated()

    override suspend fun getCurrentUser(): Result<User> = safeExecute {
        val response = authApi.me()
        response.toDomain()
    }

    // ═══════════════════════════════════════════════════════════════
    // PASSWORD RESET
    // ═══════════════════════════════════════════════════════════════

    override suspend fun requestPasswordReset(email: String): Result<Unit> = safeExecute {
        authApi.requestPasswordReset(AuthDto.PasswordResetRequestDto(email))
    }

    override suspend fun confirmPasswordReset(token: String, newPassword: String): Result<Unit> = safeExecute {
        authApi.confirmPasswordReset(AuthDto.PasswordResetConfirmDto(token, newPassword))
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> = safeExecute {
        authApi.changePassword(AuthDto.ChangePasswordDto(currentPassword, newPassword))
    }

    // ═══════════════════════════════════════════════════════════════
    // BIOMETRIC
    // ═══════════════════════════════════════════════════════════════

    override suspend fun enableBiometric(): Result<Unit> = safeExecute {
        tokenCache.setBiometricEnabled(true)
    }

    override suspend fun disableBiometric(): Result<Unit> = safeExecute {
        tokenCache.setBiometricEnabled(false)
    }

    override suspend fun isBiometricEnabled(): Boolean = tokenCache.isBiometricEnabled()
}