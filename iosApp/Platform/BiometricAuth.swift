//
//  BiometricAuth.swift
//  SECT iOS
//

import Foundation
import LocalAuthentication
import shared

final class BiometricAuth: BiometricAuthProtocol {
    private let context = LAContext()
    private let policy: LAPolicy = .deviceOwnerAuthenticationWithBiometrics
    
    func isAvailable() async -> BiometricAvailability {
        var error: NSError?
        let canEvaluate = context.canEvaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, error: &error)
        
        let biometryType = context.biometryType
        let type: BiometricType = {
            switch biometryType {
            case .faceID: return .face
            case .touchID: return .fingerprint
            case .none: return .none
            @unknown default: return .none
            }
        }()
        
        let availability = BiometricAvailability(
            isHardwareDetected: canEvaluate,
            isEnrolled: canEvaluate,
            type: type,
            error: error?.localizedDescription
        )
        
        return availability
    }
    
    func enable() async -> Result<KotlinUnit, Error> {
        // On iOS, enrollment happens in Settings app
        // We just guide the user there
        if let settingsUrl = URL(string: UIApplication.openSettingsURLString) {
            await UIApplication.shared.open(settingsUrl)
        }
        return .success(KotlinUnit())
    }
    
    func disable() async -> Result<KotlinUnit, Error> {
        // Biometric can't be disabled programmatically on iOS
        // User manages in Settings
        return .success(KotlinUnit())
    }
    
    func authenticate(reason: String) async -> BiometricResult {
        do {
            let success = try await context.evaluatePolicy(policy, localizedReason: reason)
            let type: BiometricType = {
                switch context.biometryType {
                case .faceID: return .face
                case .touchID: return .fingerprint
                case .none: return .none
                @unknown default: return .none
                }
            }()
            return BiometricResult(success: success, error: nil, type: type)
        } catch let error as LAError {
            let appError: AppError = mapLAError(error)
            let type: BiometricType = {
                switch context.biometryType {
                case .faceID: return .face
                case .touchID: return .fingerprint
                default: return .none
                }
            }()
            return BiometricResult(success: false, error: appError, type: type)
        } catch {
            return BiometricResult(
                success: false,
                error: AppError.UnknownError(message: error.localizedDescription),
                type: .none
            )
        }
    }
    
    func isEnabled() async -> Bool {
        let prefs = UserDefaults.standard
        return prefs.bool(forKey: "sect_biometric_enabled")
    }
    
    private func mapLAError(_ error: LAError) -> AppError {
        let type: BiometricErrorType
        let message: String
        
        switch error.code {
        case .userCancel:
            type = .userCancel
            message = "Authentification annulée par l'utilisateur"
        case .userFallback:
            type = .userCancel
            message = "Utilisateur a choisi le code d'accès"
        case .systemCancel:
            type = .systemCancel
            message = "Système a annulé l'authentification"
        case .passcodeNotSet:
            type = .notAvailable
            message = "Aucun code d'accès configuré"
        case .biometryNotAvailable:
            type = .notAvailable
            message = "Biométrie non disponible sur cet appareil"
        case .biometryNotEnrolled:
            type = .notEnrolled
            message = "Aucune biométrie configurée"
        case .biometryLockout:
            type = .lockedOut
            message = "Trop de tentatives échouées. Réessayez plus tard."
        case .biometryLockoutPermanent:
            type = .permanentLockout
            message = "Biométrie verrouillée définitivement. Utilisez le code d'accès."
        case .appCancel:
            type = .systemCancel
            message = "Application a annulé"
        case .invalidContext:
            type = .unknown
            message = "Contexte invalide"
        case .notInteractive:
            type = .unknown
            message = "Non interactif"
        @unknown default:
            type = .unknown
            message = "Erreur inconnue: \(error.localizedDescription)"
        }
        
        return AppError.BiometricError(message: message, type: type)
    }
}