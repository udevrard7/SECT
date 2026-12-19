package com.sect.mobile.shared.cache

import com.sect.mobile.shared.domain.model.AuthSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.datetime.Clock
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Security.*

/**
 * SECT Cache iOS — TokenCache avec Keychain Services
 *
 * Sécurité : Stockage dans iOS Keychain (Secure Enclave si dispo).
 * Accessible : AfterFirstUnlockThisDeviceOnly (pas de sync iCloud).
 */
actual class TokenCache internal constructor() {

    private val SERVICE = "com.sect.mobile.auth"
    private val ACCESS_TOKEN_KEY = "access_token"
    private val REFRESH_TOKEN_KEY = "refresh_token"
    private val EXPIRES_AT_KEY = "expires_at"
    private val REFRESH_EXPIRES_AT_KEY = "refresh_expires_at"
    private val BIOMETRIC_ENABLED_KEY = "biometric_enabled"

    private val _authStateFlow = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
    actual val authStateFlow: StateFlow<AuthState> = _authStateFlow

    init {
        refreshAuthState()
    }

    // ═══════════════════════════════════════════════════════════════
    // KEYCHAIN HELPERS
    // ═══════════════════════════════════════════════════════════════

    private fun setKeychainValue(account: String, value: String) {
        val data = value.toByteArray().toNSData()
        val query = mutableMapOf<String, Any>(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to SERVICE,
            kSecAttrAccount to account,
            kSecValueData to data,
            kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
        )
        // Delete existing
        SecItemDelete(query as CFDictionary)
        // Add new
        SecItemAdd(query as CFDictionary, null)
    }

    private fun getKeychainValue(account: String): String? {
        val query = mutableMapOf<String, Any>(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to SERVICE,
            kSecAttrAccount to account,
            kSecReturnData to true,
            kSecMatchLimit to kSecMatchLimitOne,
        )
        var result: Any? = null
        val status = SecItemCopyMatching(query as CFDictionary, &result)
        if (status == errSecSuccess) {
            val data = result as NSData
            return String(data.toByteArray())
        }
        return null
    }

    private fun deleteKeychainValue(account: String) {
        val query = mutableMapOf<String, Any>(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to SERVICE,
            kSecAttrAccount to account,
        )
        SecItemDelete(query as CFDictionary)
    }

    private fun setKeychainLong(account: String, value: Long) {
        setKeychainValue(account, value.toString())
    }

    private fun getKeychainLong(account: String): Long? {
        return getKeychainValue(account)?.toLongOrNull()
    }

    // ═══════════════════════════════════════════════════════════════
    // TOKENS
    // ═══════════════════════════════════════════════════════════════

    actual suspend fun saveSession(accessToken: String, refreshToken: String, expiresAt: Instant) = withContext(Dispatchers.IO) {
        setKeychainValue(ACCESS_TOKEN_KEY, accessToken)
        setKeychainValue(REFRESH_TOKEN_KEY, refreshToken)
        setKeychainLong(EXPIRES_AT_KEY, expiresAt.epochMilliseconds)
        setKeychainLong(REFRESH_EXPIRES_AT_KEY, expiresAt.plusSeconds(7 * 24 * 3600).epochMilliseconds)
        refreshAuthState()
    }

    actual suspend fun getAccessToken(): String? = withContext(Dispatchers.IO) {
        val token = getKeychainValue(ACCESS_TOKEN_KEY)
        val expiresAt = getKeychainLong(EXPIRES_AT_KEY) ?: 0
        if (token != null && expiresAt > Clock.System.now().epochMilliseconds) {
            token
        } else {
            null
        }
    }

    actual suspend fun getRefreshToken(): String? = withContext(Dispatchers.IO) {
        val token = getKeychainValue(REFRESH_TOKEN_KEY)
        val expiresAt = getKeychainLong(REFRESH_EXPIRES_AT_KEY) ?: 0
        if (token != null && expiresAt > Clock.System.now().epochMilliseconds) {
            token
        } else {
            null
        }
    }

    actual suspend fun isAuthenticated(): Boolean = withContext(Dispatchers.IO) {
        val token = getKeychainValue(ACCESS_TOKEN_KEY)
        val expiresAt = getKeychainLong(EXPIRES_AT_KEY) ?: 0
        token != null && expiresAt > Clock.System.now().epochMilliseconds
    }

    actual suspend fun clear() = withContext(Dispatchers.IO) {
        deleteKeychainValue(ACCESS_TOKEN_KEY)
        deleteKeychainValue(REFRESH_TOKEN_KEY)
        deleteKeychainValue(EXPIRES_AT_KEY)
        deleteKeychainValue(REFRESH_EXPIRES_AT_KEY)
        refreshAuthState()
    }

    // ══════════════════════════════════════════════════════════════
    // BIOMETRIC
    // ══════════════════════════════════════════════════════════════

    actual suspend fun setBiometricEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        if (enabled) {
            setKeychainValue(BIOMETRIC_ENABLED_KEY, "true")
        } else {
            deleteKeychainValue(BIOMETRIC_ENABLED_KEY)
        }
    }

    actual suspend fun isBiometricEnabled(): Boolean = withContext(Dispatchers.IO) {
        getKeychainValue(BIOMETRIC_ENABLED_KEY) == "true"
    }

    // ══════════════════════════════════════════════════════════════
    // HELPERS
    // ══════════════════════════════════════════════════════════════

    private fun refreshAuthState() {
        val authenticated = isAuthenticatedSync()
        _authStateFlow.value = if (authenticated) {
            val session = AuthSession(
                accessToken = getKeychainValue(ACCESS_TOKEN_KEY) ?: "",
                refreshToken = getKeychainValue(REFRESH_TOKEN_KEY) ?: "",
                expiresAt = Instant.ofEpochMilliseconds(getKeychainLong(EXPIRES_AT_KEY) ?: 0),
                refreshExpiresAt = Instant.ofEpochMilliseconds(getKeychainLong(REFRESH_EXPIRES_AT_KEY) ?: 0),
            )
            AuthState.Authenticated(session)
        } else {
            AuthState.Unauthenticated
        }
    }

    private fun isAuthenticatedSync(): Boolean {
        val token = getKeychainValue(ACCESS_TOKEN_KEY)
        val expiresAt = getKeychainLong(EXPIRES_AT_KEY) ?: 0
        return token != null && expiresAt > Clock.System.now().epochMilliseconds
    }
}