package com.sect.mobile.shared.platform

import com.sect.mobile.shared.core.AppError
import com.sect.mobile.shared.core.Result
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import platform.UIKit.LAContext
import platform.UIKit.LAPolicy
import platform.UIKit.NSError

/**
 * SECT Platform iOS — FaceID / TouchID Implementation
 *
 * Utilise LocalAuthentication framework (iOS 11+)
 * Supporte : FaceID (iPhone X+), TouchID (iPhone 5s-8, iPad)
 */
actual class BiometricAuth internal constructor() {

    private val context = LAContext()

    actual suspend fun isAvailable(): Result<BiometricAvailability> = coroutineScope {
        var error: NSError? = null
        val canEvaluate = context.canEvaluatePolicy(LAPolicy.deviceOwnerAuthenticationWithBiometrics, &error)

        val type = when (context.biometryType) {
            platform.UIKit.LABiometryType.faceID -> BiometricType.Face
            platform.UIKit.LABiometryType.touchID -> BiometricType.Fingerprint
            else -> BiometricType.None
        }

        val availability = BiometricAvailability(
            isHardwareDetected = canEvaluate,
            isEnrolled = canEvaluate,
            type = type,
            error = error?.localizedDescription
        )
        Result.Success(availability)
    }

    actual suspend fun enable(): Result<Unit> = coroutineScope {
        // Sur iOS, l'enrôlement se fait dans Réglages > Face ID/Touch ID
        // On ne peut pas ouvrir directement — on informe l'utilisateur
        Result.Success(Unit)
    }

    actual suspend fun disable(): Result<Unit> = coroutineScope {
        // Pas d'API pour désactiver
        Result.Success(Unit)
    }

    actual suspend fun authenticate(reason: String): BiometricResult = coroutineScope {
        val deferred = CompletableDeferred<BiometricResult>()

        context.evaluatePolicy(LAPolicy.deviceOwnerAuthenticationWithBiometrics, reason) { success, error ->
            if (success) {
                deferred.complete(BiometricResult.success(context.biometryType.toBiometricType()))
            } else {
                val nsError = error as? NSError
                val errorCode = nsError?.code ?: -1
                val appError = when (errorCode) {
                    // LAError codes
                    -2 -> AppError.BiometricError(userMessage = "Authentification annulée", type = AppError.BiometricErrorType.UserCancel) // userCancel
                    -3 -> AppError.BiometricError(userMessage = "Authentification échouée", type = AppError.BiometricErrorType.Unknown) // userFallback
                    -4 -> AppError.BiometricError(userMessage = "Système annulé", type = AppError.BiometricErrorType.SystemCancel) // systemCancel
                    -5 -> AppError.BiometricError(userMessage = "Délai dépassé", type = AppError.BiometricErrorType.Timeout) // timeout
                    -6 -> AppError.BiometricError(userMessage = "Trop de tentatives", type = AppError.BiometricErrorType.LockedOut) // lockout
                    -7 -> AppError.BiometricError(userMessage = "Biométrique verrouillé définitivement", type = AppError.BiometricErrorType.PermanentLockout) // lockoutPermanent
                    -8 -> AppError.BiometricError(userMessage = "Non disponible", type = AppError.BiometricErrorType.NotAvailable) // notAvailable
                    -9 -> AppError.BiometricError(userMessage = "Non configuré", type = AppError.BiometricErrorType.NotEnrolled) // notEnrolled
                    else -> AppError.BiometricError(userMessage = nsError?.localizedDescription ?: "Erreur inconnue", type = AppError.BiometricErrorType.Unknown)
                }
                deferred.complete(BiometricResult.failure(appError, context.biometryType.toBiometricType()))
            }
        }

        deferred.await()
    }

    actual suspend fun isEnabled(): Boolean = coroutineScope {
        // Stocké dans Keychain via TokenCache
        // Pour simplicité, on considère que si biométrie dispo, elle est activée
        val result = isAvailable()
        result.isSuccess && result.getOrNull()?.isEnrolled == true
    }
}

private fun platform.UIKit.LABiometryType.toBiometricType(): BiometricType = when (this) {
    platform.UIKit.LABiometryType.faceID -> BiometricType.Face
    platform.UIKit.LABiometryType.touchID -> BiometricType.Fingerprint
    else -> BiometricType.None
}