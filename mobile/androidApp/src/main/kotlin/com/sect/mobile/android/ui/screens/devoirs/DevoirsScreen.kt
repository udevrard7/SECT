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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.sect.mobile.shared.domain.model.Devoir
import com.sect.mobile.shared.domain.model.StatutDevoir
import com.sect.mobile.shared.presentation.travail.TravailUiState
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Devoirs Screen — Liste paginée devoirs (étudiant + enseignant)
 *
 * Features :
 * - Barre de recherche + filtres (statut)
 * - Pull-to-refresh + Infinite scroll
 * - Card par devoir avec infos : dates, type, note max, fichiers
 * - Étudiant : bouton "Soumettre" si date dans intervalle
 * - Enseignant : actions (modifier, voir soumissions, noter)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevoirsScreen(
    viewModel: TravailViewModel = koinViewModel(),
    onDevoirClick: (String) -> Unit,
    onCreateDevoirClick: () -> Unit = {},
    isEnseignant: Boolean = true,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val devoirsState by viewModel.devoirsState.collectAsStateWithLifecycle()
    val filters by viewModel.devoirsFilters.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    var searchText by remember { mutableStateOf(filters.search) }

    LaunchedEffect(searchText) {
        kotlinx.coroutines.delay(300)
        viewModel.updateDevoirsSearch(searchText)
    }

    LaunchedEffect(listState) {
        listState.visibleItemsInfo.forEach { info ->
            if (info.index >= listState.layoutInfo.totalItemsCount - 3) {
                viewModel.loadMoreDevoirs()
            }
        }
    }

    var refreshing by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(palette.Background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Search + Filters ──
            FiltersBar(
                searchText = searchText,
                onSearchChange = { searchText = it },
                filters = filters,
                onStatutChange = viewModel::updateDevoirsStatut,
                onClearFilters = viewModel::clearDevoirsFilters,
                palette = palette,
                spacing = spacing,
                typo = typo,
            )

            // ── List ──
            when {
                devoirsState.isLoading && devoirsState.result == null -> {
                    Box(modifier = Modifier.fillMaxSize().padding(spacing.ScreenPadding), contentAlignment = Alignment.Center) {
                        ProgressIndicator(color = palette.Primary)
                    }
                }
                devoirsState.error != null -> {
                    ErrorScreen(message = devoirsState.error!!, onRetry = viewModel::refreshDevoirs, palette = palette, spacing = spacing, typo = typo)
                }
                devoirsState.result?.items?.isEmpty() == true -> {
                    EmptyState(
                        icon = if (searchText.isNotBlank()) Icons.Default.SearchOff else Icons.Default.Assignment,
                        title = if (searchText.isNotBlank()) "Aucun résultat" else (if (isEnseignant) "Aucun devoir créé" else "Aucun devoir assigné"),
                        subtitle = if (searchText.isNotBlank()) "Essayez d'autres termes" else (if (isEnseignant) "Créez votre premier devoir" else "Vous n'avez pas de devoir pour le moment"),
                        actionText = if (isEnseignant && searchText.isBlank()) "Créer un devoir" else null,
                        onAction = onCreateDevoirClick,
                        palette = palette,
                        spacing = spacing,
                        typo = typo,
                    )
                }
                else -> {
                    RefreshableLazyColumn(
                        listState = listState,
                        refreshing = refreshing,
                        onRefresh = { refreshing = true; viewModel.refreshDevoirs(); refreshing = false },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.ScreenPadding),
                        verticalArrangement = Arrangement.spacedBy(spacing.GapMd)
                    ) {
                        devoirsState.result?.items?.forEach { devoir ->
                            item {
                                DevoirCard(
                                    devoir = devoir,
                                    onClick = { onDevoirClick(devoir.id) },
                                    isEnseignant = isEnseignant,
                                    palette = palette,
                                    spacing = spacing,
                                    typo = typo,
                                )
                            }
                        }
                        if (devoirsState.result?.hasNextPage == true) {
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
    filters: com.sect.mobile.shared.presentation.travail.DevoirsFilters,
    onStatutChange: (String?) -> Unit,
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
            SectTextField(
                value = searchText,
                onValueChange = onSearchChange,
                placeholder = "Rechercher devoirs...",
                leadingIcon = { Icon(Icons.Default.Search, null, tint = palette.OnSurfaceVariant) },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search, keyboardType = KeyboardType.Text),
                modifier = Modifier.fillMaxWidth(),
            )

            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)
            ) {
                FilterChip(
                    label = filters.statut?.let { StatutDevoir.fromBackend(it).label } ?: "Tous statuts",
                    selected = filters.statut != null,
                    onClick = { /* Open bottom sheet */ },
                    onClear = { onStatutChange(null) },
                    palette = palette,
                    spacing = spacing,
                    typo = typo,
                )

                TextButton(onClick = { /* Sort */ }, modifier = Modifier.padding(start = spacing.GapMd)) {
                    Icon(Icons.Default.Sort, contentDescription = null, tint = palette.OnSurfaceVariant)
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapXxs))
                    Text("Trier", style = typo.LabelMedium, color = palette.OnSurfaceVariant)
                }

                if (filters.statut != null) {
                    TextButton(onClick = onClearFilters) { Text("Effacer", style = typo.LabelMedium, color = palette.Error) }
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
private fun DevoirCard(
    devoir: Devoir,
    onClick: () -> Unit,
    isEnseignant: Boolean,
    palette: com.sect.mobile.shared.designsystem.tokens.Palette,
    spacing: com.sect.mobile.shared.designsystem.tokens.SectSpacing,
    typo: com.sect.mobile.shared.designsystem.tokens.SectTypography,
) {
    val status = StatutDevoir.fromBackend(devoir.statut)

    SectCard(onClick = onClick, variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
        Column(modifier = Modifier.padding(spacing.CardPadding)) {
            // Header: Titre + Statut
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(devoir.titre, style = typo.TitleMedium.copy(fontWeight = FontWeight.Medium), maxLines = 1)
                androidx.compose.material3.AssistChip(
                    onClick = {},
                    label = { Text(status.label, style = typo.LabelSmall) },
                    colors = androidx.compose.material3.AssistChipDefaults.colors(
                        containerColor = status.color.copy(alpha = 0.15f),
                        contentColor = status.color,
                    ),
                )
            }

            // Meta
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapSm))
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
            ) {
                MetaItem(icon = Icons.Default.CalendarToday, text = "${devoir.dateDebut.toLocalDateTime().toLocalDate()} → ${devoir.dateFin.toLocalDateTime().toLocalDate()}", palette = palette, typo = typo)
                MetaItem(icon = Icons.Default.School, text = devoir.typeDevoir, palette = palette, typo = typo)
                MetaItem(icon = Icons.Default.Grade, text = "Note max: ${devoir.noteMax?.toInt() ?: 20}/20", palette = palette, typo = typo)
            }

            // Description
            devoir.description?.let { desc ->
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapSm))
                Text(desc, style = typo.BodySmall, color = palette.OnSurfaceVariant, maxLines = 2)
            }

            // Actions enseignant
            if (isEnseignant) {
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapMd))
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    horizontalArrangement = Arrangement.spacedBy(spacing.GapXs)
                ) {
                    TextButton(onClick = { /* Edit */ }) { Text("Modifier", style = typo.LabelMedium) }
                    TextButton(onClick = { /* Voir soumissions */ }) { Text("Soumissions", style = typo.LabelMedium) }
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