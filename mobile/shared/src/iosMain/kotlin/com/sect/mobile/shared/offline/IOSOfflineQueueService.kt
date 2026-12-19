// SECT Mobile — File d'attente hors-ligne pour iOS (NSUserDefaults)
package com.sect.mobile.shared.offline

import platform.Foundation.UserDefaults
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
 * Implémentation iOS du service de file d'attente hors-ligne.
 *
 * Utilise NSUserDefaults pour persister les actions en attente.
 * Les actions sont sérialisées en JSON et stockées sous une clé unique.
 */
class IOSOfflineQueueService : OfflineQueueService {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val KEY_PENDING_ACTIONS = "sect_offline_pending_actions"

    private val userDefaults = UserDefaults.standard

    override val pendingCount: StateFlow<Int> = kotlinx.coroutines.flow.flow {
        while (true) {
            val actions = getPendingActionsSync()
            emit(actions.size)
            kotlinx.coroutines.delay(5000)
        }
    }.stateIn(
        scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main),
        started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    override suspend fun enqueue(action: PendingAction) {
        val current = getPendingActionsSync()
        val updated = current + action
        saveActions(updated)
    }

    override suspend fun getPendingActions(): List<PendingAction> {
        return getPendingActionsSync().sortedBy { it.createdAt }
    }

    private fun getPendingActionsSync(): List<PendingAction> {
        val jsonArray = userDefaults.array(forKey: KEY_PENDING_ACTIONS)
            ?: return emptyList()
        return jsonArray
            .mapNotNull { jsonStr ->
                try {
                    json.decodeFromString(PendingAction.serializer(), jsonStr as String)
                } catch (e: Exception) {
                    null
                }
            }
    }

    private fun saveActions(actions: List<PendingAction>) {
        val jsonArray = actions.map {
            json.encodeToString(PendingAction.serializer(), it)
        }
        userDefaults.setValue(forKey: KEY_PENDING_ACTIONS, value: jsonArray.toTypedArray())
        userDefaults.synchronize()
    }

    override suspend fun markCompleted(actionId: String) {
        val actions = getPendingActionsSync()
        val updated = actions.filter { it.id != actionId }
        saveActions(updated)
    }

    override suspend fun markFailed(actionId: String, maxRetries: Int = 5): ReplayResult {
        val actions = getPendingActionsSync()
        var maxExceeded = false
        val updated = actions.mapNotNull { action ->
            if (action.id == actionId) {
                val newRetryCount = action.retryCount + 1
                if (newRetryCount >= maxRetries) {
                    maxExceeded = true
                    null
                } else {
                    action.copy(retryCount = newRetryCount)
                }
            } else {
                action
            }
        }
        saveActions(updated.filterNotNull())
        return if (maxExceeded) ReplayResult.MaxRetriesExceeded else ReplayResult.Failure("Retry programmé")
    }

    override suspend fun clearAll() {
        userDefaults.removeObject(forKey: KEY_PENDING_ACTIONS)
        userDefaults.synchronize()
    }

    companion object {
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
