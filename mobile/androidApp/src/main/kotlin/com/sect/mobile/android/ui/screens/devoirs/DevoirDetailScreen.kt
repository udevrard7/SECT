package com.sect.mobile.android.ui.screens.devoirs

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
import androidx.compose.material.icons.filed.FileDownload
import androidx.compose.material.icons.filled.Info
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
import com.sect.mobile.shared.domain.model.Devoir
import com.sect.mobile.shared.domain.model.Soumission
import com.sect.mobile.shared.domain.model.StatutDevoir
import com.sect.mobile.shared.presentation.travail.TravailViewModel
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Devoir Detail Screen — Détail complet d'un devoir
 *
 * Sections :
 * - Header : Titre, statut, actions (enseignant: modifier, soumissions, supprimer)
 * - Infos : Dates, type, note max, consignes, fichiers autorisés
 * - Description
 * - Étudiant : Bouton "Soumettre" si dans les dates
 * - Enseignant : Liste soumissions + actions (télécharger, noter, IA grading)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevoirDetailScreen(
    devoirId: String,
    onBack: () -> Unit,
    isEnseignant: Boolean = true,
    viewModel: TravailViewModel = koinViewModel(),
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val devoirsState by viewModel.devoirsState.collectAsStateWithLifecycle()
    val devoir = devoirsState.result?.items?.find { it.id == devoirId }

    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            androidx.compose.material3.TopAppBar(
                title = { Text(devoir?.titre ?: "Devoir", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), maxLines = 1) },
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
            devoir == null -> {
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
                        val status = StatutDevoir.fromBackend(devoir.statut)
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
                                        Text("Type: ${devoir.typeDevoir}", style = typo.BodySmall, color = status.color.copy(alpha = 0.8f))
                                    }
                                }
                                if (isEnseignant) {
                                    SectButton(text = "Soumissions", onClick = { /* Navigate to submissions */ }, variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined, size = com.sect.mobile.android.ui.components.ButtonSize.Small)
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
                                InfoRow(icon = CalendarMonth, label = "Période", value = "${devoir.dateDebut.toLocalDateTime().toLocalDate()} → ${devoir.dateFin.toLocalDateTime().toLocalDate()}", palette = palette, spacing = spacing, typo = typo)
                                InfoRow(icon = Icons.Default.School, label = "Type", value = devoir.typeDevoir, palette = palette, spacing = spacing, typo = typo)
                                InfoRow(icon = Icons.Default.Grade, label = "Note max", value = "${devoir.noteMax?.toInt() ?: 20}/20", palette = palette, spacing = spacing, typo = typo)
                                InfoRow(icon = Icons.Default.Description, label = "Fichiers autorisés", value = devoir.fichiersAutorises?.joinToString(", ") ?: "—", palette = palette, spacing = spacing, typo = typo)
                                InfoRow(icon = Icons.Default.Storage, label = "Taille max/fichier", value = "${devoir.tailleMaxMo} Mo", palette = palette, spacing = spacing, typo = typo)
                            }
                        }
                    }

                    // ── Consignes ──
                    item {
                        Text("Consignes", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                            Text(devoir.consignes ?: "Aucune consigne fournie", style = typo.BodyMedium, color = palette.OnSurface, modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth())
                        }
                    }

                    // ── Actions selon rôle ──
                    if (!isEnseignant) {
                        // Étudiant : Soumettre
                        item {
                            val now = kotlinx.datetime.Clock.System.now().toLocalDateTime()
                            val canSubmit = now >= devoir.dateDebut.toLocalDateTime() && now <= devoir.dateFin.toLocalDateTime()

                            if (canSubmit) {
                                SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.PrimaryContainer, palette.OnPrimaryContainer)) {
                                    androidx.compose.foundation.layout.Row(
                                        modifier = Modifier.padding(spacing.CardPadding),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text("Soumettre votre devoir", style = typo.TitleMedium.copy(fontWeight = FontWeight.Bold), color = palette.OnPrimaryContainer)
                                            Text("Date limite : ${devoir.dateFin.toLocalDateTime().toLocalDate()}", style = typo.BodySmall, color = palette.OnPrimaryContainer.copy(alpha = 0.8f))
                                        }
                                        SectButton(text = "Soumettre", onClick = { /* Open submit dialog */ }, variant = com.sect.mobile.android.ui.components.ButtonVariant.Filled, size = com.sect.mobile.android.ui.components.ButtonSize.Medium)
                                    }
                                }
                            } else {
                                SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.SurfaceVariant, palette.OnSurfaceVariant)) {
                                    Text("Soumission non disponible", style = typo.TitleMedium, color = palette.OnSurfaceVariant, modifier = Modifier.padding(spacing.CardPadding))
                                    Text(if (now < devoir.dateDebut.toLocalDateTime()) "Ouverture le ${devoir.dateDebut.toLocalDateTime().toLocalDate()}" else "Date limite dépassée", style = typo.BodyMedium, color = palette.OnSurfaceVariant, modifier = Modifier.padding(spacing.CardPadding))
                                }
                            }
                        }
                    } else {
                        // Enseignant : Voir soumissions
                        item {
                            SectButton(text = "Voir les soumissions (${0})", onClick = { /* Navigate to submissions list */ }, variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined, leadingIcon = { Icon(Assignment, null) }, size = com.sect.mobile.android.ui.components.ButtonSize.Large, modifier = Modifier.fillMaxWidth())
                        }
                    }

                    // Bottom padding
                    item { androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.Xxl)) }
                }

                // Delete confirmation
                if (showDeleteConfirm) {
                    AlertDialog(
                        onDismissRequest = { showDeleteConfirm = false },
                        title = { Text("Supprimer le devoir", style = typo.TitleLarge) },
                        text = { Text("Cette action est irréversible. Êtes-vous sûr ?", style = typo.BodyMedium) },
                        confirmButton = { TextButton(onClick = { /* Delete */ showDeleteConfirm = false }) { Text("Supprimer", style = typo.LabelLarge, color = palette.Error) } },
                        dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Annuler", style = typo.LabelLarge) } },
                    )
                }
            }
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
private fun StatutDevoir.icon: androidx.compose.ui.graphics.vector.ImageVector = when (this) {
    StatutDevoir.BROUILLON -> Icons.Default.Edit
    StatutDevoir.PUBLIE -> Icons.Default.Visibility
    StatutDevoir.FERME -> Icons.Default.Lock
    StatutDevoir.ARCHIVE -> Icons.Default.Archive
}