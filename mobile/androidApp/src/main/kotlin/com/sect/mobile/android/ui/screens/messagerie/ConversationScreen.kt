package com.sect.mobile.android.ui.screens.messagerie

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sect.mobile.android.ui.components.SectButton
import com.sect.mobile.android.ui.components.SectCard
import com.sect.mobile.android.ui.components.SectKenteDivider
import com.sect.mobile.android.ui.components.SectTextField
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectTypography
import com.sect.mobile.shared.domain.model.Conversation
import com.sect.mobile.shared.domain.model.Message
import com.sect.mobile.shared.domain.model.MessageType
import com.sect.mobile.shared.presentation.messagerie.MessagerieViewModel
import com.sect.mobile.shared.presentation.messagerie.MessagerieUiEvent
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Conversation Screen — Détail d'une conversation (messages temps réel)
 *
 * Features :
 * - Messages avec bulles (propres / reçus)
 * - Réactions emoji (long press → picker)
 * - Réponse à message (swipe ou long press)
 * - Édition / suppression (propres messages)
 * - Signalement
 * - Pièces jointes (image, fichier)
 * - Input avec microphone, pièce jointe, envoi
 * - Scroll to bottom button
 * - Indicateur "en train d'écrire..."
 * - Temps réel via SSE (nouveaux messages apparaissent instantanément)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationScreen(
    conversationId: String,
    viewModel: MessagerieViewModel = koinViewModel(),
    onBack: () -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    var messageText by remember { mutableStateOf("") }
    var showReactionPicker by remember { mutableStateOf(false) }
    var showReactionPickerForMessage: String? by remember { mutableStateOf(null) }
    var replyingToMessage: Message? by remember { mutableStateOf(null) }
    var editingMessage: Message? by remember { mutableStateOf(null) }
    var editText by remember { mutableStateOf("") }

    // Auto-scroll to bottom on new messages
    LaunchedEffect(uiState) {
        if (uiState is MessagerieUiState.Success && !viewModel.isLoadingMessages.value) {
            listState.animateScrollToItem(viewModel.messages.value.size - 1)
        }
    }

    // Load conversation on start
    LaunchedEffect(conversationId) {
        viewModel.openConversation(conversationId)
    }

    val conversation = (uiState as? MessagerieUiState.Success)?.currentConversation
    val messages = (uiState as? MessagerieUiState.Success)?.messages ?: emptyList()
    val isLoading = (uiState as? MessagerieUiState.Success)?.isLoadingMessages ?: false
    val hasMore = (uiState as? MessagerieUiState.Success)?.hasMoreMessages ?: false
    val sseConnected = (uiState as? MessagerieUiState.Success)?.sseConnected ?: false

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    conversation?.let { conv ->
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(36.dp)
                                    .background(palette.Primary.copy(alpha = 0.15f), com.sect.mobile.shared.designsystem.sectShapes().Circle)
                            ) {
                                conv.displayImage?.let { /* AsyncImage */ } ?: Icon(
                                    imageVector = when (conv.type) {
                                        ConversationType.DM -> Icons.Default.Person
                                        ConversationType.IA -> Icons.Default.Psychology
                                        ConversationType.CLASSE -> Icons.Default.School
                                        ConversationType.PROMO -> Icons.Default.Groups
                                        ConversationType.GROUPE -> Icons.Default.Group
                                        else -> Icons.Default.Chat
                                    },
                                    contentDescription = null,
                                    tint = palette.Primary,
                                    modifier = Modifier.size(20.dp).align(Alignment.Center)
                                )
                            }
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapSm))
                            Column {
                                Text(conv.displayName, style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                                // Online status / typing indicator
                                androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(spacing.GapXxs)) {
                                    Box(
                                        modifier = Modifier.size(8.dp)
                                            .background(palette.Success)
                                            .clip(com.sect.mobile.shared.designsystem.sectShapes().Circle)
                                    )
                                    Text("En ligne", style = typo.LabelSmall, color = palette.Success)
                                }
                            }
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(ArrowBack, contentDescription = "Retour") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.Surface),
                actions = {
                    IconButton(onClick = { /* Menu */ }) { Icon(MoreVert, contentDescription = "Options") }
                },
            )
        }
    ) { paddingValues ->
        when (uiState) {
            is MessagerieUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                    ProgressIndicator(color = palette.Primary)
                }
            }
            is MessagerieUiState.Error -> {
                ErrorScreen(message = uiState.message, onRetry = { viewModel.openConversation(conversationId) }, palette = palette, spacing = spacing, typo = typo, modifier = Modifier.padding(paddingValues))
            }
            is MessagerieUiState.Success -> {
                Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                    // Messages list
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            reverseLayout = true, // Derniers messages en bas
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.ScreenPadding),
                            verticalArrangement = Arrangement.spacedBy(spacing.GapSm)
                        ) {
                            // Load more at top
                            item {
                                if (hasMore && !isLoading) {
                                    ProgressIndicator(color = palette.Primary, modifier = Modifier.fillMaxWidth().padding(top = spacing.GapMd).align(Alignment.CenterHorizontally))
                                }
                            }
                            items(messages.reversed()) { message ->
                                item {
                                    MessageBubble(
                                        message = message,
                                        onReply = { replyingToMessage = it },
                                        onEdit = { editingMessage = it; editText = it.contenu },
                                        onDelete = { viewModel.deleteMessage(it.id) },
                                        onReact = { showReactionPickerForMessage = it.id; showReactionPicker = true },
                                        onSignal = { /* Show signal dialog */ },
                                        palette = palette,
                                        spacing = spacing,
                                        typo = typo,
                                    )
                                }
                            }
                        }

                    // Reply preview
                    replyingToMessage?.let { msg ->
                        ReplyPreview(
                            message = msg,
                            onDismiss = { replyingToMessage = null },
                            palette = palette,
                            spacing = spacing,
                            typo = typo,
                        )
                    }

                    // Edit preview
                    editingMessage?.let { msg ->
                        EditPreview(
                            message = msg,
                            editText = editText,
                            onTextChange = { editText = it },
                            onSave = { viewModel.editMessage(msg.id, editText); editingMessage = null; editText = "" },
                            onCancel = { editingMessage = null; editText = "" },
                            palette = palette,
                            spacing = spacing,
                            typo = typo,
                        )
                    }

                    // Input bar
                    MessageInputBar(
                        messageText = messageText,
                        onTextChange = { messageText = it },
                        onSend = { text ->
                            viewModel.sendMessage(conversationId, text, replyToId = replyingToMessage?.id)
                            replyingToMessage = null
                            messageText = ""
                        },
                        onAttach = { /* Open file picker */ },
                        onVoice = { /* Start voice recording */ },
                        onEmoji = { showReactionPicker = true; showReactionPickerForMessage = null },
                        replyingTo = replyingToMessage,
                        palette = palette,
                        spacing = spacing,
                        typo = typo,
                    )

                    // Reaction picker overlay
                    if (showReactionPicker) {
                        ReactionPicker(
                            messageId = showReactionPickerForMessage!!,
                            onEmojiSelect = { emoji ->
                                viewModel.toggleReaction(showReactionPickerForMessage!!, emoji)
                                showReactionPicker = false
                                showReactionPickerForMessage = null
                            },
                            onDismiss = { showReactionPicker = false; showReactionPickerForMessage = null },
                            palette = palette,
                            spacing = spacing,
                            typo = typo,
                        )
                    }
                }
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════
// MESSAGE BUBBLE
// ════════════════════════════════════════════════════════════════

@Composable
fun MessageBubble(
    message: Message,
    onReply: (Message) -> Unit,
    onEdit: (Message) -> Unit,
    onDelete: () -> Unit,
    onReact: () -> Unit,
    onSignal: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val isOwn = message.isOwn
    val bubbleColor = if (isOwn) palette.Primary else palette.SurfaceVariant
    val textColor = if (isOwn) palette.OnPrimary else palette.OnSurface
    val timeColor = if (isOwn) palette.OnPrimary.copy(alpha = 0.7f) else palette.OnSurfaceVariant

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isOwn) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Column(
            horizontalAlignment = if (isOwn) Alignment.End else Alignment.Start,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.ScreenPadding)
        ) {
            // Reply preview
            message.replyToId?.let {
                // TODO: Fetch replied message preview
            }

            // Bubble
            SectCard(
                variant = if (isOwn) com.sect.mobile.android.ui.components.CardVariant.Filled else com.sect.mobile.android.ui.components.CardVariant.Elevated,
                colors = if (isOwn) com.sect.mobile.android.ui.components.CardColors(bubbleColor, textColor) else null,
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .padding(vertical = spacing.GapXxs)
            ) {
                Column(modifier = Modifier.padding(spacing.CardPadding)) {
                    // Sender name (for groups)
                    // if (!isOwn && message.expediteur != null) {
                    //     Text(message.expediteur!!.name, style = typo.LabelSmall, color = textColor.copy(alpha = 0.7f))
                    // }

                    // Content based on type
                    when (message.type) {
                        MessageType.IMAGE -> {
                            // TODO: AsyncImage
                            Box(modifier = Modifier.size(200.dp).background(palette.SurfaceContainer)) {
                                Icon(Icons.Default.Image, contentDescription = "Image", tint = textColor, modifier = Modifier.size(48.dp).align(Alignment.Center))
                            }
                        }
                        MessageType.FILE -> {
                            androidx.compose.foundation.layout.Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.GapSm)
                            ) {
                                Icon(Icons.Default.InsertDriveFile, contentDescription = null, tint = textColor, modifier = Modifier.size(24.dp))
                                Column {
                                    Text(message.attachmentName ?: "Fichier", style = typo.BodyMedium, color = textColor)
                                    Text("${(message.attachmentSize ?: 0L / 1024).toInt()} KB", style = typo.LabelSmall, color = textColor.copy(alpha = 0.7f))
                                }
                            }
                        }
                        else -> {
                            Text(message.contenu, style = typo.BodyMedium, color = textColor)
                        }
                    }

                    // Attachment preview for TEXT with attachment
                    message.attachmentUrl?.let {
                        // TODO: Show small preview
                    }

                    // Footer: time + reactions + status
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(message.displayTime, style = typo.LabelSmall, color = timeColor)
                        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(spacing.GapXxs)) {
                            // Reactions
                            message.reactions.forEach { (emoji, users) ->
                                androidx.compose.material3.Badge(
                                    badgeContent = { Text(users.size.toString(), style = typo.LabelSmall.copy(fontWeight = FontWeight.Bold), color = palette.OnPrimary) },
                                    colors = androidx.compose.material3.BadgeDefaults.badgeColors(containerColor = palette.Primary),
                                ) {
                                    Text(emoji, style = typo.BodySmall)
                                }
                            }
                            // Add reaction button
                            IconButton(onClick = onReact) {
                                Icon(EmojiEmotions, contentDescription = "Réagir", tint = timeColor, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }.combinedClickable(
        onLongClick = {
            // Show context menu: Reply, Edit, Delete, React, Signal
            // TODO: Bottom sheet
        }
    )
}

// ════════════════════════════════════════════════════════════════
// REPLY / EDIT PREVIEWS
// ════════════════════════════════════════════════════════════════

@Composable
fun ReplyPreview(
    message: Message,
    onDismiss: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(
        variant = com.sect.mobile.android.ui.components.CardVariant.Filled,
        colors = com.sect.mobile.android.ui.components.CardColors(palette.PrimaryContainer, palette.OnPrimaryContainer),
        modifier = Modifier.padding(horizontal = spacing.ScreenPadding, bottom = spacing.GapSm)
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Réponse à", style = typo.LabelSmall, color = palette.OnPrimaryContainer.copy(alpha = 0.7f))
                Text(message.contenu.take(50), style = typo.BodySmall, color = palette.OnPrimaryContainer, maxLines = 1)
            }
            IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Fermer", tint = palette.OnPrimaryContainer) }
        }
    )
}

@Composable
fun EditPreview(
    message: Message,
    editText: String,
    onTextChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(
        variant = com.sect.mobile.android.ui.components.CardVariant.Filled,
        colors = com.sect.mobile.android.ui.components.CardColors(palette.Warning.copy(alpha = 0.15f), palette.OnSurface),
        modifier = Modifier.padding(horizontal = spacing.ScreenPadding, bottom = spacing.GapSm)
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.material3.TextField(
                value = editText,
                onValueChange = onTextChange,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                textStyle = typo.BodyMedium,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Done),
                onImeActionPerformed = { _, _, _ -> onSave() },
            )
            IconButton(onClick = onSave) { Icon(Icons.Default.Check, contentDescription = "Valider", tint = palette.Success) }
            IconButton(onClick = onCancel) { Icon(Icons.Default.Close, contentDescription = "Annuler", tint = palette.Error) }
        }
    )
}

// ════════════════════════════════════════════════════════════════
// MESSAGE INPUT BAR
// ════════════════════════════════════════════════════════════════

@Composable
fun MessageInputBar(
    messageText: String,
    onTextChange: (String) -> Unit,
    onSend: (String) -> Unit,
    onAttach: () -> Unit,
    onVoice: () -> Unit,
    onEmoji: () -> Unit,
    replyingTo: Message?,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    Box(modifier = Modifier.padding(horizontal = spacing.ScreenPadding, vertical = spacing.GapSm).fillMaxWidth()) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)
        ) {
            IconButton(onClick = onAttach) { Icon(AttachFile, contentDescription = "Pièce jointe", tint = palette.OnSurfaceVariant) }
            IconButton(onClick = onEmoji) { Icon(EmojiEmotions, contentDescription = "Emojis", tint = palette.OnSurfaceVariant) }

            androidx.compose.material3.TextField(
                value = messageText,
                onValueChange = onTextChange,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                placeholder = { Text("Message", style = typo.BodyMedium, color = palette.OnSurfaceVariant.copy(alpha = 0.5f)) },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Send),
                onImeActionPerformed = { _, _, _ -> if (messageText.isNotBlank()) onSend(messageText) },
                textStyle = typo.BodyMedium,
                colors = TextFieldDefaults.textFieldColors(
                    containerColor = palette.Surface,
                    focusedContainerColor = palette.Surface,
                    cursorColor = palette.Primary,
                ),
            )

            IconButton(onClick = { if (messageText.isNotBlank()) onSend(messageText) }) {
                Icon(Send, contentDescription = "Envoyer", tint = if (messageText.isNotBlank()) palette.Primary else palette.OnSurfaceVariant.copy(alpha = 0.4f))
            }

            IconButton(onClick = onVoice) { Icon(Mic, contentDescription = "Vocal", tint = palette.OnSurfaceVariant) }
        }
    }
}

// ════════════════════════════════════════════════════════════════
// REACTION PICKER
// ════════════════════════════════════════════════════════════════

@Composable
fun ReactionPicker(
    messageId: String,
    onEmojiSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val emojis = listOf("👍", "❤️", "😂", "😮", "😢", "😡", "🙏", "🎉")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.3f))
            .clickable(onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        SectCard(
            variant = com.sect.mobile.android.ui.components.CardVariant.Elevated,
            modifier = Modifier.padding(spacing.ScreenPadding)
        ) {
            Column(modifier = Modifier.padding(spacing.CardPadding)) {
                Text("Réagir", style = typo.TitleMedium)
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.GapSm)
                ) {
                    emojis.forEach { emoji ->
                        androidx.compose.material3.TextButton(
                            onClick = { onEmojiSelect(emoji) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Text(emoji, fontSize = 28.sp)
                        }
                    }
                }
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════
// ERROR SCREEN
// ════════════════════════════════════════════════════════════════

@Composable
fun ErrorScreen(message: String, onRetry: () -> Unit, palette: com.sect.mobile.shared.designsystem.tokens.Palette, spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing, typo: com.sect.mobile.shared.designsystem.tokens.SectTypography, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize().background(palette.Background), contentAlignment = Alignment.Center) {
        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.ErrorContainer, palette.OnErrorContainer)) {
            Column(modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Icon(Icons.Default.Error, null, tint = palette.Error, modifier = Modifier.size(48.dp))
                Text("Erreur", style = typo.TitleMedium)
                Text(message, style = typo.BodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                SectButton(text = "Réessayer", onClick = onRetry, variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled, size = com.sect.mobile.android.ui.components.ButtonSize.Large)
            }
        }
    }
}