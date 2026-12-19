package com.sect.mobile.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectShadows
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.designsystem.sectShapes
import com.sect.mobile.shared.designsystem.tokens.SectColors
import com.sect.mobile.shared.designsystem.tokens.SectShadows
import com.sect.mobile.shared.designsystem.tokens.SectShapes
import com.sect.mobile.shared.designsystem.tokens.SectSpacing
import com.sect.mobile.shared.designsystem.tokens.SectTypography

/**
 * SECT Card — Cartes design system unifiées
 *
 * Variants : Elevated (default), Filled, Outlined, Glass (translucide)
 * Interaction : Static, Clickable, LongPress, Swipeable
 * Sections : Header, Media, Content, Actions, Footer
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectCard(
    modifier: Modifier = Modifier,
    variant: CardVariant = CardVariant.Elevated,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    shape: RoundedCornerShape = sectShapes().Card,
    elevation: Shadow = sectShadows().Card,
    colors: CardColors? = null,
    content: @Composable () -> Unit
) {
    val palette = sectColors()
    val shadows = sectShadows()

    val resolvedColors = colors ?: when (variant) {
        CardVariant.Elevated -> CardDefaults.cardColors(
            containerColor = palette.Surface,
            contentColor = palette.OnSurface,
        )
        CardVariant.Filled -> CardDefaults.cardColors(
            containerColor = palette.SurfaceVariant,
            contentColor = palette.OnSurfaceVariant,
        )
        CardVariant.Outlined -> CardDefaults.cardColors(
            containerColor = palette.Surface,
            contentColor = palette.OnSurface,
        )
        CardVariant.Glass -> CardDefaults.cardColors(
            containerColor = palette.Surface.copy(alpha = 0.8f),
            contentColor = palette.OnSurface,
        )
    }

    val resolvedElevation = when (variant) {
        CardVariant.Outlined -> shadows.Level0
        else -> elevation
    }

    val border = if (variant == CardVariant.Outlined) {
        androidx.compose.ui.graphics.BorderStroke(1.dp, palette.Outline)
    } else null

    val clickable = onClick != null || onLongClick != null

    androidx.compose.material3.Card(
        modifier = modifier
            .fillMaxWidth()
            .let { if (clickable) it else it },
        onClick = onClick,
        colors = resolvedColors,
        shape = shape,
        elevation = CardDefaults.cardElevation(
            defaultElevation = resolvedElevation,
            hoveredElevation = shadows.CardHovered,
            pressedElevation = shadows.CardPressed,
        ),
        border = border,
    ) {
        content()
    }
}

/**
 * Carte avec structure standardisée (Header, Media, Content, Actions, Footer)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectStructuredCard(
    modifier: Modifier = Modifier,
    variant: CardVariant = CardVariant.Elevated,
    onClick: (() -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    media: (@Composable () -> Unit)? = null,
    content: (@Composable () -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    padding: Boolean = true,
    divider: Boolean = true,
) {
    val spacing = sectSpacing()
    val palette = sectColors()

    SectCard(modifier, variant, onClick) {
        Column {
            // Header
            header?.let {
                Box(modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (padding) spacing.CardPadding else 0.dp)
                ) { it() }
                if (divider && (media != null || content != null)) {
                    androidx.compose.foundation.layout.Divider(
                        color = palette.OutlineVariant,
                        thickness = 1.dp
                    )
                }
            }

            // Media (image, chart, etc.)
            media?.let {
                Box(modifier = Modifier.fillMaxWidth()) { it() }
                if (divider && (content != null || actions != null || footer != null)) {
                    androidx.compose.foundation.layout.Divider(
                        color = palette.OutlineVariant,
                        thickness = 1.dp
                    )
                }
            }

            // Content
            content?.let {
                Box(modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (padding) spacing.CardPadding else 0.dp)
                ) { it() }
                if (divider && (actions != null || footer != null)) {
                    androidx.compose.foundation.layout.Divider(
                        color = palette.OutlineVariant,
                        thickness = 1.dp
                    )
                }
            }

            // Actions
            actions?.let {
                Box(modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (padding) spacing.CardPadding else 0.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) { it() }
                }
                if (divider && footer != null) {
                    androidx.compose.foundation.layout.Divider(
                        color = palette.OutlineVariant,
                        thickness = 1.dp
                    )
                }
            }

            // Footer
            footer?.let {
                Box(modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (padding) spacing.CardPadding else 0.dp)
                ) { it() }
            }
        }
    }
}

/**
 * Carte statistique (Dashboard KPI)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectStatCard(
    value: String,
    label: String,
    icon: @Composable () -> Unit,
    trend: Trend? = null,
    modifier: Modifier = Modifier,
    variant: CardVariant = CardVariant.Elevated,
    onClick: (() -> Unit)? = null,
) {
    val spacing = sectSpacing()
    val palette = sectColors()

    SectCard(
        modifier = modifier
            .weight(1f)
            .height(100.dp),
        variant = variant,
        onClick = onClick,
        shape = sectShapes().Card,
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.fillMaxSize().padding(spacing.CardPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            icon()
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapXxs))
            Text(
                text = value,
                style = SectTypography.HeadlineMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.OnSurface,
            )
            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapXxxs))
            Text(
                text = label,
                style = SectTypography.Caption,
                color = palette.OnSurfaceVariant,
            )
            trend?.let { t ->
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapXxs))
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (t.isPositive) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                        contentDescription = null,
                        tint = if (t.isPositive) palette.Success else palette.Error,
                        modifier = Modifier.size(spacing.IconXs)
                    )
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapXxxs))
                    Text(
                        text = t.label,
                        style = SectTypography.LabelSmall,
                        color = if (t.isPositive) palette.Success else palette.Error,
                    )
                }
            }
        }
    }
}

/**
 * Carte "Glass" — translucide, effet verre dépoli (hero, overlays)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val palette = sectColors()
    val spacing = sectSpacing()

    SectCard(
        modifier = modifier,
        variant = CardVariant.Glass,
        onClick = onClick,
        shape = sectShapes().Card,
        elevation = sectShadows().Level2,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.CardPadding)
                .background(
                    color = palette.Surface.copy(alpha = 0.7f),
                    shape = sectShapes().Card
                )
        ) {
            content()
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// VARIANTS & DATA CLASSES
// ═══════════════════════════════════════════════════════════════

enum class CardVariant {
    Elevated,   // Ombre portée, surface blanche
    Filled,     // Fond coloré (surfaceVariant), pas d'ombre
    Outlined,   // Contour, fond surface
    Glass,      // Translucide, blur (backdrop)
}

data class CardColors(
    val containerColor: Color,
    val contentColor: Color,
)

data class Trend(
    val isPositive: Boolean,
    val label: String,
)

// ═══════════════════════════════════════════════════════════════
// PREVIEW
// ═══════════════════════════════════════════════════════════════

@Composable
fun SectCardVariantsPreview() {
    androidx.compose.foundation.layout.Column(
        modifier = Modifier.padding(spacing.ScreenPadding),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spacing.GapMd)
    ) {
        androidx.compose.foundation.layout.Row(
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spacing.GapSm)
        ) {
            SectCard(variant = CardVariant.Elevated) {
                androidx.compose.foundation.layout.Text("Elevated", modifier = Modifier.padding(spacing.CardPadding))
            }
            SectCard(variant = CardVariant.Filled) {
                androidx.compose.foundation.layout.Text("Filled", modifier = Modifier.padding(spacing.CardPadding))
            }
            SectCard(variant = CardVariant.Outlined) {
                androidx.compose.foundation.layout.Text("Outlined", modifier = Modifier.padding(spacing.CardPadding))
            }
            SectCard(variant = CardVariant.Glass) {
                androidx.compose.foundation.layout.Text("Glass", modifier = Modifier.padding(spacing.CardPadding))
            }
        }

        // Structured card example
        SectStructuredCard(
            header = { Text("Header", style = SectTypography.TitleMedium) },
            content = { Text("Content area with description", style = SectTypography.BodyMedium) },
            actions = { SectButton("Action", {}) },
            footer = { Text("Footer note", style = SectTypography.Caption) }
        )

        // Stat cards
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.GapSm)
        ) {
            SectStatCard("12", "Épreuves", { Icon(Icons.Default.Book, null, tint = sectColors().Primary) })
            SectStatCard("85%", "Moyenne", { Icon(Icons.Default.TrendingUp, null, tint = sectColors().Tertiary) })
            SectStatCard("3", "En cours", { Icon(Icons.Default.Timer, null, tint = sectColors().Secondary) }, Trend(true, "+2"))
        }
    }
}