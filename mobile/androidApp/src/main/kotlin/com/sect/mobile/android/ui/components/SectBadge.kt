package com.sect.mobile.android.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
 * SECT Badge — Badges, chips, tags design system
 *
 * Variants : Standard, Outlined, Filled, Icon, Avatar, Dot
 * Tailles : Small, Medium, Large
 * États : Default, Selected, Disabled, Removable
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectBadge(
    text: String,
    modifier: Modifier = Modifier,
    variant: BadgeVariant = BadgeVariant.Standard,
    size: BadgeSize = BadgeSize.Medium,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    colors: BadgeColors? = null,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val shapes = sectShapes()

    val (containerColor, contentColor, border) = when (variant) {
        BadgeVariant.Standard -> (
            if (selected) palette.PrimaryContainer else palette.SurfaceVariant,
            if (selected) palette.OnPrimaryContainer else palette.OnSurfaceVariant,
            null
        )
        BadgeVariant.Filled -> (
            palette.Primary,
            palette.OnPrimary,
            null
        )
        BadgeVariant.Outlined -> (
            Color.Transparent,
            palette.Primary,
            androidx.compose.ui.graphics.BorderStroke(1.dp, palette.Primary)
        )
        BadgeVariant.Success -> (
            palette.Success.copy(alpha = 0.15f),
            palette.Success,
            null
        )
        BadgeVariant.Warning -> (
            palette.Warning.copy(alpha = 0.15f),
            palette.Warning,
            null
        )
        BadgeVariant.Error -> (
            palette.Error.copy(alpha = 0.15f),
            palette.Error,
            null
        )
        BadgeVariant.Info -> (
            palette.Info.copy(alpha = 0.15f),
            palette.Info,
            null
        )
    }

    val (horizontalPadding, verticalPadding, fontSize, iconSize, height) = when (size) {
        BadgeSize.Small -> (spacing.InsetXxs, spacing.GapXxxs, SectTypography.LabelSmall, spacing.IconXxs, 24.dp)
        BadgeSize.Medium -> (spacing.InsetXs, spacing.GapXxxs, SectTypography.Chip, spacing.IconXs, 28.dp)
        BadgeSize.Large -> (spacing.InsetSm, spacing.GapXxs, SectTypography.LabelMedium, spacing.IconSm, 36.dp)
    }

    val resolvedColors = colors ?: androidx.compose.material3.ChipDefaults.chipColors(
        containerColor = containerColor,
        contentColor = contentColor,
        selectedContainerColor = palette.Primary,
        selectedContentColor = palette.OnPrimary,
        disabledContainerColor = palette.SurfaceContainerHigh,
        disabledContentColor = palette.OnSurfaceVariant.copy(alpha = 0.38f),
        borderColor = border?.brush?.let { it }.run { if (this != null) palette.Primary else null },
    )

    val shape = shapes.Chip

    val clickable = onClick != null || onRemove != null

    Box(
        modifier = modifier
            .height(height)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding)
            .let { if (clickable) it else it }
            .let { if (onRemove != null) it.padding(end = spacing.InsetXxs) else it },
        contentAlignment = Alignment.Center
    ) {
        if (clickable) {
            androidx.compose.material3.Chip(
                onClick = onClick,
                modifier = Modifier.fillMaxSize(),
                colors = resolvedColors,
                shape = shape,
                border = border,
                onDismiss = onRemove,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.GapXxxs)
                ) {
                    leadingIcon?.invoke()
                    Text(text = text, style = fontSize, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis)
                    trailingIcon?.invoke()
                    if (onRemove != null) {
                        Icon(Icons.Default.Close, contentDescription = "Retirer", tint = contentColor, modifier = Modifier.size(iconSize))
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.GapXxxs)
            ) {
                leadingIcon?.invoke()
                Text(text = text, style = fontSize, color = contentColor, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis)
                trailingIcon?.invoke()
            }
        }
    }
}

/**
 * Badge point (statut, indicateur)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectDotBadge(
    color: Color = sectColors().Primary,
    size: DotSize = DotSize.Medium,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val spacing = sectSpacing()

    val dotSize = when (size) {
        DotSize.Small -> 6.dp
        DotSize.Medium -> 8.dp
        DotSize.Large -> 12.dp
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.GapXxs)
    ) {
        Box(
            modifier = Modifier
                .size(dotSize)
                .background(color, shapes.Circle)
        )
        label?.let {
            Text(text = it, style = SectTypography.LabelSmall, color = sectColors().OnSurfaceVariant)
        }
    }
}

/**
 * Badge avec avatar (profil, utilisateur)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectAvatarBadge(
    name: String,
    imageUrl: String? = null,
    modifier: Modifier = Modifier,
    size: AvatarSize = AvatarSize.Medium,
    status: UserStatus? = null,
    onClick: (() -> Unit)? = null,
) {
    val spacing = sectSpacing()
    val palette = sectColors()

    val avatarSize = when (size) {
        AvatarSize.XSmall -> spacing.AvatarXs
        AvatarSize.Small -> spacing.AvatarSm
        AvatarSize.Medium -> spacing.AvatarMd
        AvatarSize.Large -> spacing.AvatarLg
        AvatarSize.XLarge -> spacing.AvatarXl
    }

    val statusSize = when (size) {
        AvatarSize.XSmall -> 8.dp
        AvatarSize.Small -> 10.dp
        AvatarSize.Medium -> 12.dp
        AvatarSize.Large -> 16.dp
        AvatarSize.XLarge -> 20.dp
    }

    val initials = name.split(" ").map { it.firstOrNull() }.filterNotNull().take(2).joinToString("").uppercase()

    Box(modifier = modifier.size(avatarSize)) {
        // Avatar background
        androidx.compose.material3.Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.PrimaryContainer, shapes.Circle)
        )

        // Image or initials
        imageUrl?.let { url ->
            // TODO: Coil/AsyncImage pour charger l'image
            // AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(shapes.Circle))
            Text(
                text = initials,
                style = SectTypography.TitleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.OnPrimaryContainer,
                modifier = Modifier.fillMaxSize().wrapContentSize(Alignment.Center)
            )
        } ?: Text(
            text = initials,
            style = SectTypography.TitleMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.OnPrimaryContainer,
            modifier = Modifier.fillMaxSize().wrapContentSize(Alignment.Center)
        )

        // Status indicator
        status?.let { s ->
            Box(
                modifier = Modifier
                    .size(statusSize)
                    .background(
                        color = when (s) {
                            UserStatus.Online -> palette.Success
                            UserStatus.Busy -> palette.Error
                            UserStatus.Away -> palette.Warning
                            UserStatus.Offline -> palette.OnSurfaceVariant.copy(alpha = 0.4f)
                        },
                        shape = shapes.Circle
                    )
                    .border(width = 2.dp, color = palette.Background, shape = shapes.Circle)
                    .align(Alignment.BottomEnd)
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// VARIANTS & DATA CLASSES
// ═══════════════════════════════════════════════════════════════

enum class BadgeVariant {
    Standard,    // Surface variant
    Filled,      // Primary filled
    Outlined,    // Primary outline
    Success,     // Green tint
    Warning,     // Yellow/Orange tint
    Error,       // Red tint
    Info,        // Blue tint
}

enum class BadgeSize {
    Small, Medium, Large
}

enum class DotSize {
    Small, Medium, Large
}

enum class AvatarSize {
    XSmall, Small, Medium, Large, XLarge
}

enum class UserStatus {
    Online, Busy, Away, Offline
}

data class BadgeColors(
    val containerColor: Color,
    val contentColor: Color,
    val selectedContainerColor: Color,
    val selectedContentColor: Color,
)

// ═══════════════════════════════════════════════════════════════
// PREVIEW
// ═══════════════════════════════════════════════════════════════

@Composable
fun SectBadgeVariantsPreview() {
    androidx.compose.foundation.layout.Column(
        modifier = Modifier.padding(spacing.ScreenPadding),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spacing.GapMd)
    ) {
        androidx.compose.foundation.layout.Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.GapSm)
        ) {
            SectBadge("Standard", variant = BadgeVariant.Standard)
            SectBadge("Filled", variant = BadgeVariant.Filled)
            SectBadge("Outlined", variant = BadgeVariant.Outlined)
            SectBadge("Success", variant = BadgeVariant.Success)
            SectBadge("Warning", variant = BadgeVariant.Warning)
            SectBadge("Error", variant = BadgeVariant.Error)
        }

        androidx.compose.foundation.layout.Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.GapSm)
        ) {
            SectBadge("Small", size = BadgeSize.Small)
            SectBadge("Medium", size = BadgeSize.Medium)
            SectBadge("Large", size = BadgeSize.Large)
        }

        androidx.compose.foundation.layout.Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.GapSm)
        ) {
            SectDotBadge(color = sectColors().Success)
            SectDotBadge(color = sectColors().Warning)
            SectDotBadge(color = sectColors().Error)
            SectDotBadge(color = sectColors().Info)
        }

        androidx.compose.foundation.layout.Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.GapMd)
        ) {
            SectAvatarBadge("John Doe")
            SectAvatarBadge("Jane Smith", status = UserStatus.Online, size = AvatarSize.Large)
            SectAvatarBadge("Bob Wilson", status = UserStatus.Away)
        }
    }
}