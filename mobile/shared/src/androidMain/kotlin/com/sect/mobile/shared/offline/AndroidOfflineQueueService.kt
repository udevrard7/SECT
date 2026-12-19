// SECT Mobile — File d'attente hors-ligne pour Android (DataStore Preferences)
package com.sect.mobile.shared.offline

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.editTransform
import androidx.datastore.preferences.core.preferencesKey
import androidx.datastore.preferences.core.stringSet
import androidx.datastore.preferences.preferencesDataStore
import com.sect.mobile.shared.offline.OfflineQueueService
import com.sect.mobile.shared.offline.PendingAction
import com.sect.mobile.shared.offline.ReplayResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import java.time.Instant
import java.time.format.DateTimeFormatter

/**
 * Implémentation Android du service de file d'attente hors-ligne.
 *
 * Utilise DataStore Preferences pour persister les actions en attente.
 * Les actions sont sérialisées en JSON et stockées sous une clé unique.
 *
 * @param context Contexte Android (pour accéder à DataStore)
 */
class AndroidOfflineQueueService(private val context: Context) : OfflineQueueService {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val DATASTORE_NAME = "sect_offline_queue"
    private val KEY_PENDING_ACTIONS = preferencesKey<StringSet>("pending_actions")

    private val dataStore = context.dataStorePreferences(DATASTORE_NAME)

    override val pendingCount: StateFlow<Int> = dataStore.data
        .map { prefs ->
            val actions = prefs[stringSet(KEY_PENDING_ACTIONS)] ?: emptySet()
            actions.size
        }
        .stateIn(
            scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main),
            started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    override suspend fun enqueue(action: PendingAction) {
        dataStore.edit { prefs ->
            val current = prefs[stringSet(KEY_PENDING_ACTIONS)] ?: emptySet()
            val updated = current + json.encodeToString(PendingAction.serializer(), action)
            prefs[stringSet(KEY_PENDING_ACTIONS)] = updated
        }
    }

    override suspend fun getPendingActions(): List<PendingAction> {
        val prefs = dataStore.data.first()
        val actionsJson = prefs[stringSet(KEY_PENDING_ACTIONS)] ?: emptySet()
        return actionsJson
            .mapNotNull { jsonStr ->
                try {
                    json.decodeFromString(PendingAction.serializer(), jsonStr)
                } catch (e: Exception) {
                    null
                }
            }
            .sortedBy { it.createdAt }
    }

    override suspend fun markCompleted(actionId: String) {
        dataStore.edit { prefs ->
            val current = prefs[stringSet(KEY_PENDING_ACTIONS)] ?: emptySet()
            val updated = current.filterNot { json ->
                try {
                    json.decodeFromString(PendingAction.serializer(), json).id == actionId
                } catch (e: Exception) {
                    false
                }
            }
            prefs[stringSet(KEY_PENDING_ACTIONS)] = updated
        }
    }

    override suspend fun markFailed(actionId: String, maxRetries: Int = 5): ReplayResult {
        dataStore.edit { prefs ->
            val current = prefs[stringSet(KEY_PENDING_ACTIONS)] ?: emptySet()
            val updated = current.mapNotNull { json ->
                try {
                    val action = json.decodeFromString(PendingAction.serializer(), json)
                    if (action.id == actionId) {
                        val newRetryCount = action.retryCount + 1
                        if (newRetryCount >= maxRetries) {
                            null // Supprimer — max retries atteint
                        } else {
                            json.encodeToString(
                                PendingAction.serializer(),
                                action.copy(retryCount = newRetryCount)
                            )
                        }
                    } else {
                        json
                    }
                } catch (e: Exception) {
                    json
                }
            }.filterNotNull().toSet()
            prefs[stringSet(KEY_PENDING_ACTIONS)] = updated
        }
        return if (currentRetryCount(actionId) >= maxRetries) {
            ReplayResult.MaxRetriesExceeded
        } else {
            ReplayResult.Failure("Nouvelle tentative programmée")
        }
    }

    override suspend fun clearAll() {
        dataStore.edit { prefs ->
            prefs[stringSet(KEY_PENDING_ACTIONS)] = emptySet()
        }
    }

    private suspend fun currentRetryCount(actionId: String): Int {
        val actions = getPendingActions()
        return actions.find { it.id == actionId }?.retryCount ?: 0
    }

    companion object {
        /**
         * Crée une [PendingAction] pour une requête API échouée.
         */
        fun createAction(
            endpoint: String,
            method: String,
            body: String?
        ): PendingAction = PendingAction(
            id = UUID.randomUUID().toString(),
            endpoint = endpoint,
            method = method,
            body = body,
            createdAt = Instant.now().format(DateTimeFormatter.ISO_INSTANT)
        )
    }
}
