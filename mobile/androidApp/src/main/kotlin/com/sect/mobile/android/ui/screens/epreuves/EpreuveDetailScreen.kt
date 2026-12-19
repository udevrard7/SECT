package com.sect.mobile.android.ui.screens.epreuves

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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectTypography
import com.sect.mobile.shared.domain.model.Epreuve
import com.sect.mobile.shared.domain.model.StatutEpreuve
import com.sect.mobile.shared.presentation.travail.TravailViewModel
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Épreuve Detail Screen — Détail complet d'une épreuve
 *
 * Sections :
 * - Header : Titre, statut, actions (modifier, dupliquer, supprimer, lancer)
 * - Infos : Dates, durée, session, niveau, note totale
 * - Description
 * - Documents liés
 * - Questions (aperçu)
 * - Actions selon statut : Lancer passation (étudiant), Corriger (enseignant)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpreuveDetailScreen(
    epreuveId: String,
    viewModel: TravailViewModel = koinViewModel(),
    onStartPassation: (String) -> Unit,
    onBack: () -> Unit,
    isEnseignant: Boolean = true,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val epreuvesState by viewModel.epreuvesState.collectAsStateWithLifecycle()
    val epreuve = epreuvesState.result?.items?.find { it.id == epreuveId }

    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            androidx.compose.material3.TopAppBar(
                title = { Text(epreuve?.titre ?: "Épreuve", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(ArrowBack, contentDescription = "Retour") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.Surface),
                actions = {
                    if (isEnseignant) {
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.padding(end = spacing.GapSm),
                            horizontalArrangement = Arrangement.spacedBy(spacing.GapXxs)
                        ) {
                            IconButton(onClick = { /* Edit */ }) { Icon(Edit, contentDescription = "Modifier") }
                            IconButton(onClick = { /* Duplicate */ }) { Icon(ContentCopy, contentDescription = "Dupliquer") }
                            IconButton(onClick = { showDeleteConfirm = true }) { Icon(Delete, contentDescription = "Supprimer", tint = palette.Error) }
                        }
                    }
                },
            )
        }
    ) { paddingValues ->
        when {
            epreuve == null -> {
                Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                    ProgressIndicator(color = palette.Primary)
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing.GapLg)
                ) {
                    // ── Status Banner ──
                    item {
                        val status = StatutEpreuve.fromBackend(epreuve.statut)
                        SectCard(
                            variant = com.sect.mobile.android.ui.components.CardVariant.Filled,
                            colors = com.sect.mobile.android.ui.components.CardColors(status.color.copy(alpha = 0.15f), status.color),
                        ) {
                            androidx.compose.foundation.layout.Row(
                                modifier = Modifier.padding(spacing.CardPadding),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                                    Icon(status.icon, contentDescription = null, tint = status.color, modifier = Modifier.size(spacing.IconLg))
                                    Column {
                                        Text(status.label, style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold), color = status.color)
                                        Text("Session: ${epreuve.sessionExamen}", style = typo.BodySmall, color = status.color.copy(alpha = 0.8f))
                                    }
                                }
                                if (epreuve.statut == "PLANIFIEE" || epreuve.statut == "EN_COURS") {
                                    SectButton(
                                        text = if (isEnseignant) "Lancer" else "Commencer",
                                        onClick = { onStartPassation(epreuve.id) },
                                        variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled,
                                        size = com.sect.mobile.android.ui.components.ButtonSize.Small,
                                    )
                                }
                            }
                        }
                    }

                    // ── Infos principales ──
                    item {
                        Text("Informations", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                            Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                                InfoRow(icon = CalendarMonth, label = "Période", value = "${epreuve.dateDebut.toLocalDateTime().toLocalDate()} → ${epreuve.dateFin.toLocalDateTime().toLocalDate()}", palette = palette, spacing = spacing, typo = typo)
                                InfoRow(icon = Timer, label = "Durée", value = "${epreuve.duree} minutes", palette = palette, spacing = spacing, typo = typo)
                                InfoRow(icon = School, label = "Niveau", value = epreuve.niveau ?: "Non défini", palette = palette, spacing = spacing, typo = typo)
                                InfoRow(icon = Assignment, label = "Note totale", value = "${epreuve.noteTotal?.toInt() ?: 20}/20", palette = palette, spacing = spacing, typo = typo)
                                if (epreuve.delaiGrace > 0) {
                                    InfoRow(icon = Icons.Default.Schedule, label = "Délai de grâce", value = "${epreuve.delaiGrace} min", palette = palette, spacing = spacing, typo = typo)
                                }
                            }
                        }
                    }

                    // ── Options ──
                    item {
                        Text("Options", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                            Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapSm)) {
                                OptionRow(label = "Mélanger questions", enabled = epreuve.melangeQuestions, palette = palette, typo = typo)
                                OptionRow(label = "Mélanger propositions (QCM/QCU)", enabled = epreuve.melangePropositions, palette = palette, typo = typo)
                                OptionRow(label = "Bloquer retour arrière", enabled = epreuve.blocageRetour, palette = palette, typo = typo)
                            }
                        }
                    }

                    // ── Description ──
                    epreuve.description?.let { desc ->
                        item {
                            Text("Description", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                        }
                        item {
                            SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                                Text(desc, style = typo.BodyMedium, color = palette.OnSurface, modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth())
                            }
                        }
                    }

                    // ── Documents liés ──
                    item {
                        Text("Documents liés", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                            Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapSm)) {
                                Text("Aucun document lié pour le moment", style = typo.BodyMedium, color = palette.OnSurfaceVariant)
                                // TODO: List documents
                            }
                        }
                    }

                    // ── Questions (preview) ──
                    item {
                        Text("Questions (${epreuve.questionCount ?: 0})", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                            Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapSm)) {
                                Text("Les questions sont visibles en mode édition ou lors de la passation", style = typo.BodyMedium, color = palette.OnSurfaceVariant)
                                // TODO: Show questions preview
                            }
                        }
                    }

                    // Bottom padding
                    item { androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.Xxl)) }
                }
            }
        }

        // Delete confirmation dialog
        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("Supprimer l'épreuve", style = typo.TitleLarge) },
                text = { Text("Cette action est irréversible. Êtes-vous sûr ?", style = typo.BodyMedium) },
                confirmButton = {
                    TextButton(onClick = { /* Delete */ showDeleteConfirm = false }) { Text("Supprimer", style = typo.LabelLarge, color = palette.Error) }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) { Text("Annuler", style = typo.LabelLarge) }
                },
            )
        }
    }
}

// ════════════════════════════════════════════════════════════════
// COMPOSANTS PRIVÉS
// ═══════════════════════════════════════════════════════════════

@Composable
private fun InfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
    ) {
        Icon(icon, contentDescription = null, tint = palette.OnSurfaceVariant, modifier = Modifier.size(spacing.IconMd))
        Column {
            Text(label, style = typo.BodySmall, color = palette.OnSurfaceVariant)
            Text(value, style = typo.BodyMedium.copy(fontWeight = FontWeight.Medium), color = palette.OnSurface)
        }
    }
}

@Composable
private fun OptionRow(
    label: String,
    enabled: Boolean,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = typo.BodyMedium, color = palette.OnSurface)
        androidx.compose.material3.Icon(
            imageVector = if (enabled) Icons.Default.CheckCircle else Icons.Default.Visibility,
            contentDescription = null,
            tint = if (enabled) palette.Success else palette.OnSurfaceVariant.copy(alpha = 0.4f),
        )
    }
}

@Composable
private fun StatutEpreuve.icon: androidx.compose.ui.graphics.vector.ImageVector = when (this) {
    StatutEpreuve.BROUILLON -> Icons.Default.Edit
    StatutEpreuve.PLANIFIEE -> Icons.Default.CalendarMonth
    StatutEpreuve.EN_COURS -> Icons.Default.PlayArrow
    StatutEpreuve.TERMINEE, StatutEpreuve.CLOTUREE -> Icons.Default.CheckCircle
}