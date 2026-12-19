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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
import com.sect.mobile.shared.domain.model.ConversationType
import com.sect.mobile.shared.presentation.messagerie.MessagerieViewModel
import com.sect.mobile.shared.presentation.messagerie.MessagerieUiEvent
import com.sect.mobile.shared.presentation.messagerie.MessagerieUiState
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Messagerie Screen — Liste des conversations
 *
 * Features :
 * - Barre de recherche temps réel
 * - Filtres par type (CLASSE, PROMO, DM, IA, GROUPE)
 * - Badge non-lus + indicateur mute
 * - SSE connection status (indicateur vert/rouge)
 * - Actions : Nouvelle discussion, Assistant IA
 * - Pull-to-refresh
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagerieScreen(
    viewModel: MessagerieViewModel = koinViewModel(),
    onConversationClick: (String) -> Unit,
    onBack: () -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var searchText by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Messagerie", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold))
                        // SSE Status indicator
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(if (uiState is MessagerieUiState.Success && uiState.sseConnected) palette.Success else palette.Error)
                                .clip(com.sect.mobile.shared.designsystem.sectShapes().Circle)
                                .padding(start = spacing.GapXs)
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Retour") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.Surface),
                actions = {
                    IconButton(onClick = { /* Open create direct */ }) { Icon(PersonAdd, contentDescription = "Nouvelle discussion") }
                    IconButton(onClick = { viewModel.openIAPrivate() }) { Icon(Psychology, contentDescription = "Assistant IA", tint = palette.Primary) }
                    IconButton(onClick = { /* Open settings */ }) { Icon(MoreVert, contentDescription = "Options") }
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
                ErrorScreen(message = uiState.message, onRetry = viewModel::refreshConversations, palette = palette, spacing = spacing, typo = typo, modifier = Modifier.padding(paddingValues))
            }
            is MessagerieUiState.Success -> {
                val conversations = uiState.conversations
                val filtered = conversations.filter { it.displayName.lowercase().contains(searchText.lowercase()) }

                Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                    // Search bar
                    SectTextField(
                        value = searchText,
                        onValueChange = { searchText = it },
                        placeholder = "Rechercher conversations...",
                        leadingIcon = { Icon(Search, null, tint = palette.OnSurfaceVariant) },
                        modifier = Modifier.fillMaxWidth().padding(bottom = spacing.GapMd),
                    )

                    // Filter chips
                    FilterChipsRow(onFilterChange = { /* TODO */ }, palette = palette, spacing = spacing, typo = typo)

                    // List
                    if (filtered.isEmpty()) {
                        EmptyState(
                            icon = if (searchText.isNotBlank()) Icons.Default.SearchOff else Chat,
                            title = if (searchText.isNotBlank()) "Aucun résultat" else "Aucune conversation",
                            subtitle = if (searchText.isNotBlank()) "Essayez d'autres termes" else "Commencez une nouvelle discussion",
                            actionText = "Nouvelle discussion",
                            onAction = { /* Navigate to create */ },
                            palette = palette, spacing = spacing, typo = typo,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(spacing.GapSm)
                        ) {
                            items(filtered) { conversation ->
                                item {
                                    ConversationItem(
                                        conversation = conversation,
                                        onClick = { onConversationClick(conversation.id) },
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
        }
    }
}

// ════════════════════════════════════════════════════════════════
// COMPOSANTS PRIVÉS
// ═══════════════════════════════════════════════════════════════

@Composable
private fun ConversationItem(
    conversation: Conversation,
    onClick: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val lastMsg = conversation.lastMessage
    val statusColor = when (conversation.type) {
        ConversationType.CLASSE -> palette.Primary
        ConversationType.PROMO -> palette.Tertiary
        ConversationType.DM -> palette.Secondary
        ConversationType.IA -> palette.Info
        ConversationType.GROUPE -> palette.Warning
        else -> palette.OnSurfaceVariant
    }

    SectCard(onClick = onClick, variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(spacing.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Avatar / Icon
            Box(
                modifier = Modifier.size(spacing.AvatarMd)
                    .background(statusColor.copy(alpha = 0.15f), com.sect.mobile.shared.designsystem.sectShapes().Circle)
            ) {
                conversation.displayImage?.let { url ->
                    // TODO: AsyncImage
                } ?: Icon(
                    imageVector = when (conversation.type) {
                        ConversationType.CLASSE -> Icons.Default.School
                        ConversationType.PROMO -> Icons.Default.Groups
                        ConversationType.DM -> Icons.Default.Person
                        ConversationType.IA -> Icons.Default.Psychology
                        ConversationType.GROUPE -> Icons.Default.Group
                        else -> Icons.Default.Chat
                    },
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(spacing.IconLg).align(Alignment.Center)
                )
            }

            // Content
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapMd))
            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(conversation.displayName, style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = 1)
                    lastMsg?.let { msg ->
                        Text(msg.displayTime, style = typo.LabelSmall, color = palette.OnSurfaceVariant)
                    }
                }
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapXxxs))
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    lastMsg?.let { msg ->
                        val preview = when (msg.type) {
                            MessageType.IMAGE -> "📷 Image"
                            MessageType.FILE -> "📎 ${msg.attachmentName ?: "Fichier"}"
                            MessageType.SYSTEM -> msg.contenu
                            else -> msg.contenu
                        }
                        Text(
                            "${if (msg.isOwn) "Vous: " else ""}$preview",
                            style = typo.BodySmall,
                            color = if (msg.isOptimistic) palette.OnSurfaceVariant.copy(alpha = 0.6f) else palette.OnSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    // Badges
                    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(spacing.GapXxs)) {
                        if (conversation.unreadCount > 0) {
                            androidx.compose.material3.Badge(
                                badgeContent = { Text(conversation.unreadCount.toString(), style = typo.LabelSmall.copy(fontWeight = FontWeight.Bold), color = palette.OnError) },
                                colors = androidx.compose.material3.BadgeDefaults.badgeColors(containerColor = palette.Error),
                            ) {}
                        }
                        if (conversation.muted) {
                            Icon(Icons.Default.NotificationsOff, contentDescription = "Muet", tint = palette.OnSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(spacing.IconXs))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChipsRow(
    onFilterChange: (ConversationType?) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = spacing.GapMd),
        horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)
    ) {
        listOf(null, ConversationType.DM, ConversationType.CLASSE, ConversationType.PROMO, ConversationType.GROUPE, ConversationType.IA).forEach { type ->
            androidx.compose.material3.FilterChip(
                selected = false, // TODO: state
                onClick = { onFilterChange(type) },
                label = { Text(type?.label ?: "Toutes", style = typo.LabelSmall) },
                leadingIcon = { type?.let { t -> Icon(t.icon, contentDescription = null, tint = palette.OnSurfaceVariant, modifier = Modifier.size(spacing.IconXs)) } },
                colors = androidx.compose.material3.FilterChipDefaults.colors(
                    selectedContainerColor = palette.PrimaryContainer,
                    selectedContentColor = palette.OnPrimaryContainer,
                    containerColor = palette.SurfaceVariant,
                ),
                shape = com.sect.mobile.shared.designsystem.sectShapes().Chip,
                modifier = Modifier.height(32.dp),
            )
        }
    }
}

private fun ConversationType.icon: androidx.compose.ui.graphics.vector.ImageVector = when (this) {
    ConversationType.CLASSE -> Icons.Default.School
    ConversationType.PROMO -> Icons.Default.Groups
    ConversationType.DM -> Icons.Default.Person
    ConversationType.IA -> Icons.Default.Psychology
    ConversationType.GROUPE -> Icons.Default.Group
    ConversationType.SUPPORT -> Icons.Default.SupportAgent
    else -> Icons.Default.Chat
}

private fun ConversationType.label: String = when (this) {
    ConversationType.CLASSE -> "Classes"
    ConversationType.PROMO -> "Promos"
    ConversationType.DM -> "Privés"
    ConversationType.IA -> "IA"
    ConversationType.GROUPE -> "Groupes"
    ConversationType.SUPPORT -> "Support"
    else -> "Toutes"
}

@Composable
private fun EmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionText: String,
    onAction: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize().background(palette.Background), contentAlignment = Alignment.Center) {
        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.SurfaceVariant, palette.OnSurfaceVariant)) {
            Column(modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Icon(icon, null, tint = palette.OnSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
                Text(title, style = typo.TitleMedium)
                Text(subtitle, style = typo.BodyMedium, color = palette.OnSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                SectButton(text = actionText, onClick = onAction, variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined, size = com.sect.mobile.android.ui.components.ButtonSize.Medium)
            }
        }
    }
}

@Composable
private fun ErrorScreen(message: String, onRetry: () -> Unit, palette: com.sect.mobile.shared.designsystem.tokens.Palette, spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing, typo: com.sect.mobile.shared.designsystem.tokens.SectTypography, modifier: Modifier = Modifier) {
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