package com.sect.mobile.android.ui.screens.epreuves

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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sect.mobile.android.ui.components.SectButton
import com.sect.mobile.android.ui.components.SectCard
import com.sect.mobile.android.ui.components.SectKenteDivider
import com.sect.mobile.android.ui.components.SectTextField
import com.sect.mobile.android.ui.viewmodel.TravailViewModel
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectTypography
import com.sect.mobile.shared.domain.model.Epreuve
import com.sect.mobile.shared.domain.model.StatutEpreuve
import com.sect.mobile.shared.presentation.travail.TravailUiState
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.combine
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Épreuves Screen — Liste paginée avec filtres, recherche, tri
 *
 * Features :
 * - Barre de recherche temps réel (debounce 300ms)
 * - Filtres : Statut, Filière (chips)
 * - Tri : Date, Titre, Statut
 * - Pull-to-refresh + Infinite scroll
 * - Empty states contextuels
 * - Card par épreuve avec actions (détail, modifier, supprimer)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpreuvesScreen(
    viewModel: TravailViewModel = koinViewModel(),
    onEpreuveClick: (String) -> Unit,
    isEnseignant: Boolean = true,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val epreuvesState by viewModel.epreuvesState.collectAsStateWithLifecycle()
    val filters by viewModel.epreuvesFilters.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    var searchText by remember { mutableStateOf(filters.search) }

    // Debounced search
    LaunchedEffect(searchText) {
        androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {}
        kotlinx.coroutines.delay(300)
        viewModel.updateEpreuvesSearch(searchText)
    }

    // Infinite scroll
    LaunchedEffect(listState) {
        listState.visibleItemsInfo.forEach { info ->
            if (info.index >= listState.layoutInfo.totalItemsCount - 3) {
                viewModel.loadMoreEpreuves()
            }
        }
    }

    // Pull-to-refresh (simplified)
    var refreshing by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(palette.Background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Search + Filters Bar ──
            FiltersBar(
                searchText = searchText,
                onSearchChange = { searchText = it },
                filters = filters,
                onStatutChange = viewModel::updateEpreuvesStatut,
                onFiliereChange = viewModel::updateEpreuvesFiliere,
                onClearFilters = viewModel::clearEpreuvesFilters,
                palette = palette,
                spacing = spacing,
                typo = typo,
            )

            // ── List ──
            when {
                epreuvesState.isLoading && epreuvesState.result == null -> {
                    Box(modifier = Modifier.fillMaxSize().padding(spacing.ScreenPadding), contentAlignment = Alignment.Center) {
                        ProgressIndicator(color = palette.Primary)
                    }
                }
                epreuvesState.error != null -> {
                    ErrorScreen(message = epreuvesState.error!!, onRetry = viewModel::refreshEpreuves, palette = palette, spacing = spacing, typo = typo)
                }
                epreuvesState.result?.items?.isEmpty() == true -> {
                    EmptyState(
                        icon = if (filters.search.isNotBlank()) Icons.Default.SearchOff else Icons.Default.Book,
                        title = if (filters.search.isNotBlank()) "Aucun résultat" else "Aucune épreuve",
                        subtitle = if (filters.search.isNotBlank()) "Essayez d'autres termes de recherche" else (if (isEnseignant) "Créez votre première évaluation" else "Aucune épreuve programmée pour le moment"),
                        actionText = if (isEnseignant && filters.search.isBlank()) "Créer une épreuve" else null,
                        onAction = { /* Navigate to create */ },
                        palette = palette,
                        spacing = spacing,
                        typo = typo,
                    )
                }
                else -> {
                    RefreshableLazyColumn(
                        listState = listState,
                        refreshing = refreshing,
                        onRefresh = { refreshing = true; viewModel.refreshEpreuves(); refreshing = false },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.ScreenPadding),
                        verticalArrangement = Arrangement.spacedBy(spacing.GapMd)
                    ) {
                        epreuvesState.result?.items?.forEach { epreuve ->
                            item {
                                EpreuveCard(
                                    epreuve = epreuve,
                                    onClick = { onEpreuveClick(epreuve.id) },
                                    isEnseignant = isEnseignant,
                                    palette = palette,
                                    spacing = spacing,
                                    typo = typo,
                                )
                            }
                        }
                        // Load more indicator
                        if (epreuvesState.result?.hasNextPage == true) {
                            item {
                                Box(modifier = Modifier.fillMaxWidth().padding(vertical = spacing.GapMd), contentAlignment = Alignment.Center) {
                                    ProgressIndicator(color = palette.Primary)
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
private fun FiltersBar(
    searchText: String,
    onSearchChange: (String) -> Unit,
    filters: com.sect.mobile.shared.presentation.travail.EpreuvesFilters,
    onStatutChange: (String?) -> Unit,
    onFiliereChange: (String?) -> Unit,
    onClearFilters: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.ScreenPadding, top = spacing.ScreenPadding),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = palette.Surface),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(spacing.CardPadding), verticalArrangement = Arrangement.spacedBy(spacing.GapSm)) {
            // Search field
            SectTextField(
                value = searchText,
                onValueChange = onSearchChange,
                placeholder = "Rechercher épreuves...",
                leadingIcon = { Icon(Search, null, tint = palette.OnSurfaceVariant) },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search, keyboardType = KeyboardType.Text),
                modifier = Modifier.fillMaxWidth(),
            )

            // Filter chips
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)
            ) {
                // Statut filter
                FilterChip(
                    label = filters.statut?.let { StatutEpreuve.fromBackend(it).label } ?: "Tous statuts",
                    selected = filters.statut != null,
                    onClick = { /* Open bottom sheet */ },
                    onClear = { onStatutChange(null) },
                    palette = palette,
                    spacing = spacing,
                    typo = typo,
                )

                // Filiere filter (placeholder - would need filiere list)
                FilterChip(
                    label = "Toutes filières",
                    selected = filters.filiereId != null,
                    onClick = { /* Open bottom sheet */ },
                    onClear = { onFiliereChange(null) },
                    palette = palette,
                    spacing = spacing,
                    typo = typo,
                )

                // Sort
                androidx.compose.material3.TextButton(
                    onClick = { /* Open sort options */ },
                    modifier = Modifier.padding(start = spacing.GapMd)
                ) {
                    Icon(Sort, contentDescription = null, tint = palette.OnSurfaceVariant)
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapXxs))
                    Text("Trier", style = typo.LabelMedium, color = palette.OnSurfaceVariant)
                }

                // Clear all
                if (filters.statut != null || filters.filiereId != null) {
                    TextButton(onClick = onClearFilters) {
                        Text("Effacer", style = typo.LabelMedium, color = palette.Error)
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onClear: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    androidx.compose.material3.FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = typo.LabelSmall) },
        trailingIcon = { if (selected) Icon(Icons.Default.Close, contentDescription = "Retirer", tint = palette.OnSurfaceVariant) else null },
        colors = androidx.compose.material3.FilterChipDefaults.colors(
            selectedContainerColor = palette.PrimaryContainer,
            selectedContentColor = palette.OnPrimaryContainer,
            containerColor = palette.SurfaceVariant,
            contentColor = palette.OnSurfaceVariant,
        ),
        shape = com.sect.mobile.shared.designsystem.sectShapes().Chip,
        modifier = Modifier.height(32.dp),
    )
}

@Composable
private fun EpreuveCard(
    epreuve: Epreuve,
    onClick: () -> Unit,
    isEnseignant: Boolean,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val statusColor = when (epreuve.statut) {
        "EN_COURS" -> palette.Primary
        "TERMINEE", "CLOTUREE" -> palette.Success
        "BROUILLON" -> palette.OnSurfaceVariant
        "PLANIFIEE" -> palette.Info
        else -> palette.OnSurfaceVariant
    }

    SectCard(onClick = onClick, variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.padding(spacing.CardPadding)) {
            // Header: Titre + Statut
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(epreuve.titre, style = typo.TitleMedium.copy(fontWeight = FontWeight.Medium), maxLines = 1)
                androidx.compose.material3.AssistChip(
                    onClick = {},
                    label = { Text(StatutEpreuve.fromBackend(epreuve.statut).label, style = typo.LabelSmall) },
                    colors = androidx.compose.material3.AssistChipDefaults.colors(
                        containerColor = statusColor.copy(alpha = 0.15f),
                        contentColor = statusColor,
                    ),
                )
            }

            // Meta info
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapSm))
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
            ) {
                MetaItem(icon = Icons.Default.CalendarToday, text = "${epreuve.dateDebut.toLocalDateTime().toLocalDate()} → ${epreuve.dateFin.toLocalDateTime().toLocalDate()}", palette = palette, typo = typo)
                MetaItem(icon = Icons.Default.Timer, text = "${epreuve.duree} min", palette = palette, typo = typo)
                MetaItem(icon = Icons.Default.School, text = epreuve.niveau ?: "—", palette = palette, typo = typo)
            }

            // Description
            epreuve.description?.let { desc ->
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapSm))
                Text(desc, style = typo.BodySmall, color = palette.OnSurfaceVariant, maxLines = 2)
            }

            // Actions (enseignant)
            if (isEnseignant) {
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapMd))
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)
                ) {
                    TextButton(onClick = { /* Edit */ }) { Text("Modifier", style = typo.LabelMedium) }
                    TextButton(onClick = { /* Duplicate */ }) { Text("Dupliquer", style = typo.LabelMedium) }
                }
            }
        }
    }
}

@Composable
private fun MetaItem(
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

@Composable
private fun EmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionText: String?,
    onAction: () -> Unit,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    Box(modifier = Modifier.fillMaxSize().padding(spacing.ScreenPadding), contentAlignment = Alignment.Center) {
        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Filled, colors = com.sect.mobile.android.ui.components.CardColors(palette.SurfaceVariant, palette.OnSurfaceVariant)) {
            Column(modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                Icon(icon, null, tint = palette.OnSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
                Text(title, style = typo.TitleMedium)
                Text(subtitle, style = typo.BodyMedium, color = palette.OnSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                actionText?.let { SectButton(text = it, onClick = onAction, variant = com.sect.mobile.android.ui.components.ButtonVariant.Outlined, size = com.sect.mobile.android.ui.components.ButtonSize.Medium) }
            }
        }
    }
}

@Composable
private fun ErrorScreen(message: String, onRetry: () -> Unit, palette: com.sect.mobile.shared.designsystem.tokens.Palette, spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing, typo: com.sect.mobile.shared.designsystem.tokens.SectTypography) {
    Box(modifier = Modifier.fillMaxSize().padding(spacing.ScreenPadding), contentAlignment = Alignment.Center) {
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
private fun RefreshableLazyColumn(
    listState: LazyListState,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    contentPadding: androidx.compose.foundation.layout.PaddingValues,
    verticalArrangement: Arrangement.Vertical,
    content: @Composable () -> Unit,
) {
    androidx.compose.foundation.lazy.LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = verticalArrangement
    ) {
        content()
    }
}