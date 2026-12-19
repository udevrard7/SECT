package com.sect.mobile.shared.domain.model

import kotlinx.datetime.Instant

/**
 * SECT Domain — Messagerie Models
 *
 * Modèles purs pour la messagerie temps réel.
 * Inclut : réactions, réponses, pièces jointes, optimistic updates, IA privée.
 */

// ═══════════════════════════════════════════════════════════════
// CONVERSATION
// ═══════════════════════════════════════════════════════════════

data class Conversation(
    val id: String,
    val type: ConversationType,
    val titre: String? = null,
    val etablissementId: String? = null,
    val filiereId: String? = null,
    val epreuveId: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val participants: List<ConversationParticipant> = emptyList(),
    val lastMessage: Message? = null,
    val unreadCount: Int = 0,
    val muted: Boolean = false,
    // Computed
    val displayName: String
        get() = when (type) {
            ConversationType.CLASSE, ConversationType.PROMO -> titre ?: "Salon"
            ConversationType.DM -> participants?.firstOrNull { it.userId != "current_user" }?.user?.name ?: "Discussion"
            ConversationType.IA -> "Assistant IA"
            ConversationType.GROUPE -> titre ?: "Groupe"
            ConversationType.SUPPORT -> "Support"
        }
    val displayImage: String?
        get() = when (type) {
            ConversationType.DM -> participants?.firstOrNull { it.userId != "current_user" }?.user?.image
            ConversationType.GROUPE -> participants?.firstOrNull()?.user?.image
            else -> null
        }
)

data class ConversationParticipant(
    val id: String,
    val conversationId: String,
    val userId: String,
    val user: UserRef? = null,
    val role: String = "MEMBER", // MEMBER, ADMIN, OWNER
    val joinedAt: Instant? = null,
)

enum class ConversationType(val backendValue: String) {
    CLASSE("CLASSE"),
    PROMO("PROMO"),
    DM("DM"),
    IA("IA"),
    GROUPE("GROUPE"),
    SUPPORT("SUPPORT"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromBackend(value: String): ConversationType = values().firstOrNull { it.backendValue == value } ?: UNKNOWN
    }
}

// ════════════════════════════════════════════════════════════════
// MESSAGE
// ═══════════════════════════════════════════════════════════════

data class Message(
    val id: String,
    val conversationId: String,
    val expediteurId: String,
    val contenu: String,
    val type: MessageType = MessageType.TEXT,
    val replyToId: String? = null,
    val attachmentUrl: String? = null,
    val attachmentName: String? = null,
    val attachmentSize: Long? = null,
    val expediteur: UserRef? = null,
    val createdAt: Instant,
    val updatedAt: Instant? = null,
    val deletedAt: Instant? = null,
    val hiddenAt: Instant? = null,
    // Réactions: emoji -> list of userIds
    val reactions: Map<String, List<String>> = emptyMap(),
    // Optimistic UI
    val isOptimistic: Boolean = false,
    val error: String? = null,
    // Computed
    val isOwn: Boolean
        get() = expediteurId == "current_user" // à remplacer par vrai userId
    val displayTime: String
        get() = createdAt.toLocalDateTime().toString().substring(11, 16) // HH:mm
    val hasAttachment: Boolean
        get() = attachmentUrl != null
    val replyPreview: String?
        get() = replyToId?.let { "Répond à #$it" }
)

enum class MessageType(val backendValue: String) {
    TEXT("TEXT"),
    IMAGE("IMAGE"),
    FILE("FILE"),
    SYSTEM("SYSTEM"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromBackend(value: String): MessageType = values().firstOrNull { it.backendValue == value } ?: UNKNOWN
    }
}

// ════════════════════════════════════════════════════════════════
// SIGNALEMENT
// ═══════════════════════════════════════════════════════════════

enum class SignalementRaison(val backendValue: String) {
    SPAM("SPAM"),
    HARCELEMENT("HARCELEMENT"),
    INAPPROPRIE("INAPPROPRIE"),
    AUTRE("AUTRE"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromBackend(value: String): SignalementRaison = values().firstOrNull { it.backendValue == value } ?: UNKNOWN
    }
}

enum class SignalementStatut(val backendValue: String) {
    EN_COURS("EN_COURS"),
    RESOLU("RESOLU"),
    REJETE("REJETE"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromBackend(value: String): SignalementStatut = values().firstOrNull { it.backendValue == value } ?: UNKNOWN
    }
}

data class Signalement(
    val id: String,
    val messageId: String,
    val auteurId: String,
    val raison: SignalementRaison,
    val description: String?,
    val statut: SignalementStatut = SignalementStatut.EN_COURS,
    val createdAt: Instant,
    val resoluAt: Instant? = null,
    val resoluPar: String? = null,
)

// ════════════════════════════════════════════════════════════════
// USER REF (Lightweight)
// ═══════════════════════════════════════════════════════════════

data class UserRef(
    val id: String,
    val name: String,
    val image: String? = null,
    val role: String? = null,
)