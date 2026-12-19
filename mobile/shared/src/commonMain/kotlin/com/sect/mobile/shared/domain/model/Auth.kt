package com.sect.mobile.shared.domain.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

/**
 * SECT Domain — Auth Models (Pure Kotlin, no framework deps)
 *
 * Mappés depuis DTOs via AuthMapper.
 */

@Serializable
data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Instant,        // Expiration access token
    val refreshExpiresAt: Instant, // Expiration refresh token
    val tokenType: String = "Bearer",
) {
    /** True si access token expire dans < 5 min */
    val isNearExpiry: Boolean
        get() = expiresAt < Instant.now().plusSeconds(300)

    /** Durée restante en ms */
    val expiresInMs: Long
        get() = (expiresAt.epochMilliseconds - Instant.now().epochMilliseconds).coerceAtLeast(0)
}

@Serializable
data class User(
    val id: String,
    val email: String,
    val name: String,
    val role: UserRole,
    val etablissementId: String?,
    val filiereId: String?,
    val image: String?,
    val actif: Boolean,
    val derniereConnexion: Instant?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val matricule: String?,
    val mustChangePwd: Boolean,
    val niveau: NiveauEtude?,
    // Computed
    val displayName: String
        get() = name.split(" ").firstOrNull() ?: name
    val initials: String
        get() = name.split(" ").map { it.first().uppercaseChar() }.take(2).joinToString("")
)

enum class UserRole(val backendValue: String) {
    ADMIN("ADMIN"),
    RESPONSABLE("RESPONSABLE"),
    ENSEIGNANT("ENSEIGNANT"),
    ETUDIANT("ETUDIANT"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromBackend(value: String): UserRole = values().firstOrNull { it.backendValue == value } ?: UNKNOWN
    }
}

enum class NiveauEtude(val backendValue: String) {
    L1("L1"), L2("L2"), L3("L3"), M1("M1"), M2("M2"), DOCTORAT("DOCTORAT"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromBackend(value: String): NiveauEtude = values().firstOrNull { it.backendValue == value } ?: UNKNOWN
    }
}

// ═══════════════════════════════════════════════════════════════
// AUTH STATE — Pour ViewModel UI State
// ═══════════════════════════════════════════════════════════════

sealed interface AuthState {
    /** Non connecté — écran login */
    data class Unauthenticated(
        val lastError: String? = null,
        val rememberMe: Boolean = false,
    ) : AuthState

    /** En cours d'authentification */
    object Authenticating : AuthState

    /** Connecté avec session valide */
    data class Authenticated(
        val user: User,
        val session: AuthSession,
    ) : AuthState

    /** Redirection vers web (ADMIN/RESPONSABLE) */
    data class RedirectToWeb(
        val userName: String,
        val role: String,
    ) : AuthState

    /** Nécessite changement mot de passe (1er login / reset) */
    data class RequiresPasswordChange(
        val user: User,
        val session: AuthSession,
    ) : AuthState

    /** Nécessite setup biométrique */
    object RequiresBiometricSetup : AuthState

    /** Erreur affichable */
    data class Error(
        val message: String,
        val recoverable: Boolean = true,
    ) : AuthState
}