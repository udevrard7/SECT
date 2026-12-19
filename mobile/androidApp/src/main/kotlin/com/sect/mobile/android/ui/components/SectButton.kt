package com.sect.mobile.android.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
 * SECT Button — Boutons design system unifiés
 *
 * Variants : Filled (primary), FilledTonal (secondary), Outlined, Text, Elevated
 * Tailles : Small, Medium, Large
 * États : Enabled, Disabled, Loading, Pressed, Hovered, Focused
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Filled,
    size: ButtonSize = ButtonSize.Medium,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    isLoading: Boolean = false,
    isFullWidth: Boolean = false,
    colors: ButtonColors? = null,
    enabled: Boolean = true,
    shape: RoundedCornerShape = sectShapes().Button,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val motion = sectMotion()
    val shadows = sectShadows()

    val resolvedColors = colors ?: ButtonDefaults.buttonColors(
        containerColor = when (variant) {
            ButtonVariant.Filled -> palette.Primary
            ButtonVariant.FilledTonal -> palette.SecondaryContainer
            ButtonVariant.Outlined -> Color.Transparent
            ButtonVariant.Text -> Color.Transparent
            ButtonVariant.Elevated -> palette.Surface
        },
        contentColor = when (variant) {
            ButtonVariant.Filled -> palette.OnPrimary
            ButtonVariant.FilledTonal -> palette.OnSecondaryContainer
            ButtonVariant.Outlined -> palette.Primary
            ButtonVariant.Text -> palette.Primary
            ButtonVariant.Elevated -> palette.Primary
        },
        disabledContainerColor = palette.SurfaceContainerHigh,
        disabledContentColor = palette.OnSurfaceVariant.copy(alpha = 0.38f),
    )

    val resolvedShape = shape
    val buttonHeight = when (size) {
        ButtonSize.Small -> spacing.ButtonHeightSm
        ButtonSize.Medium -> spacing.ButtonHeightMd
        ButtonSize.Large -> spacing.ButtonHeightLg
    }
    val horizontalPadding = when (size) {
        ButtonSize.Small -> spacing.InsetXs
        ButtonSize.Medium -> spacing.InsetSm
        ButtonSize.Large -> spacing.InsetMd
    }
    val iconSize = when (size) {
        ButtonSize.Small -> spacing.IconXs
        ButtonSize.Medium -> spacing.IconSm
        ButtonSize.Large -> spacing.IconMd
    }
    val textStyle = when (size) {
        ButtonSize.Small -> SectTypography.LabelSmall
        ButtonSize.Medium -> SectTypography.Button
        ButtonSize.Large -> SectTypography.LabelLarge.copy(fontSize = 16.sp)
    }

    val elevation = when (variant) {
        ButtonVariant.Elevated -> shadows.ButtonElevated
        ButtonVariant.Filled -> shadows.ButtonElevated
        else -> shadows.Level0
    }

    androidx.compose.material3.Button(
        onClick = if (enabled && !isLoading) onClick else null,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .height(buttonHeight),
        enabled = enabled && !isLoading,
        colors = resolvedColors,
        shape = resolvedShape,
        elevation = ButtonDefaults.elevatedButtonElevation(
            defaultElevation = elevation,
            pressedElevation = shadows.ButtonElevatedPressed,
            hoveredElevation = shadows.ButtonElevatedHovered,
            focusedElevation = shadows.ButtonElevatedHovered,
            disabledElevation = shadows.Level0,
        ),
        border = if (variant == ButtonVariant.Outlined) {
            androidx.compose.material3.BorderStroke(1.dp, palette.Outline)
        } else null,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (leadingIcon != null || trailingIcon != null)
                Arrangement.SpaceBetween
            else Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLoading) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(iconSize),
                    color = resolvedColors.contentColor(),
                    strokeWidth = 2.dp,
                )
            } else {
                leadingIcon?.invoke()
                if (leadingIcon != null) androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapXxs))
                Text(
                    text = text,
                    style = textStyle,
                    color = resolvedColors.contentColor(),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.TextOverflow.Ellipsis,
                )
                if (trailingIcon != null) androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(spacing.GapXxs))
                trailingIcon?.invoke()
            }
        }
    }
}

/**
 * Bouton icône seul (FAB, IconButton, etc.)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: IconButtonVariant = IconButtonVariant.Standard,
    leadingIcon: @Composable () -> Unit,
    contentDescription: String,
    enabled: Boolean = true,
    size: IconButtonSize = IconButtonSize.Medium,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val shadows = sectShadows()

    val (buttonSize, iconSize, shape, elevation, colors) = when (variant) {
        IconButtonVariant.Standard -> (
            spacing.TouchTargetComfortable,
            spacing.IconMd,
            sectShapes().Circle,
            shadows.Level1,
            ButtonDefaults.iconButtonColors(
                containerColor = palette.SurfaceContainer,
                contentColor = palette.OnSurface,
            )
        )
        IconButtonVariant.Filled -> (
            spacing.TouchTargetComfortable,
            spacing.IconMd,
            sectShapes().Circle,
            shadows.ButtonElevated,
            ButtonDefaults.iconButtonColors(
                containerColor = palette.Primary,
                contentColor = palette.OnPrimary,
            )
        )
        IconButtonVariant.FAB -> (
            spacing.FabSize,
            spacing.IconLg,
            sectShapes().Fab,
            shadows.Fab,
            ButtonDefaults.iconButtonColors(
                containerColor = palette.Primary,
                contentColor = palette.OnPrimary,
            )
        )
        IconButtonVariant.FABMini -> (
            spacing.FabSizeMini,
            spacing.IconMd,
            sectShapes().Fab,
            shadows.Fab,
            ButtonDefaults.iconButtonColors(
                containerColor = palette.Primary,
                contentColor = palette.OnPrimary,
            )
        )
        IconButtonVariant.Text -> (
            spacing.TouchTargetMin,
            spacing.IconMd,
            sectShapes().Circle,
            shadows.Level0,
            ButtonDefaults.iconButtonColors(
                containerColor = Color.Transparent,
                contentColor = palette.Primary,
            )
        )
    }

    IconButton(
        onClick = if (enabled) onClick else null,
        modifier = modifier.size(buttonSize),
        enabled = enabled,
        colors = colors,
        shape = shape,
    ) {
        leadingIcon()
    }
}

// ═══════════════════════════════════════════════════════════════
// VARIANTS & SIZES
// ═══════════════════════════════════════════════════════════════

enum class ButtonVariant {
    Filled,       // Primary action
    FilledTonal,  // Secondary action (less emphasis)
    Outlined,     // Alternative action
    Text,         // Low emphasis, link-like
    Elevated,     // Elevated (shadow) — important actions
}

enum class ButtonSize {
    Small, Medium, Large
}

enum class IconButtonVariant {
    Standard, Filled, FAB, FABMini, Text
}

enum class IconButtonSize {
    Small, Medium, Large
}

/**
 * Couleurs personnalisées pour bouton (optionnel)
 */
data class ButtonColors(
    val containerColor: Color,
    val contentColor: Color,
    val disabledContainerColor: Color,
    val disabledContentColor: Color,
)

// ═══════════════════════════════════════════════════════════════
// PREVIEW HELPERS
// ═══════════════════════════════════════════════════════════════

@Composable
fun SectButtonVariantsPreview() {
    androidx.compose.foundation.layout.Column(
        modifier = Modifier.padding(spacing.ScreenPadding),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spacing.GapMd)
    ) {
        androidx.compose.foundation.layout.Row(
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spacing.GapSm)
        ) {
            SectButton("Filled", {}, variant = ButtonVariant.Filled)
            SectButton("Filled Tonal", {}, variant = ButtonVariant.FilledTonal)
            SectButton("Outlined", {}, variant = ButtonVariant.Outlined)
            SectButton("Text", {}, variant = ButtonVariant.Text)
            SectButton("Elevated", {}, variant = ButtonVariant.Elevated)
        }
        androidx.compose.foundation.layout.Row(
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spacing.GapSm)
        ) {
            SectButton("Small", {}, size = ButtonSize.Small)
            SectButton("Medium", {}, size = ButtonSize.Medium)
            SectButton("Large", {}, size = ButtonSize.Large)
        }
        androidx.compose.foundation.layout.Row(
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spacing.GapSm)
        ) {
            SectButton("Loading", {}, isLoading = true)
            SectButton("Disabled", {}, enabled = false)
            SectButton("Full Width", {}, isFullWidth = true)
        }
    }
}