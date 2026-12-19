package com.sect.mobile.shared.domain.usecase.messagerie

import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.Conversation
import com.sect.mobile.shared.domain.model.Message
import com.sect.mobile.shared.domain.repository.MessagerieRepository

/**
 * SECT Domain — Messagerie UseCases
 *
 * Temps réel via SSE (Server-Sent Events) pour messages, présence, notifications.
 * Optimistic updates pour envoi/édition/suppression.
 */

// ═══════════════════════════════════════════════════════════════
// PARAMS
// ═══════════════════════════════════════════════════════════════

data class ListConversationsParams(
    val page: Int = 1,
    val limit: Int = 30,
)

data class GetConversationParams(
    val conversationId: String,
)

data class ListMessagesParams(
    val conversationId: String,
    val before: String? = null, // messageId pour pagination
    val limit: Int = 50,
)

data class SendMessageParams(
    val conversationId: String,
    val contenu: String,
    val type: String = "TEXT", // TEXT, IMAGE, FILE, SYSTEM
    val replyToId: String? = null,
    val attachmentUrl: String? = null,
)

data class CreateDirectConversationParams(
    val targetUserId: String,
)

data class EditMessageParams(
    val messageId: String,
    val contenu: String,
)

data class DeleteMessageParams(
    val messageId: String,
)

data class SignalMessageParams(
    val messageId: String,
    val raison: String, // SPAM, HARCELEMENT, INAPPROPRIE, AUTRE
)

data class ToggleReactionParams(
    val messageId: String,
    val emoji: String, // 👍, ❤️, 😂, 😮, 😢, 😡
)

data class MarkAsReadParams(
    val conversationId: String,
)

data class SetMutedParams(
    val conversationId: String,
    val muted: Boolean,
)

// ═══════════════════════════════════════════════════════════════
// USE CASES
// ═══════════════════════════════════════════════════════════════

/** Liste des conversations (avec pagination) */
class ListConversationsUseCase @Inject constructor(
    private val repository: MessagerieRepository,
) : UseCase<ListConversationsParams, List<Conversation>>() {
    override suspend fun execute(params: ListConversationsParams): Result<List<Conversation>> = safeExecute {
        repository.listConversations(params.page, params.limit)
    }
}

/** Détail d'une conversation (métadonnées) */
class GetConversationUseCase @Inject constructor(
    private val repository: MessagerieRepository,
) : UseCase<String, Conversation>() {
    override suspend fun execute(params: String): Result<Conversation> = safeExecute {
        repository.getConversation(params)
    }
}

/** Messages d'une conversation (pagination avant) */
class ListMessagesUseCase @Inject constructor(
    private val repository: MessagerieRepository,
) : UseCase<ListMessagesParams, List<Message>>() {
    override suspend fun execute(params: ListMessagesParams): Result<List<Message>> = safeExecute {
        repository.listMessages(params.conversationId, params.before, params.limit)
    }
}

/** Envoie un message (optimistic update géré par ViewModel) */
class SendMessageUseCase @Inject constructor(
    private val repository: MessagerieRepository,
) : UseCase<SendMessageParams, Message>() {
    override suspend fun execute(params: SendMessageParams): Result<Message> = safeExecute {
        repository.sendMessage(params.conversationId, params.contenu, params.type, params.replyToId, params.attachmentUrl)
    }
}

/** Crée conversation directe (DM étudiant↔enseignant) */
class CreateDirectConversationUseCase @Inject constructor(
    private val repository: MessagerieRepository,
) : UseCase<CreateDirectConversationParams, Conversation>() {
    override suspend fun execute(params: CreateDirectConversationParams): Result<Conversation> = safeExecute {
        repository.createDirectConversation(params.targetUserId)
    }
}

/** Édite un message */
class EditMessageUseCase @Inject constructor(
    private val repository: MessagerieRepository,
) : UseCase<EditMessageParams, Message>() {
    override suspend fun execute(params: EditMessageParams): Result<Message> = safeExecute {
        repository.editMessage(params.messageId, params.contenu)
    }
}

/** Supprime un message (soft delete) */
class DeleteMessageUseCase @Inject constructor(
    private val repository: MessagerieRepository,
) : UseCase<DeleteMessageParams, Unit>() {
    override suspend fun execute(params: DeleteMessageParams): Result<Unit> = safeExecute {
        repository.deleteMessage(params.messageId)
    }
}

/** Signale un message */
class SignalMessageUseCase @Inject constructor(
    private val repository: MessagerieRepository,
) : UseCase<SignalMessageParams, Unit>() {
    override suspend fun execute(params: SignalMessageParams): Result<Unit> = safeExecute {
        repository.signalMessage(params.messageId, params.raison)
    }
}

/** Toggle réaction (emoji) sur message */
class ToggleReactionUseCase @Inject constructor(
    private val repository: MessagerieRepository,
) : UseCase<ToggleReactionParams, Unit>() {
    override suspend fun execute(params: ToggleReactionParams): Result<Unit> = safeExecute {
        repository.toggleReaction(params.messageId, params.emoji)
    }
}

/** Marque conversation comme lue */
class MarkAsReadUseCase @Inject constructor(
    private val repository: MessagerieRepository,
) : UseCase<MarkAsReadParams, Unit>() {
    override suspend fun execute(params: MarkAsReadParams): Result<Unit> = safeExecute {
        repository.markAsRead(params.conversationId)
    }
}

/** Mute/Unmute conversation */
class SetMutedUseCase @Inject constructor(
    private val repository: MessagerieRepository,
) : UseCase<SetMutedParams, Unit>() {
    override suspend fun execute(params: SetMutedParams): Result<Unit> = safeExecute {
        repository.setMuted(params.conversationId, params.muted)
    }
}

/** IA privée — conversation avec assistant */
class GetOrCreateIAPrivateConversationUseCase @Inject constructor(
    private val repository: MessagerieRepository,
) : UseCase<NoParams, Conversation>() {
    override suspend fun execute(params: NoParams): Result<Conversation> = safeExecute {
        repository.getOrCreateIAPrivateConversation()
    }
}

/** Quitte conversation */
class LeaveConversationUseCase @Inject constructor(
    private val repository: MessagerieRepository,
) : UseCase<String, Unit>() {
    override suspend fun execute(params: String): Result<Unit> = safeExecute {
        repository.leaveConversation(params)
    }
}

/** Efface historique conversation (local only) */
class ClearConversationUseCase @Inject constructor(
    private val repository: MessagerieRepository,
) : UseCase<String, Unit>() {
    override suspend fun execute(params: String): Result<Unit> = safeExecute {
        repository.clearConversation(params)
    }
}

/** Masque messages (local only) */
class HideMessagesUseCase @Inject constructor(
    private val repository: MessagerieRepository,
) : UseCase<List<String>, Unit>() {
    override suspend fun execute(params: List<String>): Result<Unit> = safeExecute {
        repository.hideMessages(params)
    }
}