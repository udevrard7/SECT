package com.sect.mobile.shared.platform

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.sect.mobile.shared.core.AppError
import com.sect.mobile.shared.core.Result
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope

/**
 * SECT Platform Android — BiometricPrompt Implementation
 *
 * Utilise BiometricPrompt API (Android 9+ / API 28+)
 * Supporte : Fingerprint, Face Recognition, Iris
 */
actual class BiometricAuth internal constructor(
    private val context: Context,
    private val activity: FragmentActivity,
) {

    private val executor = ContextCompat.getMainExecutor(context)

    actual suspend fun isAvailable(): Result<BiometricAvailability> = coroutineScope {
        val manager = BiometricManager.from(context)
        val canAuthenticate = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)

        val type = when {
            manager.canAuthenticate(BiometricManager.Authenticators.DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS -> {
                // Fallback device credential
                BiometricType.None
            }
            hasFaceHardware() -> BiometricType.Face
            else -> BiometricType.Fingerprint
        }

        val availability = BiometricAvailability(
            isHardwareDetected = canAuthenticate == BiometricManager.BIOMETRIC_SUCCESS,
            isEnrolled = canAuthenticate == BiometricManager.BIOMETRIC_SUCCESS,
            type = type,
            error = when (canAuthenticate) {
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "Aucun matériel biométrique"
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "Aucune biométrie enregistrée"
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "Matériel temporairement indisponible"
                BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> "Mise à jour sécurité requise"
                BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> "Non supporté sur cet appareil"
                else -> null
            }
        )
        Result.Success(availability)
    }

    actual suspend fun enable(): Result<Unit> = coroutineScope {
        // Sur Android, l'enrôlement se fait dans les paramètres système
        // On guide l'utilisateur vers les paramètres
        val intent = android.content.Intent(android.provider.Settings.ACTION_BIOMETRIC_ENROLL)
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        Result.Success(Unit)
    }

    actual suspend fun disable(): Result<Unit> = coroutineScope {
        // Pas d'API pour désactiver — l'utilisateur gère dans les paramètres
        Result.Success(Unit)
    }

    actual suspend fun authenticate(reason: String): BiometricResult = coroutineScope {
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Authentification SECT")
            .setSubtitle(reason)
            .setNegativeButtonText("Annuler")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()

        val deferred = CompletableDeferred<BiometricResult>()

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                deferred.complete(BiometricResult.success(detectBiometricType(result)))
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                val error = when (errorCode) {
                    BiometricPrompt.ERROR_USER_CANCELED -> AppError.BiometricError(
                        userMessage = "Authentification annulée",
                        type = AppError.BiometricErrorType.UserCancel,
                    )
                    BiometricPrompt.ERROR_TIMEOUT -> AppError.BiometricError(
                        userMessage = "Délai d'attente dépassé",
                        type = AppError.BiometricErrorType.Timeout,
                    )
                    BiometricPrompt.ERROR_LOCKOUT -> AppError.BiometricError(
                        userMessage = "Trop de tentatives. Réessayez plus tard.",
                        type = AppError.BiometricErrorType.LockedOut,
                    )
                    BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> AppError.BiometricError(
                        userMessage = "Biométrique verrouillé. Utilisez le code PIN.",
                        type = AppError.BiometricErrorType.PermanentLockout,
                    )
                    else -> AppError.BiometricError(
                        userMessage = "Erreur: $errString",
                        type = AppError.BiometricErrorType.Unknown,
                    )
                }
                deferred.complete(BiometricResult.failure(error))
            }

            override fun onAuthenticationFailed() {
                deferred.complete(BiometricResult.failure(
                    AppError.BiometricError(
                        userMessage = "Authentification échouée",
                        type = AppError.BiometricErrorType.Unknown,
                    )
                ))
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        prompt.authenticate(promptInfo)

        deferred.await()
    }

    actual suspend fun isEnabled(): Boolean = coroutineScope {
        val prefs = context.getSharedPreferences("sect_biometric", Context.MODE_PRIVATE)
        prefs.getBoolean("enabled", false)
    }

    private fun hasFaceHardware(): Boolean {
        // Heuristique : devices récents avec Face Unlock
        return android.os.Build.VERSION.SDK_INT >= 29 && context.packageManager.hasSystemFeature("android.hardware.biometrics.face")
    }

    private fun detectBiometricType(result: BiometricPrompt.AuthenticationResult): BiometricType {
        val authType = result.authenticationType
        return when {
            authType and BiometricManager.Authenticators.BIOMETRIC_STRONG != 0 -> {
                if (hasFaceHardware()) BiometricType.Face else BiometricType.Fingerprint
            }
            else -> BiometricType.Fingerprint
        }
    }
}