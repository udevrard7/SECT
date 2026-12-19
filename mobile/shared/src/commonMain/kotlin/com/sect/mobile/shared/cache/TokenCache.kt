package com.sect.mobile.shared.cache

import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.domain.model.AuthSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * SECT Cache — Token Cache Interface (expect/actual)
 *
 * Stockage sécurisé : Access Token, Refresh Token, Expiration, Biometric flag.
 * Android → EncryptedSharedPreferences
 * iOS → Keychain
 * Desktop/JVM → Encrypted file (SQLCipher) ou Keychain
 */

expect class TokenCache internal constructor() {

    // ═══════════════════════════════════════════════════════════════
    // TOKENS
    // ═══════════════════════════════════════════════════════════════

    /** Sauvegarde session complète */
    suspend fun saveSession(accessToken: String, refreshToken: String, expiresAt: kotlinx.datetime.Instant)

    /** Récupère access token (null si expiré ou absent) */
    suspend fun getAccessToken(): String?

    /** Récupère refresh token */
    suspend fun getRefreshToken(): String?

    /** Vérifie si tokens valides (non expirés) */
    suspend fun isAuthenticated(): Boolean

    /** Nettoie tous les tokens (logout) */
    suspend fun clear()

    // ═══════════════════════════════════════════════════════════════
    // BIOMETRIC FLAG
    // ═══════════════════════════════════════════════════════════════

    /** Active/désactive biométrique pour cet utilisateur */
    suspend fun setBiometricEnabled(enabled: Boolean)

    /** Vérifie si biométrique activé */
    suspend fun isBiometricEnabled(): Boolean

    // ═══════════════════════════════════════════════════════════════
    // STATE FLOW (pour UI réactive)
    // ═══════════════════════════════════════════════════════════════

    val authStateFlow: StateFlow<AuthState>
}

sealed interface AuthState {
    data class Authenticated(val session: AuthSession) : AuthState
    object Unauthenticated : AuthState
}