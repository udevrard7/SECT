package com.sect.mobile.shared.cache

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.sect.mobile.shared.domain.model.AuthSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.datetime.Clock

/**
 * SECT Cache Android — TokenCache avec EncryptedSharedPreferences
 *
 * Sécurité : Clé master dans Android Keystore (hardware-backed si dispo).
 * Chiffrement : AES256-GCM pour valeurs, AES256-SIV pour clés.
 */
actual class TokenCache internal constructor(
    private val context: Context,
) {

    private val prefs: SharedPreferences by lazy {
        val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        EncryptedSharedPreferences.create(
            "sect_auth_tokens",
            masterKeyAlias,
            context,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    private val ACCESS_TOKEN_KEY = "access_token"
    private val REFRESH_TOKEN_KEY = "refresh_token"
    private val EXPIRES_AT_KEY = "expires_at"
    private val REFRESH_EXPIRES_AT_KEY = "refresh_expires_at"
    private val BIOMETRIC_ENABLED_KEY = "biometric_enabled"

    private val _authStateFlow = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
    actual val authStateFlow: StateFlow<AuthState> = _authStateFlow

    init {
        // Initialiser state flow au démarrage
        refreshAuthState()
    }

    // ═══════════════════════════════════════════════════════════════
    // TOKENS
    // ═══════════════════════════════════════════════════════════════

    actual suspend fun saveSession(accessToken: String, refreshToken: String, expiresAt: Instant) = withContext(Dispatchers.IO) {
        prefs.edit()
            .putString(ACCESS_TOKEN_KEY, accessToken)
            .putString(REFRESH_TOKEN_KEY, refreshToken)
            .putLong(EXPIRES_AT_KEY, expiresAt.epochMilliseconds)
            .putLong(REFRESH_EXPIRES_AT_KEY, expiresAt.plusSeconds(7 * 24 * 3600).epochMilliseconds) // 7 jours default
            .apply()
        refreshAuthState()
    }

    actual suspend fun getAccessToken(): String? = withContext(Dispatchers.IO) {
        val token = prefs.getString(ACCESS_TOKEN_KEY, null)
        val expiresAt = prefs.getLong(EXPIRES_AT_KEY, 0)
        if (token != null && expiresAt > Clock.System.now().epochMilliseconds) {
            token
        } else {
            null // Expiré
        }
    }

    actual suspend fun getRefreshToken(): String? = withContext(Dispatchers.IO) {
        val token = prefs.getString(REFRESH_TOKEN_KEY, null)
        val expiresAt = prefs.getLong(REFRESH_EXPIRES_AT_KEY, 0)
        if (token != null && expiresAt > Clock.System.now().epochMilliseconds) {
            token
        } else {
            null
        }
    }

    actual suspend fun isAuthenticated(): Boolean = withContext(Dispatchers.IO) {
        val accessToken = prefs.getString(ACCESS_TOKEN_KEY, null)
        val expiresAt = prefs.getLong(EXPIRES_AT_KEY, 0)
        accessToken != null && expiresAt > Clock.System.now().epochMilliseconds
    }

    actual suspend fun clear() = withContext(Dispatchers.IO) {
        prefs.edit().clear().apply()
        refreshAuthState()
    }

    // ═══════════════════════════════════════════════════════════════
    // BIOMETRIC
    // ═══════════════════════════════════════════════════════════════

    actual suspend fun setBiometricEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        prefs.edit().putBoolean(BIOMETRIC_ENABLED_KEY, enabled).apply()
    }

    actual suspend fun isBiometricEnabled(): Boolean = withContext(Dispatchers.IO) {
        prefs.getBoolean(BIOMETRIC_ENABLED_KEY, false)
    }

    // ═══════════════════════════════════════════════════════════════
    // HELPERS
    // ═══════════════════════════════════════════════════════════════

    private fun refreshAuthState() {
        val authenticated = isAuthenticatedSync()
        _authStateFlow.value = if (authenticated) {
            val session = AuthSession(
                accessToken = prefs.getString(ACCESS_TOKEN_KEY, "") ?: "",
                refreshToken = prefs.getString(REFRESH_TOKEN_KEY, "") ?: "",
                expiresAt = Instant.ofEpochMilliseconds(prefs.getLong(EXPIRES_AT_KEY, 0)),
                refreshExpiresAt = Instant.ofEpochMilliseconds(prefs.getLong(REFRESH_EXPIRES_AT_KEY, 0)),
            )
            AuthState.Authenticated(session)
        } else {
            AuthState.Unauthenticated
        }
    }

    private fun isAuthenticatedSync(): Boolean {
        val accessToken = prefs.getString(ACCESS_TOKEN_KEY, null)
        val expiresAt = prefs.getLong(EXPIRES_AT_KEY, 0)
        return accessToken != null && expiresAt > Clock.System.now().epochMilliseconds
    }
}