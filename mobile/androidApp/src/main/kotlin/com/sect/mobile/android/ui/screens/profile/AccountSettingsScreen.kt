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
import androidx.compose.material.icons.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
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
 * SECT Account Settings Screen — Paramètres du compte
 *
 * Sections :
 * - Informations personnelles (nom, email, matricule)
 * - Email (vérification, changement)
 * - Mot de passe (changement)
 * - Suppression de compte
 * - Données & confidentialité (RGPD, export, suppression)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSettingsScreen(
    viewModel: ProfileViewModel = koinViewModel(),
    onBack: () -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showExportData by remember { mutableStateOf(false) }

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
                title = { Text("Compte", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold)) },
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
                val user = uiState.user

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.ScreenPadding),
                    verticalArrangement = Arrangement.spacedBy(spacing.GapLg)
                ) {
                    // ── Profil ──
                    item {
                        ProfileHeaderCard(
                            user = user,
                            onEditClick = viewModel::navigateToEditProfile,
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }

                    // ── Email ──
                    item {
                        Text("Email", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        EmailCard(
                            email = user.email,
                            verified = true, // TODO: from user
                            onChangeClick = viewModel::navigateToEditProfile,
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }

                    // ── Mot de passe ──
                    item {
                        Text("Sécurité", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        SecurityItemCard(
                            title = "Changer le mot de passe",
                            subtitle = "Mettre à jour votre mot de passe",
                            icon = Icons.Default.Lock,
                            onClick = viewModel::navigateToChangePassword,
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }

                    // ── Données & Confidentialité ──
                    item {
                        SectKenteDivider(pattern = com.sect.mobile.android.ui.components.KentePattern.Diamonds)
                    }
                    item {
                        Text("Données & Confidentialité", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        DataPrivacyCard(
                            title = "Exporter mes données",
                            subtitle = "Télécharger une copie de vos données (RGPD)",
                            icon = Icons.Default.FileDownload,
                            onClick = { showExportData = true },
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }
                    item {
                        DataPrivacyCard(
                            title = "Supprimer mon compte",
                            subtitle = "Suppression définitive et irréversible",
                            icon = Icons.Default.DeleteForever,
                            iconColor = palette.Error,
                            onClick = { showDeleteConfirm = true },
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }

                    item { androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.Xxl)) }
                }

                // Modals
                if (showDeleteConfirm) {
                    AlertDialog(
                        onDismissRequest = { showDeleteConfirm = false },
                        title = { Text("Supprimer mon compte", style = typo.TitleLarge, color = palette.Error) },
                        text = { Text("Cette action est IRRÉVERSIBLE. Toutes vos données seront définitivement supprimées. Êtes-vous certain ?", style = typo.BodyMedium, modifier = Modifier.padding(spacing.CardPadding).width(300.dp)) },
                        confirmButton = { TextButton(onClick = { /* TODO: delete account */ showDeleteConfirm = false }) { Text("Supprimer définitivement", style = typo.LabelLarge, color = palette.Error) } },
                        dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Annuler", style = typo.LabelLarge) } },
                    )
                }
                if (showExportData) {
                    AlertDialog(
                        onDismissRequest = { showExportData = false },
                        title = { Text("Exporter mes données", style = typo.TitleLarge) },
                        text = { Text("Un email avec un lien de téléchargement sera envoyé à votre adresse email.", style = typo.BodyMedium, modifier = Modifier.padding(spacing.CardPadding).width(300.dp)) },
                        confirmButton = { TextButton(onClick = { /* TODO: export */ showExportData = false }) { Text("Exporter", style = typo.LabelLarge, color = palette.Primary) } },
                        dismissButton = { TextButton(onClick = { showExportData = false }) { Text("Annuler", style = typo.LabelLarge) } },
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
fun ProfileHeaderCard(
    user: com.sect.mobile.shared.domain.model.User,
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
                SectAvatarBadge(
                    name = user.name,
                    size = com.sect.mobile.android.ui.components.AvatarSize.XLarge,
                    status = com.sect.mobile.android.ui.components.UserStatus.Online,
                )
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapMd))
                Column(modifier = Modifier.weight(1f)) {
                    Text(user.name, style = typo.HeadlineSmall.copy(fontWeight = FontWeight.Bold))
                    Text(user.email, style = typo.BodyMedium, color = palette.OnSurfaceVariant)
                    Text(user.role.backendValue, style = typo.LabelMedium, color = palette.Primary)
                }
                androidx.compose.material3.IconButton(onClick = onEditClick) {
                    Icon(Icons.Default.ArrowForwardIos, contentDescription = "Modifier", tint = palette.OnSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun EmailCard(
    email: String,
    verified: Boolean,
    onChangeClick: () -> Unit,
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
                Icon(Email, contentDescription = null, tint = palette.Primary, modifier = Modifier.size(spacing.IconMd))
                Column {
                    Text("Adresse email", style = typo.LabelMedium, color = palette.OnSurfaceVariant)
                    Text(email, style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium))
                }
            }
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)) {
                if (verified) {
                    androidx.compose.material3.AssistChip(
                        onClick = {},
                        label = { Text("Vérifié", style = sectTypography().LabelSmall) },
                        leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = sectColors().Success, modifier = Modifier.size(sectSpacing().IconXs)) },
                        colors = androidx.compose.material3.AssistChipDefaults.colors(
                            containerColor = sectColors().Success.copy(alpha = 0.15f),
                            contentColor = sectColors().Success,
                        ),
                    )
                }
                androidx.compose.material3.TextButton(onClick = onChangeClick) {
                    Text("Modifier", style = sectTypography().LabelLarge, color = sectColors().Primary)
                }
            }
        }
    }
}

@Composable
fun SecurityItemCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(onClick = onClick, variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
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
            Icon(Icons.Default.ArrowForwardIos, contentDescription = null, tint = palette.OnSurfaceVariant)
        }
    }
}

@Composable
fun DataPrivacyCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color = sectColors().Primary,
    onClick: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(onClick = onClick, variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(),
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
            Icon(Icons.Default.ArrowForwardIos, contentDescription = null, tint = palette.OnSurfaceVariant)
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