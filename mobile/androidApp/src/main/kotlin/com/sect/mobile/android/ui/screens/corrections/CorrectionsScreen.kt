package com.sect.mobile.android.ui.screens.corrections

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
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.sect.mobile.android.ui.components.SectStatCard
import com.sect.mobile.android.ui.viewmodel.CorrectionsViewModel
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectTypography
import com.sect.mobile.shared.presentation.correction.CorrectionsUiEvent
import com.sect.mobile.shared.presentation.correction.CorrectionsUiState
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Corrections Screen — Liste des copies à corriger (Enseignant)
 *
 * Features :
 * - Header avec stats (à corriger, en cours, terminées, retournées)
 * - Badge priorité (A_CORRIGER = rouge, EN_COURS = jaune)
 * - Filtres par statut, épreuve
 * - Pull-to-refresh
 * - Temps réel : nouvelles copies apparaissent instantanément
 * - Navigation vers CorrectionDetailScreen
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CorrectionsScreen(
    viewModel: CorrectionsViewModel = koinViewModel(),
    onBackClick: () -> Unit,
    onSessionClick: (com.sect.mobile.shared.domain.model.CorrectionSession) -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            androidx.compose.material3.TopAppBar(
                title = { Text("Corrections", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold)) },
                navigationIcon = { androidx.compose.material3.IconButton(onClick = onBackClick) { Icon(Icons.Default.ArrowBack, contentDescription = "Retour") } },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(containerColor = palette.Surface),
            )
        }
    ) { paddingValues ->
        when (uiState) {
            is CorrectionsUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                    ProgressIndicator(color = palette.Primary)
                }
            }
            is CorrectionsUiState.Error -> {
                ErrorScreen(message = uiState.message, onRetry = viewModel::loadSessions, palette = palette, spacing = spacing, typo = typo, modifier = Modifier.padding(paddingValues))
            }
            is CorrectionsUiState.Success -> {
                val sessions = uiState.sessions
                val pendingCount = sessions.count { it.statut == "A_CORRIGER" }
                val inProgressCount = sessions.count { it.statut == "EN_COURS" }
                val completedCount = sessions.count { it.statut == "CORRIGEE" }
                val returnedCount = sessions.count { it.statut == "RETOURNEE" }

                Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                    // ── Stats Header ──
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
                    ) {
                        SectStatCard(value = pendingCount.toString(), label = "À corriger", icon = { Icon(PriorityHigh, null, tint = palette.Error) }, modifier = Modifier.weight(1f))
                        SectStatCard(value = inProgressCount.toString(), label = "En cours", icon = { Icon(HourglassTop, null, tint = palette.Warning) }, modifier = Modifier.weight(1f))
                        SectStatCard(value = completedCount.toString(), label = "Corrigées", icon = { Icon(CheckCircle, null, tint = palette.Success) }, modifier = Modifier.weight(1f))
                        SectStatCard(value = returnedCount.toString(), label = "Retournées", icon = { Icon(Icons.Default.Reply, null, tint = palette.Info) }, modifier = Modifier.weight(1f))
                    }

                    // ── List ──
                    if (sessions.isEmpty()) {
                        EmptyState(
                            icon = Icons.Default.AssignmentTurnedIn,
                            title = "Aucune copie à corriger",
                            subtitle = "Les soumissions d'étudiants apparaîtront ici",
                            actionText = "Rafraîchir",
                            onAction = viewModel::refresh,
                            palette = palette, spacing = spacing, typo = typo,
                            modifier = Modifier.fillMaxSize().padding(paddingValues)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.ScreenPadding),
                            verticalArrangement = Arrangement.spacedBy(spacing.GapMd)
                        ) {
                            items(sessions) { session ->
                                item {
                                    CorrectionSessionCard(
                                        session = session,
                                        onClick = { onSessionClick(session) },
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
// SESSION CARD
// ════════════════════════════════════════════════════════════════

@Composable
fun CorrectionSessionCard(
    session: com.sect.mobile.shared.domain.model.CorrectionSession,
    onClick: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val status = when (session.statut) {
        "A_CORRIGER" -> SessionStatus.PENDING
        "EN_COURS" -> SessionStatus.IN_PROGRESS
        "CORRIGEE" -> SessionStatus.COMPLETED
        "RETOURNEE" -> SessionStatus.RETURNED
        else -> SessionStatus.PENDING
    }

    SectCard(onClick = onClick, variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.padding(spacing.CardPadding)) {
            // Header: Étudiant + Statut
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                    Box(
                        modifier = Modifier.size(spacing.AvatarMd)
                            .background(palette.Primary.copy(alpha = 0.15f), com.sect.mobile.shared.designsystem.sectShapes().Circle)
                    ) {
                        Icon(Person, contentDescription = null, tint = palette.Primary, modifier = Modifier.size(spacing.IconLg).align(Alignment.Center))
                    }
                    Column {
                        Text(session.etudiantNom ?: "Étudiant", style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium))
                        Text(session.epreuveTitre ?: "Épreuve", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                    }
                }
                StatusBadge(status = status, palette = palette, spacing = spacing, typo = typo)
            }

            // Meta: Date soumission + Note actuelle
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapSm))
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
            ) {
                MetaItem(icon = Icons.Default.CalendarToday, text = session.dateSoumission?.substring(0, 16) ?: "—", palette = palette, typo = typo)
                MetaItem(icon = Icons.Default.Grade, text = session.noteActuelle?.let { "${it}/${session.noteMax ?: 20}" } ?: "Non notée", palette = palette, typo = typo)
                MetaItem(icon = Icons.Default.Timer, text = "${session.dureePassage ?: 0} min", palette = palette, typo = typo)
            }

            // Progress bar (questions notées / total)
            if (session.totalQuestions > 0) {
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapSm))
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${session.questionsNotees}/${session.totalQuestions} notées", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                    androidx.compose.foundation.layout.ProgressIndicator(
                        progress = session.totalQuestions.toFloat() / session.totalQuestions.coerceAtLeast(1),
                        color = palette.Primary,
                        modifier = Modifier.weight(1f).padding(start = spacing.GapMd)
                    )
                }
            }
        }
    }
}

enum class SessionStatus { PENDING, IN_PROGRESS, COMPLETED, RETURNED }

@Composable
fun StatusBadge(
    status: SessionStatus,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val (label, color) = when (status) {
        SessionStatus.PENDING -> ("À corriger", palette.Error)
        SessionStatus.IN_PROGRESS -> ("En cours", palette.Warning)
        SessionStatus.COMPLETED -> ("Corrigée", palette.Success)
        SessionStatus.RETURNED -> ("Retournée", palette.Info)
    }
    androidx.compose.material3.AssistChip(
        onClick = {},
        label = { Text(label, style = typo.LabelSmall) },
        colors = androidx.compose.material3.AssistChipDefaults.colors(
            containerColor = color.copy(alpha = 0.15f),
            contentColor = color,
        ),
    )
}

@Composable
fun MetaItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    androidx.compose.foundation.layout.Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.GapXxs)
    ) {
        Icon(icon, contentDescription = null, tint = palette.OnSurfaceVariant, modifier = Modifier.size(spacing.IconXs))
        Text(text, style = typo.BodySmall, color = palette.OnSurfaceVariant)
    }
}

// ═════════════════════════════════════════════════════════════════
// EMPTY / ERROR
// ════════════════════════════════════════════════════════════════

@Composable
fun EmptyState(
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