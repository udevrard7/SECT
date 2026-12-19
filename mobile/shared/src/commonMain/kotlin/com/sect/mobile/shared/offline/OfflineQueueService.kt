// SECT Mobile — File d'attente hors-ligne (offline-first)
// Stocke les actions API qui ont échoué par manque de réseau et les rejoue
// automatiquement à la reconnexion.
package com.sect.mobile.shared.offline

import kotlinx.serialization.Serializable

/**
 * Action API en attente d'exécution (stockée hors-ligne).
 *
 * @param id Identifiant unique de l'action
 * @param endpoint Endpoint API appelé (ex: "/api/sessions/{id}/submit")
 * @param method Méthode HTTP (GET, POST, PUT, PATCH, DELETE)
 * @param body Corps de la requête sérialisé en JSON (nullable)
 * @param createdAt Timestamp de création (ISO 8601)
 * @param retryCount Nombre de tentatives déjà effectuées
 */
@Serializable
data class PendingAction(
    val id: String,
    val endpoint: String,
    val method: String,
    val body: String?,
    val createdAt: String,
    val retryCount: Int = 0
)

/**
 * Résultat de tentative de rejeu d'une action hors-ligne.
 */
sealed class ReplayResult {
    data object Success : ReplayResult()
    data class Failure(val error: String) : ReplayResult()
    data object MaxRetriesExceeded : ReplayResult()
}

/**
 * Service de file d'attente hors-ligne.
 *
 * Les implémentations plateforme utilisent :
 * - Android : DataStore Preferences (proto ou preferences)
 * - iOS : NSUserDefaults / Keychain
 *
 * Les actions sont persistées localement et rejouées quand le réseau revient.
 */
interface OfflineQueueService {
    /**
     * Nombre d'actions en attente dans la file.
     */
    val pendingCount: kotlinx.coroutines.flow.StateFlow<Int>

    /**
     * Ajoute une action à la file d'attente hors-ligne.
     */
    suspend fun enqueue(action: PendingAction)

    /**
     * Récupère toutes les actions en attente.
     */
    suspend fun getPendingActions(): List<PendingAction>

    /**
     * Marque une action comme exécutée (suppression de la file).
     */
    suspend fun markCompleted(actionId: String)

    /**
     * Marque une action comme échouée (incrémente retryCount, supprime si max atteint).
     *
     * @param maxRetries Nombre maximum de tentatives avant abandon (défaut 5)
     */
    suspend fun markFailed(actionId: String, maxRetries: Int = 5): ReplayResult

    /**
     * Vide la file d'attente (toutes les actions sont supprimées).
     */
    suspend fun clearAll()
}
