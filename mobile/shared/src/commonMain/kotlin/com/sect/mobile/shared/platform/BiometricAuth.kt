package com.sect.mobile.shared.platform

import com.sect.mobile.shared.core.AppError
import com.sect.mobile.shared.core.Result

/**
 * SECT Platform — Biometric Authentication (expect/actual)
 *
 * Interface unifiée pour FaceID (iOS) / BiometricPrompt (Android).
 * Utilisé pour : Login rapide, Validation actions sensibles, Setup sécurité.
 */

// ═══════════════════════════════════════════════════════════════
// COMMON INTERFACE & TYPES
// ═══════════════════════════════════════════════════════════════

expect class BiometricAuth internal constructor() {
    /** Vérifie si biométrique disponible et configuré */
    suspend fun isAvailable(): Result<BiometricAvailability>

    /** Active le biométrique (enrôlement guidé) */
    suspend fun enable(): Result<Unit>

    /** Désactive le biométrique */
    suspend fun disable(): Result<Unit>

    /** Authentifie l'utilisateur */
    suspend fun authenticate(reason: String): BiometricResult

    /** Vérifie si biométrique est activé pour cet utilisateur */
    suspend fun isEnabled(): Boolean
}

data class BiometricAvailability(
    val isHardwareDetected: Boolean,
    val isEnrolled: Boolean,
    val type: BiometricType,
    val error: String? = null,
)

enum class BiometricType {
    Face,      // FaceID / Face Recognition
    Fingerprint, // Fingerprint / TouchID
    None,
}

data class BiometricResult(
    val success: Boolean,
    val error: AppError? = null,
    val type: BiometricType = BiometricType.None,
) {
    companion object {
        fun success(type: BiometricType) = BiometricResult(true, type = type)
        fun failure(error: AppError, type: BiometricType = BiometricType.None) = BiometricResult(false, error, type)
    }
}

// ═══════════════════════════════════════════════════════════════
// BIOMETRIC AUTH USE CASE — Wrapper haut niveau
// ═══════════════════════════════════════════════════════════════

class BiometricAuthUseCase @Inject constructor(
    private val biometricAuth: BiometricAuth,
) {
    /** Authentification complète avec fallback */
    suspend fun authenticateWithFallback(reason: String): Result<BiometricResult> {
        val availability = biometricAuth.isAvailable()
        return when (availability) {
            is Result.Success -> {
                if (!availability.value.isEnrolled) {
                    Result.Failure(AppError.BiometricError(
                        userMessage = "Aucune biométrie configurée. Allez dans les paramètres.",
                        type = AppError.BiometricErrorType.NotEnrolled,
                    ))
                } else if (!availability.value.isHardwareDetected) {
                    Result.Failure(AppError.BiometricError(
                        userMessage = "Matériel biométrique non détecté.",
                        type = AppError.BiometricErrorType.NotAvailable,
                    ))
                } else {
                    Result.Success(biometricAuth.authenticate(reason))
                }
            }
            is Result.Failure -> Result.Failure(availability.error)
        }
    }

    /** Setup guidé (onboarding) */
    suspend fun setup(): Result<Unit> = biometricAuth.enable()

    /** Vérification rapide dispo */
    suspend fun quickCheck(): Result<BiometricAvailability> = biometricAuth.isAvailable()
}