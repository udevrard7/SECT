package com.sect.mobile.shared.network.api

import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.data.dto.AuthDto
import io.ktor.client.*

/**
 * SECT Network — Auth API Service
 *
 * Endpoints backend (backend/internal/transport/http/auth_handlers.go) :
 * - POST /api/auth/login → LoginResponseDto
 * - POST /api/auth/refresh → RefreshResponseDto
 * - POST /api/auth/logout → 204
 * - GET /api/auth/me → UserDto
 * - POST /api/auth/password-reset → 204
 * - POST /api/auth/password-reset/confirm → 204
 * - POST /api/auth/change-password → 204
 */
class AuthApi(private val client: HttpClient) {

    // ═══════════════════════════════════════════════════════════════
    // LOGIN / REFRESH / LOGOUT
    // ═══════════════════════════════════════════════════════════════

    suspend fun login(credentials: AuthDto.CredentialsDto): Result<AuthDto.LoginResponseDto> = client.postResult("/api/auth/login") {
        setBody(credentials)
    }.flatMap { it.getTyped(AuthDto.LoginResponseDto.serializer()) }

    suspend fun refresh(refreshToken: String): Result<AuthDto.RefreshResponseDto> = client.postResult("/api/auth/refresh") {
        setBody(mapOf("refreshToken" to refreshToken))
    }.flatMap { it.getTyped(AuthDto.RefreshResponseDto.serializer()) }

    suspend fun logout(refreshToken: String): Result<Unit> = client.postResult("/api/auth/logout") {
        setBody(mapOf("refreshToken" to refreshToken))
    }.map { _ -> Unit }

    // ═══════════════════════════════════════════════════════════════
    // USER PROFILE
    // ═══════════════════════════════════════════════════════════════

    suspend fun me(): Result<AuthDto.UserDto> = client.getResult("/api/auth/me")
        .flatMap { it.getTyped(AuthDto.UserDto.serializer()) }

    // ═══════════════════════════════════════════════════════════════
    // PASSWORD RESET
    // ═══════════════════════════════════════════════════════════════

    suspend fun requestPasswordReset(request: AuthDto.PasswordResetRequestDto): Result<Unit> = client.postResult("/api/auth/password-reset") {
        setBody(request)
    }.map { _ -> Unit }

    suspend fun confirmPasswordReset(request: AuthDto.PasswordResetConfirmDto): Result<Unit> = client.postResult("/api/auth/password-reset/confirm") {
        setBody(request)
    }.map { _ -> Unit }

    suspend fun changePassword(request: AuthDto.ChangePasswordDto): Result<Unit> = client.postResult("/api/auth/change-password") {
        setBody(request)
    }.map { _ -> Unit }
}