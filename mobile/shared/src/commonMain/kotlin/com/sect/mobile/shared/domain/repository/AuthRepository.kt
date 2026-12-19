package com.sect.mobile.shared.domain.repository

import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.domain.model.AuthSession
import com.sect.mobile.shared.domain.model.User

/**
 * SECT Domain — Auth Repository Interface
 *
 * Contrat pour l'authentification (implémenté dans data/repository/AuthRepositoryImpl).
 * Utilisé par les UseCases → ViewModels.
 */
interface AuthRepository {

    /** Login email/password ou matricule */
    suspend fun login(identifier: String, password: String): Result<AuthSession>

    /** Refresh access token via refresh token */
    suspend fun refreshToken(): Result<AuthSession>

    /** Logout (invalide refresh token serveur + nettoie local) */
    suspend fun logout(): Result<Unit>

    /** Vérifie si session locale valide */
    suspend fun isAuthenticated(): Boolean

    /** Récupère l'utilisateur courant (depuis cache ou API) */
    suspend fun getCurrentUser(): Result<User>

    /** Demande réinitialisation mot de passe (email) */
    suspend fun requestPasswordReset(email: String): Result<Unit>

    /** Confirme réinitialisation avec token reçu par email */
    suspend fun confirmPasswordReset(token: String, newPassword: String): Result<Unit>

    /** Change mot de passe (utilisateur connecté) */
    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit>

    /** Active biométrique pour cet utilisateur */
    suspend fun enableBiometric(): Result<Unit>

    /** Désactive biométrique */
    suspend fun disableBiometric(): Result<Unit>

    /** Vérifie si biométrique activé */
    suspend fun isBiometricEnabled(): Boolean
}