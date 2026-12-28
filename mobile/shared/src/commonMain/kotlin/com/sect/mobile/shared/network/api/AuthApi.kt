// SECT Mobile — Service API Auth (login, refresh, logout, password reset)
package com.sect.mobile.shared.network.api

import com.sect.mobile.shared.data.dto.*
import com.sect.mobile.shared.domain.model.PaymentRequiredException
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*

class AuthApi(private val client: HttpClient) {

    /**
     * Login avec email ou matricule.
     * POST /api/auth/login
     *
     * SECT-MOBILE-PARITY-P0 (paiement Wave) : quand un abonnement bloque la
     * connexion, le backend répond 402 PAYMENT_REQUIRED avec un body JSON
     * contenant abonnementId + reason (usecase/auth.go, MapDomainError).
     * On parse ce body et on lève [PaymentRequiredException] typée pour que
     * l'UI redirige vers l'écran de paiement Wave au lieu d'un message d'erreur
     * générique. Toute autre erreur HTTP est relancée telle quelle.
     */
    suspend fun login(credentials: CredentialsDto): AuthSessionDto {
        try {
            return client.post("/api/auth/login") {
                setBody(credentials)
            }.body()
        } catch (e: ClientRequestException) {
            if (e.response.status.value == 402) {
                val dto = PaymentRequiredErrorDto.parse(e.response.bodyAsText())
                if (dto != null && dto.abonnementId.isNotEmpty()) {
                    throw PaymentRequiredException(
                        abonnementId = dto.abonnementId,
                        reason = dto.reason.ifEmpty { "pending" },
                    )
                }
            }
            throw e
        }
    }

    /**
     * Rafraîchir le JWT access token.
     * POST /api/auth/refresh
     */
    suspend fun refresh(refreshToken: String): AuthSessionDto {
        return client.post("/api/auth/refresh") {
            setBody(mapOf("refreshToken" to refreshToken))
        }.body()
    }

    /**
     * Logout (révoque le refresh token).
     * POST /api/auth/logout
     */
    suspend fun logout(refreshToken: String) {
        client.post("/api/auth/logout") {
            setBody(mapOf("refreshToken" to refreshToken))
        }
    }

    /**
     * Demander un reset de mot de passe.
     * POST /api/auth/password-reset
     */
    suspend fun requestPasswordReset(email: String) {
        client.post("/api/auth/password-reset") {
            setBody(mapOf("email" to email))
        }
    }

    /**
     * Confirmer le reset de mot de passe.
     * POST /api/auth/password-reset/confirm
     */
    suspend fun confirmPasswordReset(token: String, newPassword: String) {
        client.post("/api/auth/password-reset/confirm") {
            setBody(mapOf("token" to token, "newPassword" to newPassword))
        }
    }

    /**
     * Changer le mot de passe (utilisateur connecté).
     * POST /api/auth/change-password
     */
    suspend fun changePassword(currentPassword: String, newPassword: String) {
        client.post("/api/auth/change-password") {
            setBody(mapOf("currentPassword" to currentPassword, "newPassword" to newPassword))
        }
    }

    /**
     * Obtenir l'utilisateur courant.
     * GET /api/me
     */
    suspend fun me(): UserDto {
        return client.get("/api/me").body()
    }

    /**
     * Vérifier un token d'invitation.
     * GET /api/invitations/verify?token=...
     */
    suspend fun verifyInvitation(token: String): Map<String, String> {
        return client.get("/api/invitations/verify") {
            parameter("token", token)
        }.body()
    }

    /**
     * Accepter une invitation.
     * POST /api/invitations/accept
     */
    suspend fun acceptInvitation(token: String, password: String, name: String): AuthSessionDto {
        return client.post("/api/invitations/accept") {
            setBody(mapOf("token" to token, "password" to password, "name" to name))
        }.body()
    }
}
