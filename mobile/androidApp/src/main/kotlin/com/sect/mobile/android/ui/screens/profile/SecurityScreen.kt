package com.sect.mobile.android.ui.screens.profile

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Facebook
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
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
import com.sect.mobile.android.ui.components.SectAvatarBadge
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
 * SECT Security Screen — Paramètres de sécurité
 *
 * Sections :
 * - Authentification biométrique (FaceID/TouchID)
 * - Authentification à 2 facteurs (2FA)
 * - Sessions actives (avec révocation)
 * - Historique de connexion
 * - Alertes de sécurité
 * - Verrouillage automatique
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityScreen(
    viewModel: ProfileViewModel = koinViewModel(),
    onBack: () -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showRevokeAllConfirm by remember { mutableStateOf(false) }
    var showRevokeSessionConfirm by remember { mutableStateOf(false) }
    var sessionToRevoke: com.sect.mobile.shared.domain.model.ActiveSession? by remember { mutableStateOf(null) }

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
                title = { Text("Sécurité", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold)) },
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
                val state = uiState
                val security = state.securitySettings
                val sessions = state.activeSessions

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.ScreenPadding),
                    verticalArrangement = Arrangement.spacedBy(spacing.GapLg)
                ) {
                    // ── Biométrique ──
                    item {
                        SecuritySection(
                            title = "Authentification biométrique",
                            subtitle = "Face ID / Empreinte digitale pour déverrouiller l'app",
                            icon = Facebook,
                            iconColor = palette.Primary,
                            palette = palette, spacing = spacing, typo = typo,
                        ) {
                            SwitchRow(
                                label = "Activer la biométrie",
                                subtitle = "Utiliser Face ID / Empreinte pour la connexion",
                                checked = security?.biometricEnabled == true,
                                onCheckedChange = { enabled ->
                                    viewModel.updateSecuritySettings(com.sect.mobile.shared.domain.usecase.profile.UpdateSecuritySettingsParams(biometricEnabled = enabled))
                                },
                                palette = palette, spacing = spacing, typo = typo,
                            )
                        }
                    }

                    // ── 2FA ──
                    item {
                        SecuritySection(
                            title = "Authentification à 2 facteurs (2FA)",
                            subtitle = "Code à usage unique par email/SMS",
                            icon = Shield,
                            iconColor = palette.Secondary,
                            palette = palette, spacing = spacing, typo = typo,
                        ) {
                            SwitchRow(
                                label = "Activer la 2FA",
                                subtitle = "Recevoir un code par email à chaque connexion",
                                checked = security?.twoFactorEnabled == true,
                                onCheckedChange = { enabled ->
                                    viewModel.updateSecuritySettings(com.sect.mobile.shared.domain.usecase.profile.UpdateSecuritySettingsParams(twoFactorEnabled = enabled))
                                },
                                palette = palette, spacing = spacing, typo = typo,
                            )
                            SwitchRow(
                                label = "Demander mot de passe pour actions sensibles",
                                subtitle = "Supprimer compte, changer email, etc.",
                                checked = security?.requirePasswordForSensitive == true,
                                onCheckedChange = { enabled ->
                                    viewModel.updateSecuritySettings(com.sect.mobile.shared.domain.usecase.profile.UpdateSecuritySettingsParams())
                                },
                                palette = palette, spacing = spacing, typo = typo,
                            )
                        }
                    }

                    // ── Sessions actives ──
                    item {
                        Text("Sessions actives (${sessions.size})", style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        if (sessions.isEmpty()) {
                            EmptyState(
                                icon = Icons.Default.Person,
                                title = "Aucune session active",
                                subtitle = "Connectez-vous pour voir vos sessions",
                                actionText = null,
                                onAction = {},
                                palette = palette, spacing = spacing, typo = typo,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(spacing.GapSm)) {
                                items(sessions) { session ->
                                    item {
                                        SessionCard(
                                            session = session,
                                            isCurrent = session.isCurrent,
                                            onRevoke = {
                                                sessionToRevoke = session
                                                showRevokeSessionConfirm = true
                                            },
                                            palette = palette, spacing = spacing, typo = typo,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Révocation globale
                    if (sessions.any { !it.isCurrent }) {
                        item {
                            SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.Warning.copy(alpha = 0.1f), palette.Warning)) {
                                androidx.compose.foundation.layout.Row(
                                    modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Révoquer toutes les autres sessions", style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium), color = palette.Warning)
                                        Text("Vous déconnectera de tous les autres appareils", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                                    }
                                    SectButton(
                                        text = "Révoquer tout",
                                        onClick = { showRevokeAllConfirm = true },
                                        variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled,
                                        colors = com.sect.mobile.android.ui.components.ButtonColors(palette.Warning, palette.OnWarning, palette.Warning.copy(alpha = 0.8f), palette.OnWarning.copy(alpha = 0.5f)),
                                        size = com.sect.mobile.android.ui.components.ButtonSize.Medium,
                                    )
                                }
                            }
                        }
                    }

                    // ── Historique de connexion ──
                    item {
                        Text("Historique de connexion", style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                            Text("L'historique complet est disponible dans les paramètres avancés", style = typo.BodyMedium, color = palette.OnSurfaceVariant, modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth())
                        }
                    }

                    // ── Alertes sécurité ──
                    item {
                        SecuritySection(
                            title = "Alertes de sécurité",
                            subtitle = "Recevoir des notifications pour les connexions suspectes",
                            icon = Info,
                            iconColor = palette.Info,
                            palette = palette, spacing = spacing, typo = typo,
                        ) {
                            SwitchRow(
                                label = "Alertes de connexion",
                                subtitle = "Notifier par email/push les nouvelles connexions",
                                checked = security?.loginAlertsEnabled == true,
                                onCheckedChange = { enabled ->
                                    // TODO: update
                                },
                                palette = palette, spacing = spacing, typo = typo,
                            )
                        }
                    }

                    // ── Verrouillage auto ──
                    item {
                        SecuritySection(
                            title = "Verrouillage automatique",
                            subtitle = "Délai avant verrouillage de l'app",
                            icon = Lock,
                            iconColor = palette.Primary,
                            palette = palette, spacing = spacing, typo = typo,
                        ) {
                            androidx.compose.foundation.layout.Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Délai avant verrouillage", style = typo.BodyLarge)
                                    Text("${security?.sessionTimeoutMinutes ?: 60} minutes d'inactivité", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                                }
                                androidx.compose.material3.TextButton(onClick = { /* Open picker */ }) {
                                    Text("${security?.sessionTimeoutMinutes ?: 60} min", style = typo.LabelLarge, color = palette.Primary)
                                }
                            }
                        }
                    }

                    item { androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.Xxl)) }
                }

                // Modals
                if (showRevokeAllConfirm) {
                    AlertDialog(
                        onDismissRequest = { showRevokeAllConfirm = false },
                        title = { Text("Révoquer toutes les sessions", style = typo.TitleLarge) },
                        text = { Text("Vous serez déconnecté de tous les appareils sauf celui-ci. Êtes-vous sûr ?", style = typo.BodyMedium, modifier = Modifier.padding(spacing.CardPadding).width(300.dp)) },
                        confirmButton = { TextButton(onClick = { viewModel.revokeAllSessions(); showRevokeAllConfirm = false }) { Text("Révoquer tout", style = typo.LabelLarge, color = palette.Warning) } },
                        dismissButton = { TextButton(onClick = { showRevokeAllConfirm = false }) { Text("Annuler", style = typo.LabelLarge) } },
                    )
                }
                if (showRevokeSessionConfirm) {
                    AlertDialog(
                        onDismissRequest = { showRevokeSessionConfirm = false; sessionToRevoke = null },
                        title = { Text("Révoquer cette session", style = typo.TitleLarge) },
                        text = { Text("Êtes-vous sûr de vouloir révoquer la session sur ${sessionToRevoke?.deviceName} ?", style = typo.BodyMedium, modifier = Modifier.padding(spacing.CardPadding).width(300.dp)) },
                        confirmButton = { TextButton(onClick = { sessionToRevoke?.let { viewModel.revokeSession(it.id) }; showRevokeSessionConfirm = false; sessionToRevoke = null }) { Text("Révoquer", style = typo.LabelLarge, color = palette.Error) } },
                        dismissButton = { TextButton(onClick = { showRevokeSessionConfirm = false; sessionToRevoke = null }) { Text("Annuler", style = typo.LabelLarge) } },
                    )
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════
// COMPONENTS
// ════════════════════════════════════════════════════════════════

@Composable
fun SecuritySection(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
    content: @Composable () -> Unit,
) {
    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.padding(spacing.CardPadding)) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                    Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(spacing.IconMd))
                    Column {
                        Text(title, style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium))
                        Text(subtitle, style = typo.BodySmall, color = palette.OnSurfaceVariant)
                    }
                }
            }
            content()
        }
    }
}

@Composable
fun SwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(label, style = typo.BodyLarge, color = palette.OnSurface)
            Text(subtitle, style = typo.BodySmall, color = palette.OnSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = androidx.compose.material3.SwitchDefaults.colors(checkedColor = palette.Primary))
    }
}

@Composable
fun SessionCard(
    session: com.sect.mobile.shared.domain.model.ActiveSession,
    isCurrent: Boolean,
    onRevoke: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val statusColor = if (isCurrent) palette.Success else palette.OnSurfaceVariant

    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Box(
                    modifier = Modifier.size(spacing.AvatarMd)
                        .background(palette.Primary.copy(alpha = 0.15f), com.sect.mobile.shared.designsystem.sectShapes().Circle)
                ) {
                    Icon(session.deviceType.icon, contentDescription = null, tint = palette.Primary, modifier = Modifier.size(spacing.IconLg).align(Alignment.Center))
                }
                Column {
                    Text(session.deviceName, style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium))
                    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)) {
                        Text(session.os, style = typo.BodySmall, color = palette.OnSurfaceVariant)
                        Text("· ${session.browser ?: "App mobile"}", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                        if (isCurrent) {
                            androidx.compose.material3.AssistChip(
                                onClick = {},
                                label = { Text("Appareil actuel", style = typo.LabelSmall) },
                                colors = androidx.compose.material3.AssistChipDefaults.colors(containerColor = palette.Success.copy(alpha = 0.15f), contentColor = palette.Success),
                            )
                        }
                    }
                }
                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapXxs)) {
                    if (session.location != null) {
                        androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapXxs)) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = palette.OnSurfaceVariant, modifier = Modifier.size(spacing.IconXs))
                            Text(session.location!!, style = typo.BodySmall, color = palette.OnSurfaceVariant)
                        }
                    }
                    Text(session.lastActiveAt.toLocalDateTime().toString().substring(0, 16), style = typo.BodySmall, color = palette.OnSurfaceVariant)
                }
            }
            if (!isCurrent) {
                androidx.compose.material3.IconButton(onClick = onRevoke) {
                    Icon(Icons.Default.Delete, contentDescription = "Révoquer", tint = palette.Error)
                }
            }
        }
    }
}

private fun String.icon: androidx.compose.ui.graphics.vector.ImageVector = when (this.lowercase()) {
    "mobile" -> Icons.Default.PhoneAndroid
    "tablet" -> Icons.Default.Tablet
    "desktop" -> Icons.Default.Computer
    "web" -> Icons.Default.Laptop
    else -> Icons.Default.DeviceUnknown
}

// ═════════════════════════════════════════════════════════════════
// ERROR / EMPTY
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

@Composable
fun EmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionText: String?,
    onAction: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize().background(palette.Background), contentAlignment = Alignment.Center) {
        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(sectColors().SurfaceVariant, sectColors().OnSurfaceVariant)) {
            Column(modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Icon(icon, null, tint = sectColors().OnSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
                Text(title, style = sectTypography().TitleMedium)
                Text(subtitle, style = sectTypography().BodyMedium, color = sectColors().OnSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                actionText?.let { SectButton(text = it, onClick = onAction, variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined, size = com.sect.mobile.android.ui.components.ButtonSize.Medium) }
            }
        }
    }
}