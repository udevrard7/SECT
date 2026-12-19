package com.sect.mobile.shared.presentation.messagerie

import com.sect.mobile.shared.core.NoParams
import com.sect.mobile.shared.core.Result
import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.model.Conversation
import com.sect.mobile.shared.domain.model.Message
import com.sect.mobile.shared.domain.usecase.messagerie.*
import com.sect.mobile.shared.network.realtime.RealtimeManager
import com.sect.mobile.shared.network.realtime.SurveillanceEvent
import com.sect.mobile.shared.presentation.base.BaseViewModel
import com.sect.mobile.shared.presentation.base.UiEvent
import com.sect.mobile.shared.presentation.base.UiState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * SECT Messagerie ViewModel — Temps réel via SSE + Optimistic Updates
 *
 * Features :
 * - Liste conversations avec unread count
 * - Messages temps réel (SSE) + optimistic send/edit/delete
 * - Réactions emoji, réponses, signalements
 * - IA privée (assistant)
 * - Mute, marquer lu, quitter, effacer
 * - Offline queue (messages en attente)
 */

// ═══════════════════════════════════════════════════════════════
// UI STATE & EVENTS
// ═══════════════════════════════════════════════════════════════

sealed interface MessagerieUiState {
    data class Loading() : MessagerieUiState
    data class Success(
        val conversations: List<Conversation>,
        val currentConversation: Conversation?,
        val messages: List<Message>,
        val isLoadingMessages: Boolean,
        val hasMoreMessages: Boolean,
        val sseConnected: Boolean,
    ) : MessagerieUiState
    data class Error(val message: String) : MessagerieUiState
}

sealed interface MessagerieUiEvent : UiEvent {
    data class NavigateToConversation(val conversationId: String) : MessagerieUiEvent
    data class NavigateToCreateDirect(val targetUserId: String) : MessagerieUiEvent
    data class ShowError(val message: String) : MessagerieUiEvent
    data class ShowSuccess(val message: String) : MessagerieUiEvent
    data class MessageSent(val tempId: String, val realMessage: Message) : MessagerieUiEvent // optimistic → real
    data class ScrollToBottom : MessagerieUiEvent
}

// ═══════════════════════════════════════════════════════════════
// VIEW MODEL
// ═══════════════════════════════════════════════════════════════

class MessagerieViewModel(
    // Conversations
    private val listConversationsUseCase: ListConversationsUseCase,
    private val getConversationUseCase: GetConversationUseCase,
    // Messages
    private val listMessagesUseCase: ListMessagesUseCase,
    private val sendMessageUseCase: SendMessageUseCase,
    private val editMessageUseCase: EditMessageUseCase,
    private val deleteMessageUseCase: DeleteMessageUseCase,
    private val signalMessageUseCase: SignalMessageUseCase,
    private val toggleReactionUseCase: ToggleReactionUseCase,
    private val markAsReadUseCase: MarkAsReadUseCase,
    private val setMutedUseCase: SetMutedUseCase,
    private val createDirectConversationUseCase: CreateDirectConversationUseCase,
    private val getOrCreateIAPrivateConversationUseCase: GetOrCreateIAPrivateConversationUseCase,
    private val leaveConversationUseCase: LeaveConversationUseCase,
    private val clearConversationUseCase: ClearConversationUseCase,
    private val hideMessagesUseCase: HideMessagesUseCase,
    // Real-time
    private val realtimeManager: RealtimeManager,
) : BaseViewModel<MessagerieUiState, MessagerieUiEvent>() {

    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    val conversations: StateFlow<List<Conversation>> = _conversations

    private val _currentConversation = MutableStateFlow<Conversation?>(null)
    val currentConversation: StateFlow<Conversation?> = _currentConversation

    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages

    private val _isLoadingMessages = MutableStateFlow(false)
    val isLoadingMessages: StateFlow<Boolean> = _isLoadingMessages

    private val _hasMoreMessages = MutableStateFlow(true)
    val hasMoreMessages: StateFlow<Boolean> = _hasMoreMessages

    private val _sseConnected = MutableStateFlow(false)
    val sseConnected: StateFlow<Boolean> = _sseConnected

    private var currentConversationId: String? = null
    private var beforeMessageId: String? = null
    private val sseJob: kotlinx.coroutines.Job? = null
    private val pendingMessages = mutableMapOf<String, Message>() // tempId -> Message

    init {
        loadConversations()
        connectSSE()
    }

    // ═══════════════════════════════════════════════════════════════
    // CONVERSATIONS
    // ═══════════════════════════════════════════════════════════════

    fun loadConversations() {
        viewModelScope.launch {
            _uiState.value = MessagerieUiState.Loading()
            val result = listConversationsUseCase.execute(ListConversationsParams())
            when (result) {
                is Result.Success -> {
                    _conversations.value = result.value
                    _uiState.value = MessagerieUiState.Success(
                        conversations = result.value,
                        currentConversation = _currentConversation.value,
                        messages = _messages.value,
                        isLoadingMessages = false,
                        hasMoreMessages = _hasMoreMessages.value,
                        sseConnected = _sseConnected.value,
                    )
                }
                is Result.Failure -> _uiState.value = MessagerieUiState.Error(result.error.userMessage)
            }
        }
    }

    fun refreshConversations() {
        loadConversations()
    }

    // ═══════════════════════════════════════════════════════════════
    // CONVERSATION ACTUELLE
    // ═══════════════════════════════════════════════════════════════

    fun openConversation(conversationId: String) {
        currentConversationId = conversationId
        beforeMessageId = null
        _hasMoreMessages.value = true
        loadMessages(conversationId, append = false)
        markAsRead(conversationId)
        sendEvent(MessagerieUiEvent.NavigateToConversation(conversationId))
    }

    private fun loadMessages(conversationId: String, append: Boolean) {
        if (_isLoadingMessages.value) return
        _isLoadingMessages.value = true

        viewModelScope.launch {
            val result = listMessagesUseCase.execute(ListMessagesParams(
                conversationId = conversationId,
                before = if (append) beforeMessageId else null,
                limit = 50,
            ))
            _isLoadingMessages.value = false
            when (result) {
                is Result.Success -> {
                    val newMessages = result.value
                    if (append) {
                        _messages.update { current ->
                            // Éviter doublons par ID
                            val existingIds = current.map { it.id }.toSet()
                            current + newMessages.filter { it.id !in existingIds }
                        }
                    } else {
                        _messages.value = newMessages
                    }
                    beforeMessageId = newMessages.lastOrNull()?.id
                    _hasMoreMessages.value = newMessages.size >= 50
                    updateUI()
                }
                is Result.Failure -> {
                    sendEvent(MessagerieUiEvent.ShowError(result.error.userMessage))
                    updateUI()
                }
            }
        }
    }

    fun loadMoreMessages() {
        currentConversationId?.let { loadMessages(it, append = true) }
    }

    // ═══════════════════════════════════════════════════════════════
    // ENVOI MESSAGE (OPTIMISTIC)
    // ═══════════════════════════════════════════════════════════════

    fun sendMessage(conversationId: String, contenu: String, type: String = "TEXT", replyToId: String? = null, attachmentUrl: String? = null) {
        val tempId = "temp_${System.currentTimeMillis()}"
        val optimisticMessage = Message(
            id = tempId,
            conversationId = conversationId,
            senderId = "me", // current user
            contenu = contenu,
            type = type,
            replyToId = replyToId,
            attachmentUrl = attachmentUrl,
            createdAt = kotlinx.datetime.Clock.System.now().toString(),
            isOptimistic = true,
        )

        // Optimistic update immédiat
        _messages.update { current -> current + optimisticMessage }
        pendingMessages[tempId] = optimisticMessage
        sendEvent(MessagerieUiEvent.ScrollToBottom)
        updateUI()

        // Envoi réel
        viewModelScope.launch {
            val result = sendMessageUseCase.execute(SendMessageParams(conversationId, contenu, type, replyToId, attachmentUrl))
            when (result) {
                is Result.Success -> {
                    // Remplace optimistic par réel
                    _messages.update { current ->
                        current.map { if (it.id == tempId) result.value else it }
                    }
                    pendingMessages.remove(tempId)
                    sendEvent(MessagerieUiEvent.MessageSent(tempId, result.value))
                    updateUI()
                }
                is Result.Failure -> {
                    // Garde optimistic avec erreur, retry possible
                    _messages.update { current ->
                        current.map { if (it.id == tempId) it.copy(error = result.error.userMessage) else it }
                    }
                    sendEvent(MessagerieUiEvent.ShowError("Échec envoi: ${result.error.userMessage}"))
                    updateUI()
                }
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // ÉDITION / SUPPRESSION / RÉACTIONS
    // ═══════════════════════════════════════════════════════════════

    fun editMessage(messageId: String, newContenu: String) {
        val original = _messages.value.find { it.id == messageId }
        _messages.update { current ->
            current.map { if (it.id == messageId) it.copy(contenu = newContenu, editedAt = kotlinx.datetime.Clock.System.now().toString()) else it }
        }
        viewModelScope.launch {
            val result = editMessageUseCase.execute(EditMessageParams(messageId, newContenu))
            if (result.isFailure) {
                // Rollback
                _messages.update { current ->
                    current.map { if (it.id == messageId) original!! else it }
                }
                sendEvent(MessagerieUiEvent.ShowError(result.error.userMessage))
                updateUI()
            }
        }
    }

    fun deleteMessage(messageId: String) {
        val original = _messages.value.find { it.id == messageId }
        _messages.update { current -> current.filter { it.id != messageId } }
        viewModelScope.launch {
            val result = deleteMessageUseCase.execute(DeleteMessageParams(messageId))
            if (result.isFailure) {
                _messages.update { current -> current + original!! }
                sendEvent(MessagerieUiEvent.ShowError(result.error.userMessage))
                updateUI()
            }
        }
    }

    fun toggleReaction(messageId: String, emoji: String) {
        // Optimistic local seulement (le serveur sync via SSE)
        _messages.update { current ->
            current.map { msg ->
                if (msg.id == messageId) {
                    val reactions = msg.reactions.toMutableMap()
                    val userReactions = reactions[emoji]?.toMutableList() ?: mutableListOf()
                    if (userReactions.contains("me")) {
                        userReactions.remove("me")
                    } else {
                        userReactions.add("me")
                    }
                    reactions[emoji] = userReactions
                    msg.copy(reactions = reactions)
                } else msg
            }
        }
        viewModelScope.launch {
            toggleReactionUseCase.execute(ToggleReactionParams(messageId, emoji))
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // CONVERSATION ACTIONS
    // ═══════════════════════════════════════════════════════════════

    fun markAsRead(conversationId: String) {
        viewModelScope.launch {
            markAsReadUseCase.execute(MarkAsReadParams(conversationId))
            // Update local unread count
            _conversations.update { list ->
                list.map { conv ->
                    if (conv.id == conversationId) conv.copy(unreadCount = 0) else conv
                }
            }
            updateUI()
        }
    }

    fun setMuted(conversationId: String, muted: Boolean) {
        viewModelScope.launch {
            setMutedUseCase.execute(SetMutedParams(conversationId, muted))
            _conversations.update { list ->
                list.map { conv ->
                    if (conv.id == conversationId) conv.copy(muted = muted) else conv
                }
            }
            updateUI()
        }
    }

    fun createDirectConversation(targetUserId: String) {
        viewModelScope.launch {
            val result = createDirectConversationUseCase.execute(CreateDirectConversationParams(targetUserId))
            when (result) {
                is Result.Success -> {
                    _conversations.update { list -> list + result.value }
                    openConversation(result.value.id)
                    sendEvent(MessagerieUiEvent.NavigateToConversation(result.value.id))
                }
                is Result.Failure -> sendEvent(MessagerieUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun openIAPrivate() {
        viewModelScope.launch {
            val result = getOrCreateIAPrivateConversationUseCase.execute(NoParams())
            when (result) {
                is Result.Success -> openConversation(result.value.id)
                is Result.Failure -> sendEvent(MessagerieUiEvent.ShowError(result.error.userMessage))
            }
        }
    }

    fun leaveConversation(conversationId: String) {
        viewModelScope.launch {
            leaveConversationUseCase.execute(conversationId)
            _conversations.update { list -> list.filter { it.id != conversationId } }
            if (currentConversationId == conversationId) {
                _currentConversation.value = null
                _messages.value = emptyList()
            }
            updateUI()
        }
    }

    fun clearConversation(conversationId: String) {
        viewModelScope.launch {
            clearConversationUseCase.execute(conversationId)
            _messages.value = emptyList()
            updateUI()
        }
    }

    fun hideMessages(messageIds: List<String>) {
        viewModelScope.launch {
            hideMessagesUseCase.execute(messageIds)
            _messages.update { list -> list.filter { it.id !in messageIds } }
            updateUI()
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // REAL-TIME SSE
    // ═══════════════════════════════════════════════════════════════

    private fun connectSSE() {
        realtimeManager.connectSSE("/api/messagerie/stream")
        _sseConnected.value = true

        viewModelScope.launch {
            realtimeManager.sseEvents.consumeEach { event ->
                when (event.type) {
                    "MESSAGE_NEW" -> handleNewMessage(event.payload)
                    "MESSAGE_EDITED" -> handleEditedMessage(event.payload)
                    "MESSAGE_DELETED" -> handleDeletedMessage(event.payload)
                    "REACTION_TOGGLED" -> handleReactionToggled(event.payload)
                    "CONVERSATION_READ" -> handleConversationRead(event.payload)
                    "CONVERSATION_MUTED" -> handleConversationMuted(event.payload)
                    "TYPING_START" -> handleTypingStart(event.payload)
                    "TYPING_STOP" -> handleTypingStop(event.payload)
                    "PRESENCE_UPDATE" -> handlePresenceUpdate(event.payload)
                }
            }
        }
    }

    private fun handleNewMessage(payload: Map<String, Any?>) {
        val message = Message.fromJson(payload)
        // Éviter doublon si déjà reçu via optimistic
        if (!_messages.value.any { it.id == message.id }) {
            _messages.update { current -> current + message }
            // Update conversation unread count
            _conversations.update { list ->
                list.map { conv ->
                    if (conv.id == message.conversationId && conv.id != currentConversationId) {
                        conv.copy(unreadCount = conv.unreadCount + 1)
                    } else conv
                }
            }
            sendEvent(MessagerieUiEvent.ScrollToBottom)
            updateUI()
        }
    }

    private fun handleEditedMessage(payload: Map<String, Any?>) {
        val messageId = payload["messageId"] as String
        val newContenu = payload["contenu"] as String
        _messages.update { current ->
            current.map { if (it.id == messageId) it.copy(contenu = newContenu, editedAt = payload["editedAt"] as String?) else it }
        }
        updateUI()
    }

    private fun handleDeletedMessage(payload: Map<String, Any?>) {
        val messageId = payload["messageId"] as String
        _messages.update { current -> current.filter { it.id != messageId } }
        updateUI()
    }

    private fun handleReactionToggled(payload: Map<String, Any?>) {
        val messageId = payload["messageId"] as String
        val emoji = payload["emoji"] as String
        val userId = payload["userId"] as String
        _messages.update { current ->
            current.map { msg ->
                if (msg.id == messageId) {
                    val reactions = msg.reactions.toMutableMap()
                    val userReactions = reactions[emoji]?.toMutableList() ?: mutableListOf()
                    if (userReactions.contains(userId)) userReactions.remove(userId) else userReactions.add(userId)
                    reactions[emoji] = userReactions
                    msg.copy(reactions = reactions)
                } else msg
            }
        }
        updateUI()
    }

    private fun handleConversationRead(payload: Map<String, Any?>) {
        val conversationId = payload["conversationId"] as String
        _conversations.update { list ->
            list.map { conv ->
                if (conv.id == conversationId) conv.copy(unreadCount = 0) else conv
            }
        }
        updateUI()
    }

    private fun handleConversationMuted(payload: Map<String, Any?>) {
        val conversationId = payload["conversationId"] as String
        val muted = payload["muted"] as Boolean
        _conversations.update { list ->
            list.map { conv -> if (conv.id == conversationId) conv.copy(muted = muted) else conv }
        }
        updateUI()
    }

    private fun handleTypingStart(payload: Map<String, Any?>) {
        // TODO: Afficher indicateur "X est en train d'écrire..."
    }

    private fun handleTypingStop(payload: Map<String, Any?>) {
        // TODO: Cacher indicateur
    }

    private fun handlePresenceUpdate(payload: Map<String, Any?>) {
        // TODO: Mettre à jour statuts en ligne/hors ligne
    }

    // ═══════════════════════════════════════════════════════════════
    // HELPERS
    // ═══════════════════════════════════════════════════════════════

    private fun updateUI() {
        _uiState.value = MessagerieUiState.Success(
            conversations = _conversations.value,
            currentConversation = _currentConversation.value,
            messages = _messages.value,
            isLoadingMessages = _isLoadingMessages.value,
            hasMoreMessages = _hasMoreMessages.value,
            sseConnected = _sseConnected.value,
        )
    }

    override fun onCleared() {
        sseJob?.cancel()
        super.onCleared()
    }
}

// ════════════════════════════════════════════════════════════════
// MESSAGE EXTENSION — isOptimistic flag
// ═══════════════════════════════════════════════════════════════

// Note: Ajouter `val isOptimistic: Boolean = false` et `val error: String? = null` dans Message model
// ou utiliser un wrapper MessageWithMeta pour l'UI