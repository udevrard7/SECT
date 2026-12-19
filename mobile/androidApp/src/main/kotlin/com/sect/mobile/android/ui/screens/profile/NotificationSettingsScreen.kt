package com.sect.mobile.android.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicator
import androidx.compose.material3.Switch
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
import com.sect.mobile.shared.presentation.profile.ProfileViewModel
import com.sect.mobile.shared.presentation.profile.ProfileUiEvent
import com.sect.mobile.shared.presentation.profile.ProfileUiState
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Notification Settings Screen — Préférences notifications multi-canal
 *
 * Canaux :
 * - In-app (temps réel via SSE)
 * - Push (FCM/VAPID)
 * - Email (Resend/SMTP)
 * - Telegram (Bot)
 *
 * Catégories par canal :
 * - Examens (début, fin, résultats)
 * - Messagerie (nouveaux messages, mentions)
 * - Paiements (échéances, confirmations)
 * - Système (alertes, maintenance)
 * - Abonnements (renouvellement, expiration)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(
    viewModel: ProfileViewModel = koinViewModel(),
    onBack: () -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is ProfileUiEvent.ShowError -> { /* Toast */ }
                is ProfileUiEvent.ShowSuccess -> { /* Toast */ }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notifications", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold)) },
                navigationIcon = { androidx.compose.material3.IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Retour") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.Surface),
            )
        }
    ) { paddingValues ->
        when (uiState) {
            is ProfileUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                    ProgressIndicator(color = palette.Primary)
                }
            }
            is ProfileUiState.Error -> {
                ErrorScreen(message = uiState.message, onRetry = viewModel::loadAll, palette = palette, spacing = spacing, typo = typo, modifier = Modifier.padding(paddingValues))
            }
            is ProfileUiState.Success -> {
                val prefs = uiState.notificationPrefs

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.ScreenPadding),
                    verticalArrangement = Arrangement.spacedBy(spacing.GapLg)
                ) {
                    // ── Canaux globaux ──
                    item {
                        Text("Canaux de notification", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        ChannelToggleCard(
                            title = "In-app (temps réel)",
                            subtitle = "Notifications dans l'application via SSE",
                            icon = Notifications,
                            checked = prefs?.inAppEnabled == true,
                            onChange = { viewModel.updateNotificationPreferences(com.sect.mobile.shared.domain.usecase.profile.UpdateNotificationPreferencesParams(inAppEnabled = it)) },
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }
                    item {
                        ChannelToggleCard(
                            title = "Push (mobile)",
                            subtitle = "Notifications push FCM/VAPID même app fermée",
                            icon = PhoneAndroid,
                            checked = prefs?.pushEnabled == true,
                            onChange = { viewModel.updateNotificationPreferences(com.sect.mobile.shared.domain.usecase.profile.UpdateNotificationPreferencesParams(pushEnabled = it)) },
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }
                    item {
                        ChannelToggleCard(
                            title = "Email",
                            subtitle = "Notifications par email (Resend/SMTP)",
                            icon = Email,
                            checked = prefs?.emailEnabled == true,
                            onChange = { viewModel.updateNotificationPreferences(com.sect.mobile.shared.domain.usecase.profile.UpdateNotificationPreferencesParams(emailEnabled = it)) },
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }
                    item {
                        ChannelToggleCard(
                            title = "Telegram",
                            subtitle = "Bot Telegram pour alertes",
                            icon = Send,
                            checked = prefs?.telegramEnabled == true,
                            onChange = { viewModel.updateNotificationPreferences(com.sect.mobile.shared.domain.usecase.profile.UpdateNotificationPreferencesParams(telegramEnabled = it)) },
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }

                    // ── Catégories ──
                    item {
                        SectKenteDivider(pattern = com.sect.mobile.android.ui.components.KentePattern.Diamonds)
                    }
                    item {
                        Text("Catégories par canal", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        Text("Configurez quelles notifications recevoir sur chaque canal", style = typo.BodyMedium, color = palette.OnSurfaceVariant)
                    }

                    prefs?.categories?.forEach { (category, enabled) ->
                        item {
                            CategoryToggleCard(
                                category = category,
                                enabled = enabled,
                                onChange = { newVal ->
                                    val newCategories = prefs.categories.toMutableMap().also { it[category] = newVal }
                                    viewModel.updateNotificationPreferences(com.sect.mobile.shared.domain.usecase.profile.UpdateNotificationPreferencesParams(categories = newCategories))
                                },
                                palette = palette, spacing = spacing, typo = typo,
                            )
                        }
                    }

                    // ── Heures silencieuses ──
                    item {
                        SectKenteDivider(pattern = com.sect.mobile.android.ui.components.KentePattern.Diamonds)
                    }
                    item {
                        Text("Heures silencieuses", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                            androidx.compose.foundation.layout.Row(
                                modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Ne pas déranger", style = typo.BodyLarge)
                                    Text("Aucune notification entre 22h et 7h", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                                }
                                Switch(checked = false, onCheckedChange = { /* TODO */ }, colors = androidx.compose.material3.SwitchDefaults.colors(checkedColor = palette.Primary))
                            }
                        }
                    }

                    item { androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.Xxl)) }
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════
// COMPONENTS
// ════════════════════════════════════════════════════════════════

@Composable
fun ChannelToggleCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Icon(icon, contentDescription = null, tint = palette.Primary, modifier = Modifier.size(spacing.IconMd))
                Column {
                    Text(title, style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium))
                    Text(subtitle, style = typo.BodySmall, color = palette.OnSurfaceVariant)
                }
            }
            Switch(checked = checked, onCheckedChange = onChange, colors = androidx.compose.material3.SwitchDefaults.colors(checkedColor = palette.Primary))
        }
    }
}

@Composable
fun CategoryToggleCard(
    category: String,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val label = when (category) {
        "EXAM_START" -> "Examens - Début"
        "EXAM_END" -> "Examens - Fin"
        "GRADE_PUBLISHED" -> "Résultats publiés"
        "MESSAGE_RECEIVED" -> "Nouveaux messages"
        "MENTION" -> "Mentions"
        "SYSTEM_ALERT" -> "Alertes système"
        "PAYMENT_DUE" -> "Paiements dus"
        "SUBSCRIPTION_EXPIRY" -> "Expiration abonnement"
        else -> category
    }

    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = typo.BodyMedium)
            Switch(checked = enabled, onCheckedChange = onChange, colors = androidx.compose.material3.SwitchDefaults.colors(checkedColor = palette.Primary))
        }
    }
}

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