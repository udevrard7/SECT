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
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicator
import androidx.compose.material3.Switch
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
import com.sect.mobile.android.ui.components.SectTextField
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectTypography
import com.sect.mobile.shared.domain.model.ThemeMode
import com.sect.mobile.shared.presentation.profile.ProfileViewModel
import com.sect.mobile.shared.presentation.profile.ProfileUiEvent
import com.sect.mobile.shared.presentation.profile.ProfileUiState
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Appearance Settings Screen — Apparence & Accessibilité
 *
 * Sections :
 * - Thème (Clair, Sombre, Système)
 * - Couleur principale (Terre Cuite, Or Sable, Vert Forêt, Bleu Nuit)
 * - Taille du texte (85% - 130%)
 * - Mode compact
 * - Accessibilité (Mouvement réduit, Contraste élevé)
 * - Langue
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSettingsScreen(
    viewModel: ProfileViewModel = koinViewModel(),
    onBack: () -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val typo = sectTypography()
    val motion = sectMotion()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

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
                title = { Text("Apparence", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold)) },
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
                val appearance = uiState.appearanceSettings

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(spacing.ScreenPadding),
                    verticalArrangement = Arrangement.spacedBy(spacing.GapLg)
                ) {
                    // ── Thème ──
                    item {
                        Text("Thème", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                            Column(modifier = Modifier.padding(spacing.CardPadding)) {
                                ThemeMode.values().forEach { mode ->
                                    val isSelected = appearance?.theme == mode
                                    androidx.compose.material3.RadioButton(
                                        selected = isSelected,
                                        onClick = { viewModel.updateAppearanceSettings(appearance!!.copy(theme = mode)) },
                                        modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(),
                                    ) {
                                        androidx.compose.foundation.layout.Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                                                Icon(mode.icon, contentDescription = null, tint = palette.Primary, modifier = Modifier.size(spacing.IconMd))
                                                Column {
                                                    Text(mode.label, style = typo.BodyLarge)
                                                    Text(mode.description, style = typo.BodySmall, color = palette.OnSurfaceVariant)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ── Couleur principale ──
                    item {
                        Text("Couleur principale", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                            Column(modifier = Modifier.padding(spacing.CardPadding)) {
                                listOf("TERRE_CUITE", "OR_SABLE", "VERT_FORET", "BLEU_NUIT").forEach { colorName ->
                                    val isSelected = appearance?.primaryColor == colorName
                                    val color = when (colorName) {
                                        "TERRE_CUITE" -> palette.Primary
                                        "OR_SABLE" -> palette.Secondary
                                        "VERT_FORET" -> palette.Tertiary
                                        "BLEU_NUIT" -> palette.Info
                                        else -> palette.Primary
                                    }
                                    androidx.compose.material3.RadioButton(
                                        selected = isSelected,
                                        onClick = { viewModel.updateAppearanceSettings(appearance!!.copy(primaryColor = colorName)) },
                                        modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(),
                                    ) {
                                        androidx.compose.foundation.layout.Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)) {
                                                Box(
                                                    modifier = Modifier.size(spacing.IconMd)
                                                        .background(color, com.sect.mobile.shared.designsystem.sectShapes().Circle)
                                                )
                                                Text(when (colorName) {
                                                    "TERRE_CUITE" -> "Terre Cuite"
                                                    "OR_SABLE" -> "Or Sable"
                                                    "VERT_FORET" -> "Vert Forêt"
                                                    "BLEU_NUIT" -> "Bleu Nuit"
                                                    else -> colorName
                                                }, style = typo.BodyLarge)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ── Taille du texte ──
                    item {
                        Text("Taille du texte", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                            Column(modifier = Modifier.padding(spacing.CardPadding)) {
                                Text("Taille: ${(appearance?.fontScale ?: 1.0f * 100).toInt()}%", style = typo.BodyLarge, color = palette.OnSurface)
                                androidx.compose.foundation.layout.Slider(
                                    value = appearance?.fontScale ?: 1.0f,
                                    onValueChange = { viewModel.updateAppearanceSettings(appearance!!.copy(fontScale = it)) },
                                    valueRange = 0.85f..1.30f,
                                    steps = 9,
                                )
                                Text("85% ────────────────── 130%", style = typo.LabelSmall, color = palette.OnSurfaceVariant, modifier = Modifier.padding(top = spacing.GapXs).fillMaxWidth())
                            }
                        }
                    }

                    // ── Mode compact ──
                    item {
                        AppearanceToggleCard(
                            title = "Mode compact",
                            subtitle = "Réduit les espacements pour plus de contenu",
                            icon = Icons.Default.FormatSize,
                            checked = appearance?.compactMode == true,
                            onCheckedChange = { viewModel.updateAppearanceSettings(appearance!!.copy(compactMode = it)) },
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }

                    // ── Accessibilité ──
                    item {
                        SectKenteDivider(pattern = com.sect.mobile.android.ui.components.KentePattern.Diamonds)
                    }
                    item {
                        Text("Accessibilité", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        AppearanceToggleCard(
                            title = "Réduire les animations",
                            subtitle = "Désactive les transitions et effets visuels",
                            icon = Icons.Default.Speed,
                            checked = appearance?.reducedMotion == true,
                            onCheckedChange = { viewModel.updateAppearanceSettings(appearance!!.copy(reducedMotion = it)) },
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }
                    item {
                        AppearanceToggleCard(
                            title = "Contraste élevé",
                            subtitle = "Augmente le contraste pour meilleure lisibilité",
                            icon = Icons.Default.Contrast,
                            checked = appearance?.highContrast == true,
                            onCheckedChange = { viewModel.updateAppearanceSettings(appearance!!.copy(highContrast = it)) },
                            palette = palette, spacing = spacing, typo = typo,
                        )
                    }

                    // ── Langue ──
                    item {
                        SectKenteDivider(pattern = com.sect.mobile.android.ui.components.KentePattern.Diamonds)
                    }
                    item {
                        Text("Langue", style = typo.TitleLarge.copy(fontWeight = FontWeight.Bold), color = palette.OnSurface)
                    }
                    item {
                        SectCard(variant = com.sect.mobile.android.ui.components.CardVariant.Elevated) {
                            Column(modifier = Modifier.padding(spacing.CardPadding)) {
                                listOf("fr" to "Français", "en" to "English").forEach { (code, label) ->
                                    val isSelected = appearance?.language == code
                                    androidx.compose.material3.RadioButton(
                                        selected = isSelected,
                                        onClick = { viewModel.updateAppearanceSettings(appearance!!.copy(language = code)) },
                                        modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth(),
                                    ) {
                                        Text(label, style = typo.BodyLarge, modifier = Modifier.padding(spacing.CardPadding).fillMaxWidth().wrapContentSize(Alignment.CenterStart))
                                    }
                                }
                            }
                        }
                    }

                    item { androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.Xxl)) }
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════
// COMPONENTS
// ════════════════════════════════════════════════════════════════

@Composable
fun AppearanceToggleCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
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
                Icon(icon, contentDescription = null, tint = palette.Primary, modifier = Modifier.size(spacing.IconMd))
                Column {
                    Text(title, style = typo.BodyLarge)
                    Text(subtitle, style = typo.BodySmall, color = palette.OnSurfaceVariant)
                }
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange, colors = androidx.compose.material3.SwitchDefaults.colors(checkedColor = palette.Primary))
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

private fun ThemeMode.icon: androidx.compose.ui.graphics.vector.ImageVector = when (this) {
    ThemeMode.LIGHT -> Icons.Default.BrightnessHigh
    ThemeMode.DARK -> Icons.Default.BrightnessMedium
    ThemeMode.SYSTEM -> Icons.Default.Settings
    else -> Icons.Default.Help
}

private fun ThemeMode.label: String = when (this) {
    ThemeMode.LIGHT -> "Clair"
    ThemeMode.DARK -> "Sombre"
    ThemeMode.SYSTEM -> "Système"
    else -> backendValue
}

private fun ThemeMode.description: String = when (this) {
    ThemeMode.LIGHT -> "Toujours en mode clair"
    ThemeMode.DARK -> "Toujours en mode sombre"
    ThemeMode.SYSTEM -> "Suit le réglage du système"
    else -> ""
}