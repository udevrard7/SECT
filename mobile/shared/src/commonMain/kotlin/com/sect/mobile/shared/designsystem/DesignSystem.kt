package com.sect.mobile.shared.designsystem

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import com.sect.mobile.shared.designsystem.tokens.*

/**
 * SECT Design System — Point d'entrée unique
 *
 * Aggège tous les tokens (Colors, Typography, Spacing, Shapes, Shadows, Motion)
 * et fournit le thème Material 3 personnalisé "Savane".
 *
 * Usage :
 * ```
 * SectTheme { // ton app }
 * // Dans un composant :
 * val colors = SectColors.currentPalette()
 * val typo = SectTypography
 * val spacing = SectSpacing
 * val shapes = SectShapes
 * val shadows = SectShadows
 * val motion = SectMotion
 * ```
 */

// ═══════════════════════════════════════════════════════════════
// COLOR SCHEMES — Material 3 bridging
// ═══════════════════════════════════════════════════════════════

private val LightColorScheme = lightColorScheme(
    primary = SectColors.Light.Primary,
    primaryContainer = SectColors.Light.PrimaryContainer,
    secondary = SectColors.Light.Secondary,
    secondaryContainer = SectColors.Light.SecondaryContainer,
    tertiary = SectColors.Light.Tertiary,
    tertiaryContainer = SectColors.Light.TertiaryContainer,
    error = SectColors.Light.Error,
    errorContainer = SectColors.Light.ErrorContainer,
    surface = SectColors.Light.Surface,
    surfaceVariant = SectColors.Light.SurfaceVariant,
    background = SectColors.Light.Background,
    outline = SectColors.Light.Outline,
    outlineVariant = SectColors.Light.OutlineVariant,
    inverseSurface = SectColors.Light.InverseSurface,
    inversePrimary = SectColors.Light.InversePrimary,
    onPrimary = SectColors.Light.OnPrimary,
    onPrimaryContainer = SectColors.Light.OnPrimaryContainer,
    onSecondary = SectColors.Light.OnSecondary,
    onSecondaryContainer = SectColors.Light.OnSecondaryContainer,
    onTertiary = SectColors.Light.OnTertiary,
    onTertiaryContainer = SectColors.Light.OnTertiaryContainer,
    onError = SectColors.Light.OnError,
    onErrorContainer = SectColors.Light.OnErrorContainer,
    onSurface = SectColors.Light.OnSurface,
    onSurfaceVariant = SectColors.Light.OnSurfaceVariant,
    onBackground = SectColors.Light.OnBackground,
    onInverseSurface = SectColors.Light.InverseOnSurface,
    surfaceContainer = SectColors.Light.SurfaceContainer,
    surfaceContainerHigh = SectColors.Light.SurfaceContainerHigh,
    surfaceContainerHighest = SectColors.Light.SurfaceContainerHighest,
    surfaceContainerLow = SectColors.Light.Surface,
    surfaceContainerLowest = SectColors.Light.Background,
    surfaceBright = SectColors.Light.Surface,
    surfaceDim = SectColors.Light.SurfaceVariant,
)

private val DarkColorScheme = darkColorScheme(
    primary = SectColors.Dark.Primary,
    primaryContainer = SectColors.Dark.PrimaryContainer,
    secondary = SectColors.Dark.Secondary,
    secondaryContainer = SectColors.Dark.SecondaryContainer,
    tertiary = SectColors.Dark.Tertiary,
    tertiaryContainer = SectColors.Dark.TertiaryContainer,
    error = SectColors.Dark.Error,
    errorContainer = SectColors.Dark.ErrorContainer,
    surface = SectColors.Dark.Surface,
    surfaceVariant = SectColors.Dark.SurfaceVariant,
    background = SectColors.Dark.Background,
    outline = SectColors.Dark.Outline,
    outlineVariant = SectColors.Dark.OutlineVariant,
    inverseSurface = SectColors.Dark.InverseSurface,
    inversePrimary = SectColors.Dark.InversePrimary,
    onPrimary = SectColors.Dark.OnPrimary,
    onPrimaryContainer = SectColors.Dark.OnPrimaryContainer,
    onSecondary = SectColors.Dark.OnSecondary,
    onSecondaryContainer = SectColors.Dark.OnSecondaryContainer,
    onTertiary = SectColors.Dark.OnTertiary,
    onTertiaryContainer = SectColors.Dark.OnTertiaryContainer,
    onError = SectColors.Dark.OnError,
    onErrorContainer = SectColors.Dark.OnErrorContainer,
    onSurface = SectColors.Dark.OnSurface,
    onSurfaceVariant = SectColors.Dark.OnSurfaceVariant,
    onBackground = SectColors.Dark.OnBackground,
    onInverseSurface = SectColors.Dark.InverseOnSurface,
    surfaceContainer = SectColors.Dark.SurfaceContainer,
    surfaceContainerHigh = SectColors.Dark.SurfaceContainerHigh,
    surfaceContainerHighest = SectColors.Dark.SurfaceContainerHighest,
    surfaceContainerLow = SectColors.Dark.Surface,
    surfaceContainerLowest = SectColors.Dark.Background,
    surfaceBright = SectColors.Dark.Surface,
    surfaceDim = SectColors.Dark.SurfaceVariant,
)

// ═══════════════════════════════════════════════════════════════
// SHAPES — Material 3 bridging
// ═══════════════════════════════════════════════════════════════

private val SectShapesM3 = androidx.compose.material3.Shapes(
    extraSmall = SectShapes.Xxs,
    small = SectShapes.Xs,
    medium = SectShapes.Sm,
    large = SectShapes.Md,
    extraLarge = SectShapes.Lg,
)

// ═══════════════════════════════════════════════════════════════
// TYPOGRAPHY — Material 3 bridging
// ═══════════════════════════════════════════════════════════════

private val SectTypographyM3 = androidx.compose.material3.Typography(
    displayLarge = SectTypography.DisplayLarge,
    displayMedium = SectTypography.DisplayMedium,
    displaySmall = SectTypography.DisplaySmall,
    headlineLarge = SectTypography.HeadlineLarge,
    headlineMedium = SectTypography.HeadlineMedium,
    headlineSmall = SectTypography.HeadlineSmall,
    titleLarge = SectTypography.TitleLarge,
    titleMedium = SectTypography.TitleMedium,
    titleSmall = SectTypography.TitleSmall,
    bodyLarge = SectTypography.BodyLarge,
    bodyMedium = SectTypography.BodyMedium,
    bodySmall = SectTypography.BodySmall,
    labelLarge = SectTypography.LabelLarge,
    labelMedium = SectTypography.LabelMedium,
    labelSmall = SectTypography.LabelSmall,
)

// ═══════════════════════════════════════════════════════════════
// COMPOSITION LOCALS — Accès aux tokens custom
// ═══════════════════════════════════════════════════════════════

/** Palette de couleurs custom (étendue vs Material) */
internal val LocalSectPalette = staticCompositionLocalOf {
    SectColors.LightPalette
}

/** Espacement custom */
internal val LocalSectSpacing = staticCompositionLocalOf {
    SectSpacing
}

/** Formes custom */
internal val LocalSectShapes = staticCompositionLocalOf {
    SectShapes
}

/** Ombres custom */
internal val LocalSectShadows = staticCompositionLocalOf {
    SectShadows
}

/** Motion custom */
internal val LocalSectMotion = staticCompositionLocalOf {
    SectMotion
}

/** Préférences utilisateur (reduced motion, etc.) */
internal val LocalUserPreferences = staticCompositionLocalOf {
    UserPreferences()
}

data class UserPreferences(
    val prefersReducedMotion: Boolean = false,
    val prefersHighContrast: Boolean = false,
    val fontScale: Float = 1.0f,
)

// ═══════════════════════════════════════════════════════════════
// EXTENSIONS — Accès ergonomique dans les composants
// ═══════════════════════════════════════════════════════════════

@Composable
fun sectColors(): Palette = LocalSectPalette.current

@Composable
fun sectSpacing(): SectSpacing.type = LocalSectSpacing.current

@Composable
fun sectShapes(): SectShapes.type = LocalSectShapes.current

@Composable
fun sectShadows(): SectShadows.type = LocalSectShadows.current

@Composable
fun sectMotion(): SectMotion.type = LocalSectMotion.current

@Composable
fun userPrefs(): UserPreferences = LocalUserPreferences.current

// ═══════════════════════════════════════════════════════════════
// SECT THEME — Composant racine
// ═══════════════════════════════════════════════════════════════

@Composable
fun SectTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) SectColors.DarkPalette else SectColors.LightPalette
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val shadows = if (darkTheme) SectShadows.Dark else SectShadows

    CompositionLocalProvider(
        LocalSectPalette provides palette,
        LocalSectSpacing provides SectSpacing,
        LocalSectShapes provides SectShapes,
        LocalSectShadows provides shadows,
        LocalSectMotion provides SectMotion,
        LocalUserPreferences provides UserPreferences()
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = SectShapesM3,
            typography = SectTypographyM3,
            content = content
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// HELPERS — Couleurs sémantiques étendues
// ═══════════════════════════════════════════════════════════════

@Composable
fun SectColor(
    primary: Color = sectColors().Primary,
    secondary: Color = sectColors().Secondary,
    tertiary: Color = sectColors().Tertiary,
    error: Color = sectColors().Error,
    success: Color = sectColors().Success,
    warning: Color = sectColors().Warning,
    info: Color = sectColors().Info,
    kentePrimary: Color = sectColors().KentePrimary,
    kenteSecondary: Color = sectColors().KenteSecondary,
    kenteTertiary: Color = sectColors().KenteTertiary,
    kenteQuaternary: Color = sectColors().KenteQuaternary,
) = object {
    val primaryColor = primary
    val secondaryColor = secondary
    val tertiaryColor = tertiary
    val errorColor = error
    val successColor = success
    val warningColor = warning
    val infoColor = info
    val kente1 = kentePrimary
    val kente2 = kenteSecondary
    val kente3 = kenteTertiary
    val kente4 = kenteQuaternary
}