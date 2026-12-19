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
import androidx.compose.material.icons.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Facebook
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import com.sect.mobile.android.ui.components.SectAvatarBadge
import com.sect.mobile.android.ui.components.SectButton
import com.sect.mobile.android.ui.components.SectCard
import com.sect.mobile.android.ui.components.SectKenteDivider
import com.sect.mobile.android.ui.components.SectStatCard
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectTypography
import com.sect.mobile.shared.domain.model.Subscription
import com.sect.mobile.shared.domain.model.SubscriptionStatus
import com.sect.mobile.shared.presentation.profile.ProfileUiEvent
import com.sect.mobile.shared.presentation.profile.ProfileUiState
import com.sect.mobile.shared.presentation.profile.ProfileViewModel
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Profile Screen — Profil utilisateur + navigation vers paramètres
 *
 * Sections :
 * - Header : Avatar, nom, email, rôle, badge abonnement
 * - Stats rapides (si enseignant : copies à corriger, épreuves, etc.)
 * - Menu paramètres groupés :
 *   - Compte (profil, email, mot de passe, avatar)
 *   - Abonnement (plan, factures, paiement)
 *   - Notifications (canaux, catégories)
 *   - Sécurité (biométrique, sessions, 2FA, login history)
 *   - Apparence (thème, langue, accessibilité)
 * - Déconnexion
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel = koinViewModel(),
    onBack: () -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showLogoutConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is ProfileUiEvent.NavigateToEditProfile -> { /* Nav */ }
                is ProfileUiEvent.NavigateToChangePassword -> { /* Nav */ }
                is ProfileUiEvent.NavigateToNotificationSettings -> { /* Nav */ }
                is ProfileUiEvent.NavigateToSecuritySettings -> { /* Nav */ }
                is ProfileUiEvent.NavigateToSubscription -> { /* Nav */ }
                is ProfileUiEvent.NavigateToInvoices -> { /* Nav */ }
                is ProfileUiEvent.NavigateToAppearance -> { /* Nav */ }
                is ProfileUiEvent.NavigateToLoginHistory -> { /* Nav */ }
                is ProfileUiEvent.ShowError -> { /* Toast */ }
                is ProfileUiEvent.ShowSuccess -> { /* Toast */ }
                is ProfileUiEvent.SubscriptionUpdated -> { /* Refresh */ }
                is ProfileUiEvent.InvoiceDownloaded -> { /* Toast */ }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profil", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold)) },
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
                val user = state.user

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.ScreenPadding),
                    verticalArrangement = Arrangement.spacedBy(spacing.GapLg)
                ) {
                    // ── Header Profil ──
                    item {
                        ProfileHeader(
                            user = user,
                            subscription = state.subscription,
                            subscriptionStatus = state.subscriptionStatus,
                            onEditClick = viewModel::navigateToEditProfile,
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }

                    // ── Stats rapides ──
                    item {
                        QuickStats(
                            user = user,
                            subscription = state.subscription,
                            subscriptionStatus = state.subscriptionStatus,
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }

                    // ── Menu Paramètres ──
                    item {
                        Text("Paramètres", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }

                    item {
                        SettingsSection(
                            title = "Compte",
                            icon = Person,
                            items = listOf(
                                SettingsItem("Informations personnelles", "Nom, email, matricule", Icons.Default.Person, viewModel::navigateToEditProfile),
                                SettingsItem("Changer le mot de passe", "Sécuriser votre compte", Icons.Default.Lock, viewModel::navigateToChangePassword),
                                SettingsItem("Photo de profil", "Avatar et photo d'identité", Icons.Default.Facebook, { /* Nav */ }),
                            ),
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }

                    // Abonnement
                    item {
                        SettingsSection(
                            title = "Abonnement",
                            icon = CreditCard,
                            badge = state.subscriptionStatus?.daysRemaining?.let { if (it < 30) it.toString() else null },
                            badgeColor = palette.Warning,
                            items = listOf(
                                SettingsItem(
                                    "Plan actuel: ${state.subscription?.plan?.name ?: "Aucun"}",
                                    "${state.subscriptionStatus?.daysRemaining ?: 0} jours restants",
                                    Icons.Default.Assessment,
                                    viewModel::navigateToSubscription,
                                ),
                                SettingsItem("Factures & paiements", "Historique et téléchargement PDF", ReceiptLong, viewModel::navigateToInvoices),
                                SettingsItem("Méthodes de paiement", "Wave, carte bancaire", Icons.Default.CreditCard, { /* Nav */ }),
                            ),
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }

                    // Notifications
                    item {
                        SettingsSection(
                            title = "Notifications",
                            icon = Notifications,
                            items = listOf(
                                SettingsItem("Canaux", "In-app, Push, Email, Telegram", Icons.Default.Notifications, viewModel::navigateToNotificationSettings),
                                SettingsItem("Catégories", "Examens, messages, paiements, etc.", Icons.Default.Settings, { /* Nav */ }),
                                SettingsItem("Heures silencieuses", "Ne pas déranger 22h-7h", Icons.Default.Schedule, { /* Nav */ }),
                            ),
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }

                    // Sécurité
                    item {
                        SettingsSection(
                            title = "Sécurité",
                            icon = Shield,
                            items = listOf(
                                SettingsItem("Biométrique", "${if (state.securitySettings?.biometricEnabled == true) "Activé" else "Désactivé"} (FaceID/Empreinte)", Icons.Default.Facebook, viewModel::navigateToSecuritySettings),
                                SettingsItem("Sessions actives", "${state.activeSessions.size} appareil(s) connecté(s)", Icons.Default.Assessment, viewModel::navigateToLoginHistory),
                                SettingsItem("Authentification 2FA", "${if (state.securitySettings?.twoFactorEnabled == true) "Activée" else "Désactivée"}", Icons.Default.Security, { /* Nav */ }),
                                SettingsItem("Historique de connexion", "Voir les connexions récentes", Icons.Default.History, viewModel::navigateToLoginHistory),
                            ),
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }

                    // Apparence
                    item {
                        SettingsSection(
                            title = "Apparence",
                            icon = Palette,
                            items = listOf(
                                SettingsItem("Thème", "${state.appearanceSettings?.theme?.backendValue ?: "Système"}", Icons.Default.Palette, viewModel::navigateToAppearance),
                                SettingsItem("Couleur principale", state.appearanceSettings?.primaryColor ?: "Terre Cuite", Icons.Default.Palette, { /* Nav */ }),
                                SettingsItem("Taille du texte", "${(state.appearanceSettings?.fontScale ?: 1.0f * 100).toInt()}%", Icons.Default.FormatSize, { /* Nav */ }),
                                SettingsItem("Accessibilité", "Mouvement réduit, contraste élevé", Icons.Default.Accessibility, { /* Nav */ }),
                            ),
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }

                    // Déconnexion
                    item {
                        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.ErrorContainer, palette.OnErrorContainer), onClick = { showLogoutConfirm = true }) {
                            androidx.compose.foundation.layout.Row(
                                modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                                    Icon(Logout, contentDescription = null, tint = palette.Error, modifier = Modifier.size(spacing.IconLg))
                                    Column {
                                        Text("Se déconnecter", style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium), color = palette.Error)
                                        Text("Fermer la session sur cet appareil", style = typo.BodySmall, color = palette.OnErrorContainer)
                                    }
                                }
                                Icon(Icons.Default.ArrowForwardIos, contentDescription = null, tint = palette.Error)
                            }
                        }
                    }

                    item { androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.Xxl)) }
                }
            }
        }
    }
}

// ════════════════════════════════════════════════════════════════
// HEADER & COMPONENTS
// ════════════════════════════════════════════════════════════════

@Composable
fun ProfileHeader(
    user: com.sect.mobile.shared.domain.model.User,
    subscription: Subscription?,
    subscriptionStatus: com.sect.mobile.shared.domain.model.SubscriptionStatusDetail?,
    onEditClick: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.padding(spacing.CardPadding)) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                    SectAvatarBadge(
                        name = user.name,
                        size = com.sect.mobile.android.ui.components.AvatarSize.XLarge,
                        status = com.sect.mobile.android.ui.components.UserStatus.Online,
                    )
                    Column {
                        Text(user.name, style = typo.HeadlineSmall.copy(fontWeight = FontWeight.Bold))
                        Text(user.email, style = typo.BodyMedium, color = palette.OnSurfaceVariant)
                        Text(user.role.backendValue, style = typo.LabelMedium, color = palette.Primary)
                    }
                }
                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)) {
                    subscription?.let { sub ->
                        SubscriptionBadge(
                            status = sub.status,
                            planName = sub.plan?.name,
                            daysRemaining = subscriptionStatus?.daysRemaining,
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }
                    androidx.compose.material3.IconButton(onClick = onEditClick) {
                        Icon(Icons.Default.Settings, contentDescription = "Modifier le profil", tint = palette.OnSurfaceVariant)
                    }
                }
            }

            // Role badge
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapSm))
            androidx.compose.material3.AssistChip(
                onClick = {},
                label = { Text(user.role.backendValue, style = typo.LabelSmall) },
                leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null, tint = palette.Primary, modifier = Modifier.size(spacing.IconXs)) },
                colors = androidx.compose.material3.AssistChipDefaults.colors(
                    containerColor = palette.PrimaryContainer,
                    contentColor = palette.OnPrimaryContainer,
                ),
            )
        }
    }
}

@Composable
fun SubscriptionBadge(
    status: SubscriptionStatus,
    planName: String?,
    daysRemaining: Int?,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val (color, label) = when (status) {
        SubscriptionStatus.ACTIF -> (palette.Success, "Actif")
        SubscriptionStatus.ESSAI -> (palette.Info, "Essai ${daysRemaining ?: 0}j")
        SubscriptionStatus.EXPIRE -> (palette.Error, "Expiré")
        SubscriptionStatus.RESILIE -> (palette.OnSurfaceVariant, "Résilié")
        SubscriptionStatus.SUSPENDU -> (palette.Warning, "Suspendu")
        SubscriptionStatus.EN_ATTENTE_VALIDATION -> (palette.Warning, "En attente")
        else -> (palette.OnSurfaceVariant, "Inconnu")
    }
    androidx.compose.material3.AssistChip(
        onClick = {},
        label = { Text(label, style = typo.LabelSmall) },
        leadingIcon = { Text(planName?.take(1) ?: "", style = typo.LabelSmall.copy(fontWeight = FontWeight.Bold), color = color, modifier = Modifier.size(spacing.IconXs).background(color.copy(alpha = 0.2f), com.sect.mobile.shared.designsystem.sectShapes().Circle)) },
        colors = androidx.compose.material3.AssistChipDefaults.colors(
            containerColor = color.copy(alpha = 0.15f),
            contentColor = color,
        ),
    )
}

@Composable
fun QuickStats(
    user: com.sect.mobile.shared.domain.model.User,
    subscription: Subscription?,
    subscriptionStatus: com.sect.mobile.shared.domain.model.SubscriptionStatusDetail?,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
    ) {
        SectStatCard(value = subscriptionStatus?.daysRemaining?.toString() ?: "0", label = "Jours restants", icon = { Icon(Icons.Default.Event, null, tint = palette.Primary) }, modifier = Modifier.weight(1f))
        SectStatCard(value = subscription?.plan?.name?.take(3) ?: "—", label = "Plan", icon = { Icon(Icons.Default.Assessment, null, tint = palette.Tertiary) }, modifier = Modifier.weight(1f))
        SectStatCard(value = user.role.backendValue, label = "Rôle", icon = { Icon(Icons.Default.Badge, null, tint = palette.Secondary) }, modifier = Modifier.weight(1f))
    }
}

@Composable
fun SettingsSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badge: String? = null,
    badgeColor: Color = sectColors().Error,
    items: List<SettingsItem>,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing.GapSm)) {
        // Section header
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapSm)) {
                Icon(icon, contentDescription = null, tint = palette.Primary, modifier = Modifier.size(spacing.IconMd))
                Text(title, style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold))
                badge?.let {
                    androidx.compose.material3.Badge(
                        badgeContent = { Text(it, style = sectTypography().LabelSmall.copy(fontWeight = FontWeight.Bold), color = sectColors().OnError) },
                        colors = androidx.compose.material3.BadgeDefaults.badgeColors(containerColor = badgeColor),
                    ) {}
                }
            }
        }

        items.forEach { item ->
            SettingsItemCard(item = item, palette = palette, spacing = spacing, typo = typo)
        }
    }
}

data class SettingsItem(
    val title: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val onClick: () -> Unit,
)

@Composable
fun SettingsItemCard(
    item: SettingsItem,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(onClick = item.onClick, variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Icon(item.icon, contentDescription = null, tint = palette.Primary, modifier = Modifier.size(spacing.IconMd))
                Column {
                    Text(item.title, style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = 1)
                    Text(item.subtitle, style = typo.BodySmall, color = palette.OnSurfaceVariant, maxLines = 1)
                }
            }
            Icon(Icons.Default.ArrowForwardIos, contentDescription = null, tint = palette.OnSurfaceVariant, modifier = Modifier.size(spacing.IconSm))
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