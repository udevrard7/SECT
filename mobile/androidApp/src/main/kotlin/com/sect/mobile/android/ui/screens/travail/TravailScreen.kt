package com.sect.mobile.android.ui.screens.travail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sect.mobile.android.ui.components.SectButton
import com.sect.mobile.android.ui.components.SectKenteDivider
import com.sect.mobile.android.ui.components.SectTextField
import com.sect.mobile.android.ui.screens.devoirs.DevoirsScreen
import com.sect.mobile.android.ui.screens.epreuves.EpreuvesScreen
import com.sect.mobile.android.ui.viewmodel.TravailViewModel
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectTypography
import com.sect.mobile.shared.presentation.travail.TravailTab
import com.sect.mobile.shared.presentation.travail.TravailUiEvent
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Travail Screen — Conteneur Épreuves + Devoirs (Bottom Nav "Travail")
 *
 * Structure :
 * ┌─────────────────────────────────┐
 * │ Travail                      [+]│  ← TopBar (création selon onglet)
 * ├─────────────────────────────────┤
 * │ [ Épreuves ] [ Devoirs ]        │  ← TabRow
 * ├─────────────────────────────────┤
 * │                                 │
 * │   (contenu de l'onglet actif)   │
 * │                                 │
 * └─────────────────────────────────┘
 *
 * L'onglet actif est préservé via rememberSaveable (survit aux rotations).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TravailScreen(
    isEnseignant: Boolean,
    onNavigateToEpreuveDetail: (String) -> Unit,
    onNavigateToDevoirDetail: (String) -> Unit,
    onCreateEpreuve: () -> Unit,
    onCreateDevoir: () -> Unit,
    viewModel: TravailViewModel = koinViewModel(),
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val selectedTab by rememberSaveable { mutableStateOf(TravailTab.EPREUVES) }
    val tabs = listOf(TravailTab.EPREUVES to "Épreuves", TravailTab.DEVOIRS to "Devoirs")

    // Observe UI events
    val uiEvents = remember { MutableSharedFlow<TravailUiEvent>() }
    androidx.compose.runtime.LaunchedEffect(viewModel) {
        viewModel.uiEvents.collect { uiEvents.tryEmit(it) }
    }
    androidx.compose.runtime.LaunchedEffect(uiEvents) {
        uiEvents.collect { event ->
            when (event) {
                is TravailUiEvent.NavigateToEpreuveDetail -> onNavigateToEpreuveDetail(event.epreuveId)
                is TravailUiEvent.NavigateToDevoirDetail -> onNavigateToDevoirDetail(event.devoirId)
                is TravailUiEvent.NavigateToEpreuveCreate -> onCreateEpreuve()
                is TravailUiEvent.NavigateToDevoirCreate -> onCreateDevoir()
                is TravailUiEvent.ShowError -> { /* Toast/Snackbar */ }
                is TravailUiEvent.ShowSuccess -> { /* Toast/Snackbar */ }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Travail", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.Surface),
                actions = {
                    if (isEnseignant) {
                        IconButton(onClick = {
                            if (selectedTab == TravailTab.EPREUVES) onCreateEpreuve() else onCreateDevoir()
                        }) {
                            Icon(Icons.Default.Add, contentDescription = if (selectedTab == TravailTab.EPREUVES) "Créer épreuve" else "Créer devoir")
                        }
                    }
                },
            )
        }
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            // Tab Row
            androidx.compose.material3.TabRow(
                selectedTabIndex = tabs.indexOfFirst { it.first == selectedTab },
                modifier = Modifier.fillMaxWidth(),
                indicator = { tabPositions ->
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(palette.Primary)
                            .graphicsLayer {
                                translationX = tabPositions[selectedTab.ordinal].left
                                scaleX = tabPositions[selectedTab.ordinal].width / tabPositions.maxByOrNull { it.width }!!.width
                            }
                            .animateGraphicsLayer(
                                animationSpec = motion.NavTab,
                                translationX = tabPositions[selectedTab.ordinal].left,
                                scaleX = tabPositions[selectedTab.ordinal].width / tabPositions.maxByOrNull { it.width }!!.width,
                            )
                    )
                },
                divider = { androidx.compose.foundation.layout.Divider(color = palette.OutlineVariant, thickness = 1.dp) }
            ) {
                tabs.forEachIndexed { index, (tab, label) ->
                    androidx.compose.material3.Tab(
                        selected = selectedTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                        text = { Text(label, style = typo.Tab) },
                        icon = {
                            Icon(
                                imageVector = when (tab) {
                                    TravailTab.EPREUVES -> Icons.Default.Book
                                    TravailTab.DEVOIRS -> Icons.Default.Description
                                },
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = if (selectedTab == tab) palette.Primary else palette.OnSurfaceVariant,
                            )
                        },
                    )
                }
            }

            // Content
            androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                when (selectedTab) {
                    TravailTab.EPREUVES -> {
                        EpreuvesScreen(
                            viewModel = viewModel,
                            onEpreuveClick = onNavigateToEpreuveDetail,
                            isEnseignant = isEnseignant,
                        )
                    }
                    TravailTab.DEVOIRS -> {
                        DevoirsScreen(
                            viewModel = viewModel,
                            onDevoirClick = onNavigateToDevoirDetail,
                            isEnseignant = isEnseignant,
                        )
                    }
                }
            }
        }
    }
}

// Helper pour SharedFlow
import kotlinx.coroutines.channels.MutableSharedFlow
import kotlinx.coroutines.channels.SharedFlow