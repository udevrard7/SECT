package com.sect.mobile.shared.data.dto

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/**
 * SECT Data — Auth DTOs (1:1 avec backend JSON)
 *
 * Backend endpoints :
 * - POST /api/auth/login → { accessToken, refreshToken, expiresAt, user }
 * - POST /api/auth/refresh → { accessToken, refreshToken, expiresAt }
 * - POST /api/auth/logout → 204
 * - GET /api/auth/me → { user }
 * - POST /api/auth/password-reset → 204
 * - POST /api/auth/password-reset/confirm → 204
 * - POST /api/auth/change-password → 204
 */

// ═══════════════════════════════════════════════════════════════
// REQUEST DTOs
// ═══════════════════════════════════════════════════════════════

@Serializable
data class CredentialsDto(
    val identifier: String,  // email ou matricule
    val password: String,
)

@Serializable
data class PasswordResetRequestDto(val email: String)

@Serializable
data class PasswordResetConfirmDto(
    val token: String,
    val newPassword: String,
)

@Serializable
data class ChangePasswordDto(
    val currentPassword: String,
    val newPassword: String,
)

// ═══════════════════════════════════════════════════════════════
// RESPONSE DTOs
// ═══════════════════════════════════════════════════════════════

@Serializable
data class LoginResponseDto(
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Instant,
    val refreshExpiresAt: Instant?,
    val tokenType: String = "Bearer",
    val user: UserDto,
)

@Serializable
data class RefreshResponseDto(
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Instant,
    val refreshExpiresAt: Instant?,
    val tokenType: String = "Bearer",
)

@Serializable
data class UserDto(
    val id: String,
    val email: String,
    val name: String,
    val role: String,
    val etablissementId: String?,
    val filiereId: String?,
    val image: String?,
    val actif: Boolean,
    val derniereConnexion: Instant?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val matricule: String?,
    val mustChangePwd: Boolean,
    val niveau: String?,
)

// ═══════════════════════════════════════════════════════════════
// MAPPERS EXTENSIONS
// ═══════════════════════════════════════════════════════════════

import com.sect.mobile.shared.domain.model.AuthSession
import com.sect.mobile.shared.domain.model.User
import com.sect.mobile.shared.domain.model.UserRole
import com.sect.mobile.shared.domain.model.NiveauEtude

fun LoginResponseDto.toDomain(): AuthSession = AuthSession(
    accessToken = accessToken,
    refreshToken = refreshToken,
    expiresAt = expiresAt,
    refreshExpiresAt = refreshExpiresAt ?: expiresAt.plusSeconds(7 * 24 * 3600), // 7 jours default
    tokenType = tokenType,
)

fun RefreshResponseDto.toDomain(): AuthSession = AuthSession(
    accessToken = accessToken,
    refreshToken = refreshToken,
    expiresAt = expiresAt,
    refreshExpiresAt = refreshExpiresAt ?: expiresAt.plusSeconds(7 * 24 * 3600),
    tokenType = tokenType,
)

fun UserDto.toDomain(): User = User(
    id = id,
    email = email,
    name = name,
    role = UserRole.fromBackend(role),
    etablissementId = etablissementId,
    filiereId = filiereId,
    image = image,
    actif = actif,
    derniereConnexion = derniereConnexion,
    createdAt = createdAt,
    updatedAt = updatedAt,
    matricule = matricule,
    mustChangePwd = mustChangePwd,
    niveau = niveau?.let { NiveauEtude.fromBackend(it) },
)