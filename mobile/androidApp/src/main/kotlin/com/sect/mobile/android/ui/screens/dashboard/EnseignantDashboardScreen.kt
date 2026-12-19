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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectTypography
import com.sect.mobile.shared.domain.model.EnseignantStats
import com.sect.mobile.shared.presentation.dashboard.DashboardUiState
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Enseignant Dashboard — Écran d'accueil enseignant
 *
 * Sections :
 * - Header : Bienvenue + avatar
 * - KPIs (4 cartes) : Documents, Questions, Épreuves, Corrections en attente
 * - Corrections en attente (liste avec badge)
 * - Épreuves récentes
 * - Épreuves à venir
 * - Performance par épreuve
 * - Actions rapides (Créer épreuve, Créer devoir, Corrections, Messages)
 * - Pull-to-refresh
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnseignantDashboardScreen(
    viewModel: DashboardViewModel = koinViewModel(),
    onNavigateToEpreuves: () -> Unit,
    onNavigateToMessagerie: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToCorrections: () -> Unit,
    onNavigateToTravail: () -> Unit,
    onCreateEpreuve: () -> Unit,
    onCreateDevoir: () -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val user by viewModel.user.collectAsStateWithLifecycle()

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
                val stats = uiState.enseignantStats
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
                        onNavigateToMessagerie = onNavigateToMessagerie,
                        onNavigateToProfile = onNavigateToProfile,
                        onNavigateToCorrections = onNavigateToCorrections,
                        onNavigateToTravail = onNavigateToTravail,
                        onCreateEpreuve = onCreateEpreuve,
                        onCreateDevoir = onCreateDevoir,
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
    stats: EnseignantStats?,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
    motion: com.sect.mobile.shared.designsystem.tokens.SectMotion,
    onNavigateToEpreuves: () -> Unit,
    onNavigateToMessagerie: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToCorrections: () -> Unit,
    onNavigateToTravail: () -> Unit,
    onCreateEpreuve: () -> Unit,
    onCreateDevoir: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(spacing.GapLg)
    ) {
        // ── Header ──
        item {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Bonjour, ${user.displayName} 👋", style = typo.HeadlineSmall.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    Text("Enseignant", style = typo.BodyMedium, color = palette.OnSurfaceVariant)
                }
                Box(modifier = Modifier.size(spacing.AvatarLg).background(palette.PrimaryContainer, com.sect.mobile.shared.designsystem.sectShapes().Circle)) {
                    Text(user.initials, style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold, color = palette.OnPrimaryContainer), modifier = Modifier.fillMaxSize().wrapContentSize(Alignment.Center))
                }
            }
        }

        // ── KPIs (4 cartes) ──
        item {
            stats?.let { s ->
                androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                    SectStatCard(value = s.nbDocuments.toString(), label = "Documents", icon = { Icon(Icons.Default.Description, null, tint = palette.Primary) }, modifier = Modifier.weight(1f))
                    SectStatCard(value = s.nbQuestionsTotal.toString(), label = "Questions", icon = { Icon(Icons.Default.Help, null, tint = palette.Tertiary) }, modifier = Modifier.weight(1f))
                    SectStatCard(value = s.nbEpreuves.toString(), label = "Épreuves", icon = { Icon(Icons.Default.Quiz, null, tint = palette.Secondary) }, modifier = Modifier.weight(1f))
                    SectStatCard(value = s.nbCorrectionsEnAttente.toString(), label = "À corriger", icon = { Icon(Icons.Default.AssignmentTurnedIn, null, tint = if (s.nbCorrectionsEnAttente > 0) palette.Warning else palette.Success) }, modifier = Modifier.weight(1f))
                }
            }
        }

        // ── Corrections en attente (priorité) ──
        item {
            if ((stats?.nbCorrectionsEnAttente ?: 0) > 0) {
                SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.Warning.copy(alpha = 0.1f), palette.OnSurface)) {
                    androidx.compose.foundation.layout.Row(modifier = Modifier.padding(spacing.CardPadding), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PriorityHigh, null, tint = palette.Warning, modifier = Modifier.size(spacing.IconLg))
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapMd))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${stats.nbCorrectionsEnAttente} copie(s) à corriger", style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                            Text("Vos étudiants attendent leur note", style = typo.BodyMedium, color = palette.OnSurfaceVariant)
                        }
                        SectButton(text = "Corriger", onClick = onNavigateToCorrections, variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled, size = com.sect.mobile.android.ui.components.ButtonSize.Medium)
                    }
                }
            }
        }

        // ── Épreuves récentes ──
        item {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Épreuves récentes", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                TextButton(onClick = onNavigateToEpreuves) { Text("Voir tout", style = typo.LabelMedium, color = palette.Primary) }
            }
        }
        item {
            stats?.recentEpreuves?.take(5)?.let { epreuves ->
                if (epreuves.isEmpty()) {
                    EmptyState(icon = Icons.Default.Quiz, title = "Aucune épreuve créée", subtitle = "Commencez par créer votre première évaluation", actionText = "Créer une épreuve", onAction = onCreateEpreuve)
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.GapSm)) {
                        items(epreuves) { epreuve ->
                            RecentEpreuveCard(epreuve = epreuve, palette = palette, spacing = spacing, typo = typo)
                        }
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
                    EmptyState(icon = Icons.Default.Event, title = "Aucune épreuve planifiée", subtitle = "Programmez vos prochaines évaluations", actionText = "Créer une épreuve", onAction = onCreateEpreuve)
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.GapSm)) {
                        items(epreuves) { epreuve ->
                            EpreuveAVenirEnseignantCard(epreuve = epreuve, palette = palette, spacing = spacing, typo = typo)
                        }
                    }
                }
            }
        }

        // ── Performance par épreuve ──
        item {
            Text("Performance par épreuve", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
        }
        item {
            stats?.performanceParEpreuve?.take(5)?.let { perf ->
                if (perf.isEmpty()) {
                    EmptyState(icon = Icons.Default.Insights, title = "Pas encore de données", subtitle = "Les statistiques apparaîtront après les premières corrections", actionText = "Voir épreuves", onAction = onNavigateToEpreuves)
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.GapSm)) {
                        items(perf) { p ->
                            PerformanceEpreuveCard(p = p, palette = palette, spacing = spacing, typo = typo)
                        }
                    }
                }
            }
        }

        // ── Évolution moyennes ──
        item {
            Text("Évolution des moyennes", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
        }
        item {
            stats?.evolutionMoyennes?.take(6)?.let { evol ->
                if (evol.isNotEmpty()) {
                    EvolutionChart(data = evol, palette = palette, spacing = spacing, typo = typo)
                }
            }
        }

        // ── Actions rapides ──
        item { SectKenteDivider(pattern = com.sect.mobile.android.ui.components.KentePattern.Diamonds) }
        item { Text("Actions rapides", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface) }
        item {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                QuickActionCard(icon = Icons.Default.Add, label = "Créer épreuve", color = palette.Primary, onClick = onCreateEpreuve, modifier = Modifier.weight(1f))
                QuickActionCard(icon = Icons.Default.Assignment, label = "Créer devoir", color = palette.Secondary, onClick = onCreateDevoir, modifier = Modifier.weight(1f))
            }
        }
        item {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                QuickActionCard(icon = Icons.Default.AssignmentTurnedIn, label = "Corrections", color = if ((stats?.nbCorrectionsEnAttente ?: 0) > 0) palette.Warning else palette.Tertiary, onClick = onNavigateToCorrections, modifier = Modifier.weight(1f), badge = stats?.nbCorrectionsEnAttente)
                QuickActionCard(icon = Icons.Default.Chat, label = "Messages", color = palette.Info, onClick = onNavigateToMessagerie, modifier = Modifier.weight(1f))
            }
        }
        item { androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.Xxl)) }
    }
}

// ════════════════════════════════════════════════════════════════
// COMPOSANTS PRIVÉS
// ═══════════════════════════════════════════════════════════════

@Composable
private fun RecentEpreuveCard(
    epreuve: com.sect.mobile.shared.domain.model.RecentEpreuve,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val statusColor = when (epreuve.statut) {
        "EN_COURS" -> palette.Primary
        "TERMINEE", "CLOTUREE" -> palette.Success
        "BROUILLON" -> palette.OnSurfaceVariant
        else -> palette.OnSurfaceVariant
    }

    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.padding(spacing.CardPadding)) {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(epreuve.titre, style = typo.TitleMedium.copy(fontWeight = FontWeight.Medium))
                    Text("${epreuve.nbParticipants} participant(s) · ${epreuve.date}", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                }
                androidx.compose.material3.AssistChip(onClick = {}, label = { Text(epreuve.statut, style = typo.LabelSmall) }, colors = androidx.compose.material3.AssistChipDefaults.colors(containerColor = statusColor.copy(alpha = 0.15f), contentColor = statusColor))
            }
            epreuve.moyenne?.let { m ->
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapSm))
                androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Moyenne : %.1f/20".format(m), style = typo.BodyMedium.copy(fontWeight = FontWeight.Medium), color = palette.Primary)
                    Text("Taux réussite : ${((m/20)*100).toInt()}%", style = typo.BodyMedium, color = palette.Tertiary)
                }
            }
        }
    }
}

@Composable
private fun EpreuveAVenirEnseignantCard(
    epreuve: com.sect.mobile.shared.domain.model.EpreuveAVenir,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.padding(spacing.CardPadding)) {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Event, null, tint = palette.Tertiary, modifier = Modifier.size(spacing.IconMd))
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapMd))
                Column(modifier = Modifier.weight(1f)) {
                    Text(epreuve.titre, style = typo.TitleMedium.copy(fontWeight = FontWeight.Medium))
                    Text("${epreuve.date} → ${epreuve.dateFin} · ${epreuve.duree} min", style = typo.BodySmall, color = palette.OnSurfaceVariant)
                }
                androidx.compose.material3.AssistChip(onClick = {}, label = { Text(epreuve.statut, style = typo.LabelSmall) }, colors = androidx.compose.material3.AssistChipDefaults.colors(containerColor = palette.Primary.copy(alpha = 0.15f), contentColor = palette.Primary))
            }
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapSm))
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${epreuve.nbParticipants} inscrit(s)", style = typo.BodySmall, color = palette.OnSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PerformanceEpreuveCard(
    p: com.sect.mobile.shared.domain.model.PerformanceData,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        androidx.compose.foundation.layout.Row(modifier = Modifier.padding(spacing.CardPadding), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(p.titre, style = typo.BodyLarge.copy(fontWeight = FontWeight.Medium))
                Text("Taux réussite : ${p.tauxReussite.toInt()}%", style = typo.BodySmall, color = palette.OnSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("%.1f/20".format(p.moyenne), style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold), color = palette.Primary)
            }
        }
    }
}

@Composable
private fun EvolutionChart(
    data: List<com.sect.mobile.shared.domain.model.EvolutionMoyenne>,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.padding(spacing.CardPadding)) {
            // Simple bar chart using rows
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)) {
                data.forEach { point ->
                    Column(modifier = Modifier.weight(1f).height(120.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((point.moyenne / 20 * 100).dp.coerceAtLeast(4.dp))
                                .background(palette.Primary, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        )
                        androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapXxs))
                        Text(point.mois, style = typo.LabelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        Text("%.1f".format(point.moyenne), style = typo.LabelSmall.copy(fontWeight = FontWeight.Medium), color = palette.Primary)
                    }
                }
            }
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
    badge: Int? = null,
) {
    SectCard(onClick = onClick, modifier = modifier.fillMaxWidth().height(100.dp), variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize().padding(spacing.CardPadding), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                androidx.compose.foundation.layout.Box(modifier = Modifier.size(spacing.IconXl)) {
                    Icon(icon, null, tint = color, modifier = Modifier.size(spacing.IconXl))
                    badge?.let { count ->
                        if (count > 0) {
                            androidx.compose.material3.Badge(
                                badgeContent = { Text(count.toString(), style = sectTypography().LabelSmall.copy(fontWeight = FontWeight.Bold), color = sectColors().OnError) },
                                colors = androidx.compose.material3.BadgeDefaults.badgeColors(containerColor = sectColors().Error),
                                shape = com.sect.mobile.shared.designsystem.sectShapes().Circle,
                            ) {}
                        }
                    }
                }
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapSm))
                Text(label, style = sectTypography().LabelLarge.copy(fontWeight = FontWeight.Medium), color = color, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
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

@Composable
private fun RefreshableColumn(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    content: @Composable () -> Unit,
) {
    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
        content()
        if (refreshing) {
            androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                ProgressIndicator(color = sectColors().Primary)
            }
        }
    }
}