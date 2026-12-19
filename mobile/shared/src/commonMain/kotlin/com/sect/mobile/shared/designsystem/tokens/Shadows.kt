package com.sect.mobile.shared.designsystem.tokens

import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.dp

/**
 * SECT Design System — Ombres & Élévation
 *
 * Système d'élévation cohérent (0-24dp) avec ombres douces, chaudes.
 * Ombres "Savane" : teinte terre cuite subtile au lieu de noir pur.
 */
object SectShadows {

    // ═══════════════════════════════════════════════
    // ELEVATION LEVELS (Material 3 aligned)
    // ═══════════════════════════════════════════════

    /** Niveau 0 — Aucune ombre (surface au raz) */
    val Level0 = Shadow(
        ambiant = androidx.compose.ui.graphics.Color.Transparent,
        spot = androidx.compose.ui.graphics.Color.Transparent,
        blurRadius = 0.dp
    )

    /** Niveau 1 — Carte plate, chip, input focus */
    val Level1 = Shadow(
        ambiant = SectColors.Light.Primary.copy(alpha = 0.08f),
        spot = SectColors.Light.Primary.copy(alpha = 0.12f),
        blurRadius = 4.dp
    )

    /** Niveau 2 — Carte standard, button élevé, FAB repos */
    val Level2 = Shadow(
        ambiant = SectColors.Light.Primary.copy(alpha = 0.10f),
        spot = SectColors.Light.Primary.copy(alpha = 0.15f),
        blurRadius = 8.dp
    )

    /** Niveau 3 — Carte hero, dialog, bottom sheet, dropdown */
    val Level3 = Shadow(
        ambiant = SectColors.Light.Primary.copy(alpha = 0.12f),
        spot = SectColors.Light.Primary.copy(alpha = 0.18f),
        blurRadius = 16.dp
    )

    /** Niveau 4 — Modal plein écran, navigation drawer, snackbar */
    val Level4 = Shadow(
        ambiant = SectColors.Light.Primary.copy(alpha = 0.15f),
        spot = SectColors.Light.Primary.copy(alpha = 0.22f),
        blurRadius = 24.dp
    )

    /** Niveau 5 — Toast, tooltip, popover, FAB pressé */
    val Level5 = Shadow(
        ambiant = SectColors.Light.Primary.copy(alpha = 0.18f),
        spot = SectColors.Light.Primary.copy(alpha = 0.25f),
        blurRadius = 32.dp
    )

    // ═══════════════════════════════════════════════
    // SEMANTIC SHADOWS
    // ═══════════════════════════════════════════════

    /** Carte standard (dashboard, liste, contenu) */
    val Card = Level2

    /** Carte survolée / pressée / focus */
    val CardHovered = Level3
    val CardPressed = Level1

    /** Bouton élevé (contenu principal) */
    val ButtonElevated = Level2
    val ButtonElevatedHovered = Level3
    val ButtonElevatedPressed = Level1

    /** Bouton ton-sur-ton (outlined, text) */
    val ButtonTonal = Level0

    /** FAB */
    val Fab = Level3
    val FabPressed = Level4

    /** Dialog / Bottom Sheet / Modal */
    val Modal = Level4

    /** Dropdown / Menu / Popover */
    val Dropdown = Level3

    /** Navigation Bar (bottom) */
    val NavBar = Level3

    /** Top App Bar (scrolled) */
    val TopAppBar = Level1

    /** Chip / Badge */
    val Chip = Level1

    /** Avatar */
    val Avatar = Level1

    /** Divider (subtil) */
    val Divider = Level0

    // ═══════════════════════════════════════════════
    // DARK THEME OVERRIDES
    // ═══════════════════════════════════════════════

    object Dark {
        /** En dark, ombres plus douces, plus diffuses */
        val Level1 = Shadow(
            ambiant = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.20f),
            spot = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.15f),
            blurRadius = 4.dp
        )

        val Level2 = Shadow(
            ambiant = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.25f),
            spot = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.20f),
            blurRadius = 8.dp
        )

        val Level3 = Shadow(
            ambiant = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.30f),
            spot = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.25f),
            blurRadius = 16.dp
        )

        val Level4 = Shadow(
            ambiant = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f),
            spot = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.30f),
            blurRadius = 24.dp
        )

        val Level5 = Shadow(
            ambiant = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.40f),
            spot = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f),
            blurRadius = 32.dp
        )
    }

    // ═══════════════════════════════════════════════
    // HELPERS
    // ═══════════════════════════════════════════════

    /** Retourne l'ombre selon le thème (light/dark) */
    @Composable
    fun elevation(level: Int = 2, isDark: Boolean = false): Shadow {
        val shadows = if (isDark) DarkShadows() else LightShadows()
        return when (level) {
            0 -> shadows.Level0
            1 -> shadows.Level1
            2 -> shadows.Level2
            3 -> shadows.Level3
            4 -> shadows.Level4
            5 -> shadows.Level5
            else -> shadows.Level2
        }
    }

    private class LightShadows {
        val Level0 = Level0
        val Level1 = Level1
        val Level2 = Level2
        val Level3 = Level3
        val Level4 = Level4
        val Level5 = Level5
    }

    private class DarkShadows {
        val Level0 = Level0
        val Level1 = Dark.Level1
        val Level2 = Dark.Level2
        val Level3 = Dark.Level3
        val Level4 = Dark.Level4
        val Level5 = Dark.Level5
    }
}