package com.sect.mobile.shared.designsystem.tokens

import androidx.compose.ui.graphics.Color

/**
 * SECT Design System — Palette "Savane EdTech"
 *
 * Identité africaine : terres cuites, or sable, vert forêt, bleu nuit.
 * Accessible (WCAG AA) en light & dark.
 *
 * Couleurs principales :
 * - Primary (Terre Cuite) : actions principales, accents chauds
 * - Secondary (Or Sable) : highlights, warnings, progression
 * - Tertiary (Vert Forêt) : succès, validation, nature
 * - Surface/Background : neutres chauds (pas de gris froid)
 * - Error : Rouge terre (pas de rouge vif agressif)
 */
object SectColors {

    // ═══════════════════════════════════════════════
    // LIGHT THEME — "Savane au lever du jour"
    // ═══════════════════════════════════════════════

    object Light {
        // Primary — Terre Cuite (chaleur, action)
        val Primary = Color(0xFFC85C3A)
        val PrimaryVariant = Color(0xFFA64428)
        val OnPrimary = Color.White
        val PrimaryContainer = Color(0xFFFFE5DD)
        val OnPrimaryContainer = Color(0xFF4A1E12)

        // Secondary — Or Sable (énergie, attention)
        val Secondary = Color(0xFFD4A017)
        val SecondaryVariant = Color(0xFFB8860B)
        val OnSecondary = Color(0xFF1D1800)
        val SecondaryContainer = Color(0xFFFFF3D4)
        val OnSecondaryContainer = Color(0xFF3D2E00)

        // Tertiary — Vert Forêt (réussite, nature)
        val Tertiary = Color(0xFF2D6A4F)
        val TertiaryVariant = Color(0xFF1B4D3E)
        val OnTertiary = Color.White
        val TertiaryContainer = Color(0xFFD4EDDA)
        val OnTertiaryContainer = Color(0xFF0F2B1F)

        // Error — Rouge Terre (douceur dans l'erreur)
        val Error = Color(0xFFB84B3A)
        val OnError = Color.White
        val ErrorContainer = Color(0xFFFDECEA)
        val OnErrorContainer = Color(0xFF4A1712)

        // Surface & Background — Neutres chauds
        val Surface = Color(0xFFFFFBF8)
        val OnSurface = Color(0xFF1D1B1A)
        val SurfaceVariant = Color(0xFFF0E8E3)
        val OnSurfaceVariant = Color(0xFF4A4441)
        val SurfaceContainer = Color(0xFFF5EDE8)
        val SurfaceContainerHigh = Color(0xFFE8DFD9)
        val SurfaceContainerHighest = Color(0xFFDCD4CD)

        // Background
        val Background = Color(0xFFFFFDF9)
        val OnBackground = Color(0xFF1D1B1A)

        // Outline & Separators
        val Outline = Color(0xFFD4CAC3)
        val OutlineVariant = Color(0xFFE0D6CF)

        // Inverse
        val InverseSurface = Color(0xFF2E2A28)
        val InverseOnSurface = Color(0xFFF5EDE8)
        val InversePrimary = Color(0xFFFFB4A0)

        // Status sémantiques
        val Success = Tertiary
        val Warning = Secondary
        val Info = Color(0xFF3A7BC8) // Bleu nuit doux
        val OnInfo = Color.White

        // Kente accent (identité africaine - bandes décoratives)
        val KentePrimary = Color(0xFFC85C3A)   // Terre cuite
        val KenteSecondary = Color(0xFFD4A017) // Or sable
        val KenteTertiary = Color(0xFF2D6A4F)  // Vert forêt
        val KenteQuaternary = Color(0xFF1D3A5C) // Bleu nuit
    }

    // ═══════════════════════════════════════════════
    // DARK THEME — "Savane sous les étoiles"
    // ═══════════════════════════════════════════════

    object Dark {
        // Primary — Terre Cuite éclatée
        val Primary = Color(0xFFFFB4A0)
        val PrimaryVariant = Color(0xFFFF9B82)
        val OnPrimary = Color(0xFF3D150A)
        val PrimaryContainer = Color(0xFF8B3A25)
        val OnPrimaryContainer = Color(0xFFFFE5DD)

        // Secondary — Or Sable lumineux
        val Secondary = Color(0xFFFFD54F)
        val SecondaryVariant = Color(0xFFFFC832)
        val OnSecondary = Color(0xFF1D1800)
        val SecondaryContainer = Color(0xFF8B7010)
        val OnSecondaryContainer = Color(0xFFFFF3D4)

        // Tertiary — Vert Forêt lumineux
        val Tertiary = Color(0xFF81C784)
        val TertiaryVariant = Color(0xFF66BB6A)
        val OnTertiary = Color(0xFF0B2515)
        val TertiaryContainer = Color(0xFF1B4D3E)
        val OnTertiaryContainer = Color(0xFFD4EDDA)

        // Error — Rouge Terre adouci
        val Error = Color(0xFFFF8A7A)
        val OnError = Color(0xFF3D1008)
        val ErrorContainer = Color(0xFF8B3A25)
        val OnErrorContainer = Color(0xFFFDECEA)

        // Surface & Background — Nuitées chaudes
        val Surface = Color(0xFF2E2A28)
        val OnSurface = Color(0xFFF5EDE8)
        val SurfaceVariant = Color(0xFF4A4441)
        val OnSurfaceVariant = Color(0xFFD4CAC3)
        val SurfaceContainer = Color(0xFF383330)
        val SurfaceContainerHigh = Color(0xFF423D3A)
        val SurfaceContainerHighest = Color(0xFF4D4743)

        // Background
        val Background = Color(0xFF1D1A18)
        val OnBackground = Color(0xFFF5EDE8)

        // Outline & Separators
        val Outline = Color(0xFF6D645F)
        val OutlineVariant = Color(0xFF5A524D)

        // Inverse
        val InverseSurface = Color(0xFFF5EDE8)
        val InverseOnSurface = Color(0xFF2E2A28)
        val InversePrimary = Color(0xFFC85C3A)

        // Status sémantiques
        val Success = Tertiary
        val Warning = Secondary
        val Info = Color(0xFF7AB4FF)
        val OnInfo = Color(0xFF0D1B2E)

        // Kente accent
        val KentePrimary = Color(0xFFFFB4A0)
        val KenteSecondary = Color(0xFFFFD54F)
        val KenteTertiary = Color(0xFF81C784)
        val KenteQuaternary = Color(0xFF7AB4FF)
    }

    // ═══════════════════════════════════════════════
    // HELPERS
    // ═══════════════════════════════════════════════

    /** Retourne la palette selon le thème actuel */
    @Composable
    fun currentPalette(): Palette = LocalPalette.current

    @Composable
    fun currentPalette(isDark: Boolean): Palette = if (isDark) DarkPalette else LightPalette
}

private object LightPalette : Palette by SectColors.Light
private object DarkPalette : Palette by SectColors.Dark

/**
 * Interface pour injection de thème (testable, multi-plateforme)
 */
interface Palette {
    // Primary
    val Primary: Color
    val PrimaryVariant: Color
    val OnPrimary: Color
    val PrimaryContainer: Color
    val OnPrimaryContainer: Color

    // Secondary
    val Secondary: Color
    val SecondaryVariant: Color
    val OnSecondary: Color
    val SecondaryContainer: Color
    val OnSecondaryContainer: Color

    // Tertiary
    val Tertiary: Color
    val TertiaryVariant: Color
    val OnTertiary: Color
    val TertiaryContainer: Color
    val OnTertiaryContainer: Color

    // Error
    val Error: Color
    val OnError: Color
    val ErrorContainer: Color
    val OnErrorContainer: Color

    // Surface
    val Surface: Color
    val OnSurface: Color
    val SurfaceVariant: Color
    val OnSurfaceVariant: Color
    val SurfaceContainer: Color
    val SurfaceContainerHigh: Color
    val SurfaceContainerHighest: Color

    // Background
    val Background: Color
    val OnBackground: Color

    // Outline
    val Outline: Color
    val OutlineVariant: Color

    // Inverse
    val InverseSurface: Color
    val InverseOnSurface: Color
    val InversePrimary: Color

    // Status
    val Success: Color
    val Warning: Color
    val Info: Color
    val OnInfo: Color

    // Kente
    val KentePrimary: Color
    val KenteSecondary: Color
    val KenteTertiary: Color
    val KenteQuaternary: Color
}