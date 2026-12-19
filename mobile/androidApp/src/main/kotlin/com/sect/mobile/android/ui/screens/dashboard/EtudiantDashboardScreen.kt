package com.sect.mobile.android.ui.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.sect.mobile.android.ui.viewmodel.DashboardViewModel
import com.sect.mobile.android.ui.viewmodel.UiState
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectTypography
import com.sect.mobile.shared.domain.model.EtudiantStats
import com.sect.mobile.shared.presentation.dashboard.DashboardUiState
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Étudiant Dashboard — Écran d'accueil étudiant
 *
 * Sections :
 * - Header : Bienvenue + avatar
 * - KPIs (4 cartes) : À venir, Terminées, Moyenne, Meilleure
 * - Session en cours (alerte si examen actif)
 * - Épreuves à venir (liste horizontale)
 * - Résultats récents
 * - Performance par type de question
 * - Actions rapides (raccourcis)
 * - Pull-to-refresh
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EtudiantDashboardScreen(
    viewModel: DashboardViewModel = koinViewModel(),
    onNavigateToEpreuves: () -> Unit,
    onNavigateToResultats: () -> Unit,
    onNavigateToMessagerie: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onStartSession: (String) -> Unit,
    onNavigateToExamPrep: () -> Unit = {},
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val user by viewModel.user.collectAsStateWithLifecycle()

    // Pull-to-refresh state
    var refreshing by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(palette.Background)) {
        when (uiState) {
            is DashboardUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ProgressIndicator(color = palette.Primary)
                }
            }
            is DashboardUiState.Error -> {
                ErrorScreen(message = uiState.message, onRetry = { viewModel.refresh() })
            }
            is DashboardUiState.Success -> {
                val stats = uiState.etudiantStats
                RefreshableColumn(
                    refreshing = refreshing,
                    onRefresh = { refreshing = true; viewModel.refresh(); refreshing = false }
                ) {
                    DashboardContent(
                        user = user!!,
                        stats = stats,
                        palette = palette,
                        spacing = spacing,
                        typo = typo,
                        motion = motion,
                        onNavigateToEpreuves = onNavigateToEpreuves,
                        onNavigateToResultats = onNavigateToResultats,
                        onNavigateToMessagerie = onNavigateToMessagerie,
                        onNavigateToProfile = onNavigateToProfile,
                        onNavigateToExamPrep = onNavigateToExamPrep,
                        onStartSession = onStartSession,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardContent(
    user: com.sect.mobile.shared.domain.model.User,
    stats: EtudiantStats?,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
    motion: com.sect.mobile.shared.designsystem.tokens.SectMotion,
    onNavigateToEpreuves: () -> Unit,
    onNavigateToResultats: () -> Unit,
    onNavigateToMessagerie: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToExamPrep: () -> Unit,
    onStartSession: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(spacing.GapLg)
    ) {
        // ── Header : Bienvenue + Avatar ──
        item {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Bonjour, ${user.displayName} 👋", style = typo.HeadlineSmall.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    Text("Étudiant · ${user.niveau?.backendValue ?: "Niveau non défini"}", style = typo.BodyMedium, color = palette.OnSurfaceVariant)
                }
                Box(
                    modifier = Modifier.size(spacing.AvatarLg)
                        .background(palette.PrimaryContainer, com.sect.mobile.shared.designsystem.sectShapes().Circle)
                ) {
                    Text(user.initials, style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold, color = palette.OnPrimaryContainer), modifier = Modifier.fillMaxSize().wrapContentSize(Alignment.Center))
                }
            }
        }

        // ── KPIs (4 cartes) ──
        item {
            stats?.let { s ->
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
                ) {
                    SectStatCard(value = s.nbEpreuvesAVenir.toString(), label = "À venir", icon = { Icon(Icons.Default.Event, null, tint = palette.Primary) }, modifier = Modifier.weight(1f))
                    SectStatCard(value = s.nbEpreuvesTerminees.toString(), label = "Terminées", icon = { Icon(Icons.Default.CheckCircle, null, tint = palette.Tertiary) }, modifier = Modifier.weight(1f))
                    SectStatCard(value = "%.1f".format(s.moyenne), label = "Moyenne", icon = { Icon(Icons.Default.TrendingUp, null, tint = palette.Secondary) }, modifier = Modifier.weight(1f))
                    SectStatCard(value = "%.1f".format(s.meilleureNote), label = "Meilleure", icon = { Icon(Icons.Default.Star, null, tint = palette.Warning) }, modifier = Modifier.weight(1f))
                }
            }
        }

        // ── Session en cours (alerte) ──
        item {
            stats?.sessionEnCours?.let { session ->
                SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.PrimaryContainer, palette.OnPrimaryContainer)) {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.padding(spacing.CardPadding),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Timer, null, tint = palette.OnPrimaryContainer, modifier = Modifier.size(spacing.IconLg))
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapMd))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Examen en cours", style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold), color = palette.OnPrimaryContainer)
                            Text(session.epreuveTitre, style = typo.BodyMedium, color = palette.OnPrimaryContainer)
                        }
                        SectButton(text = "Reprendre", onClick = { onStartSession(session.id) }, variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined, size = com.sect.mobile.android.ui.components.ButtonSize.Small, colors = com.sect.mobile.android.ui.components.ButtonColors(palette.PrimaryContainer, palette.OnPrimaryContainer, palette.PrimaryContainer.copy(alpha = 0.5f), palette.OnPrimaryContainer.copy(alpha = 0.5f)))
                    }
                }
            }
        }

        // ── Épreuves à venir ──
        item {
            Text("Épreuves à venir", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
        }
        item {
            stats?.epreuvesAVenir?.take(5)?.let { epreuves ->
                if (epreuves.isEmpty()) {
                    EmptyState(icon = Icons.Default.EventBusy, title = "Aucune épreuve à venir", subtitle = "Vos prochaines évaluations apparaîtront ici", actionText = "Voir toutes", onAction = onNavigateToEpreuves)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        verticalArrangement = Arrangement.spacedBy(spacing.GapSm)
                    ) {
                        items(epreuves) { epreuve ->
                            EpreuveAVenirCard(epreuve = epreuve, onClick = { onStartSession(epreuve.id) }, palette = palette, spacing = spacing, typo = typo)
                        }
                    }
                }
            }
        }

        // ── Résultats récents ──
        item {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Résultats récents", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                TextButton(onClick = onNavigateToResultats) { Text("Voir tout", style = typo.LabelMedium, color = palette.Primary) }
            }
        }
        item {
            stats?.resultatsRecents?.take(5)?.let { resultats ->
                if (resultats.isEmpty()) {
                    EmptyState(icon = Icons.Default.Assessment, title = "Aucun résultat", subtitle = "Vos notes apparaîtront après correction", actionText = "Voir résultats", onAction = onNavigateToResultats)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(spacing.GapSm)
                    ) {
                        items(resultats) { resultat ->
                            ResultatRecentCard(resultat = resultat, onClick = onNavigateToResultats, palette = palette, spacing = spacing, typo = typo)
                        }
                    }
                }
            }
        }

        // ── Performance par type ──
        item {
            Text("Performance par type", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
        }
        item {
            stats?.performanceParType?.take(5)?.let { perf ->
                if (perf.isEmpty()) {
                    EmptyState(icon = Icons.Default.Insights, title = "Pas encore de données", subtitle = "Passez des épreuves pour voir vos performances", actionText = "Voir épreuves", onAction = onNavigateToEpreuves)
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(spacing.GapSm)
                    ) {
                        items(perf) { p ->
                            PerformanceTypeCard(p = p, palette = palette, spacing = spacing, typo = typo)
                        }
                    }
                }
            }
        }

        // ── Actions rapides ──
        item {
            SectKenteDivider(pattern = com.sect.mobile.android.ui.components.KentePattern.Diamonds)
        }
        item {
            Text("Actions rapides", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
        }
        item {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
            ) {
                QuickActionCard(icon = Icons.Default.Psychology, label = "Prépa examens", color = palette.Primary, onClick = onNavigateToExamPrep, modifier = Modifier.weight(1f))
                QuickActionCard(icon = Icons.Default.Assessment, label = "Mes résultats", color = palette.Tertiary, onClick = onNavigateToResultats, modifier = Modifier.weight(1f))
            }
        }
        item {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
            ) {
                QuickActionCard(icon = Icons.Default.WorkOutline, label = "Mes épreuves", color = palette.Secondary, onClick = onNavigateToEpreuves, modifier = Modifier.weight(1f))
                QuickActionCard(icon = Icons.Default.Chat, label = "Messages", color = palette.Info, onClick = onNavigateToMessagerie, modifier = Modifier.weight(1f))
            }
        }

        // Bottom padding
        item { androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.Xxl)) }
    }
}

// ════════════════════════════════════════════════════════════════
// COMPOSANTS PRIVÉS
// ═══════════════════════════════════════════════════════════════

@Composable
private fun EpreuveAVenirCard(
    epreuve: com.sect.mobile.shared.domain.model.EpreuveAVenirEtudiant,
    onClick: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(onClick = onClick, variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.padding(spacing.CardPadding)) {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Event, null, tint = palette.Tertiary, modifier = Modifier.size(spacing.IconMd))
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapMd))
                Column(modifier = Modifier.weight(1f)) {
                    Text(epreuve.titre, style = typo.TitleMedium.copy(fontWeight = FontWeight.Medium), maxLines = 1)
                    Text("${epreuve.date} · ${epreuve.duree} min", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                }
            }
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapSm))
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Prof: ${epreuve.enseignant}", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                Text("${epreuve.nbQuestions} q · ${epreuve.totalPoints.toInt()} pts", style = typo.BodySmall.copy(fontWeight = FontWeight.Medium), color = palette.Primary)
            }
        }
    }
}

@Composable
private fun ResultatRecentCard(
    resultat: com.sect.mobile.shared.domain.model.ResultatRecent,
    onClick: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val scoreColor = when {
        resultat.score >= 15 -> palette.Success
        resultat.score >= 10 -> palette.Warning
        else -> palette.Error
    }

    SectCard(onClick = onClick, variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        androidx.compose.foundation.layout.Row(modifier = Modifier.padding(spacing.CardPadding), verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier.size(56.dp).padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("%.0f".format(resultat.score), style = typo.HeadlineSmall.copy(fontWeight = FontWeight.Bold), color = scoreColor)
                Text("/ 20", style = typo.LabelSmall, color = palette.OnSurfaceVariant)
            }
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapMd))
            Column(modifier = Modifier.weight(1f)) {
                Text(resultat.titre, style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium), maxLines = 1)
                Text("Prof: ${resultat.enseignant}", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                resultat.resultat?.let { detail ->
                    Text("${detail.scoreFinal}/${detail.totalPossible}", style = typo.BodySmall.copy(fontWeight = FontWeight.Medium), color = palette.Primary)
                }
            }
            androidx.compose.material3.AssistChip(onClick = {}, label = { Text(resultat.statut, style = typo.LabelSmall) })
        }
    }
}

@Composable
private fun PerformanceTypeCard(
    p: com.sect.mobile.shared.domain.model.PerformanceType,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        androidx.compose.foundation.layout.Row(modifier = Modifier.padding(spacing.CardPadding), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(p.type, style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium))
                Text("${p.nbReponses} réponses", style = typo.BodySmall, color = palette.OnSurfaceVariant)
            }
            Text("%.1f/20".format(p.moyenne), style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold), color = palette.Primary)
        }
    }
}

@Composable
private fun QuickActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SectCard(onClick = onClick, modifier = modifier.fillMaxWidth().height(100.dp), variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.fillMaxSize().padding(spacing.CardPadding), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = color, modifier = Modifier.size(spacing.IconXl))
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapSm))
            Text(label, style = typo.LabelLarge.copy(fontWeight = FontWeight.Medium), color = color, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
private fun EmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionText: String,
    onAction: () -> Unit,
) {
    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(sectColors().SurfaceVariant, sectColors().OnSurfaceVariant)) {
        Column(modifier = Modifier.fillMaxWidth().padding(spacing.CardPadding), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
            Icon(icon, null, tint = sectColors().OnSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
            Text(title, style = sectTypography().TitleMedium)
            Text(subtitle, style = sectTypography().BodyMedium, color = sectColors().OnSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            SectButton(text = actionText, onClick = onAction, variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined, size = com.sect.mobile.android.ui.components.ButtonSize.Medium)
        }
    }
}

@Composable
private fun ErrorScreen(message: String, onRetry: () -> Unit) {
    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(sectColors().ErrorContainer, sectColors().OnErrorContainer), modifier = Modifier.padding(spacing.ScreenPadding)) {
        Column(modifier = Modifier.fillMaxWidth().padding(spacing.CardPadding), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
            Icon(Icons.Default.Error, null, tint = sectColors().Error, modifier = Modifier.size(48.dp))
            Text("Erreur", style = sectTypography().HeadlineSmall)
            Text(message, style = sectTypography().BodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            SectButton(text = "Réessayer", onClick = onRetry, variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled, size = com.sect.mobile.android.ui.components.ButtonSize.Large)
        }
    }
}

// ════════════════════════════════════════════════════════════════
// REFRESHABLE COLUMN
// ═══════════════════════════════════════════════════════════════

@Composable
private fun RefreshableColumn(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    content: @Composable () -> Unit,
) {
    // Simplified - utiliser androidx.compose.material3.pulltorefresh.PullToRefreshBox en production
    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
        content()
        if (refreshing) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                ProgressIndicator(color = sectColors().Primary)
            }
        }
    }
}