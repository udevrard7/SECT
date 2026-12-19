package com.sect.mobile.shared.designsystem.tokens

import androidx.compose.ui.unit.dp

/**
 * SECT Design System — Espacement & Dimensions
 *
 * Système 4dp base (Material) + échelle 8dp pour layout majeur.
 * Cohérence verticale/horizontale, responsive.
 */
object SectSpacing {

    // ═══════════════════════════════════════════════
    // BASE UNIT — 4dp
    // ═══════════════════════════════════════════════

    val None = 0.dp
    val Xxxs = 2.dp   // 0.5x
    val Xxs = 4.dp    // 1x
    val Xs = 8.dp     // 2x
    val Sm = 12.dp    // 3x
    val Md = 16.dp    // 4x — standard
    val Lg = 24.dp    // 6x
    val Xl = 32.dp    // 8x
    val Xxl = 48.dp   // 12x
    val Xxxl = 64.dp  // 16x

    // ═══════════════════════════════════════════════
    // SEMANTIC SPACING — Usage contextuel
    // ═══════════════════════════════════════════════

    // Content padding (écrans, cards, dialogs)
    val ScreenPadding = Md        // 16dp — marge standard écran
    val ScreenPaddingLarge = Lg   // 24dp — écrans aérés
    val CardPadding = Md          // 16dp — intérieur carte
    val CardPaddingSmall = Sm     // 12dp — carte compacte
    val DialogPadding = Lg        // 24dp — dialogs/bottom sheets

    // Gaps (entre éléments)
    val GapXxxs = Xxxs   // 2dp — inline micro
    val GapXxs = Xxs     // 4dp — inline tight
    val GapXs = Xs       // 8dp — inline standard
    val GapSm = Sm       // 12dp — inline relaxed
    val GapMd = Md       // 16dp — block standard
    val GapLg = Lg       // 24dp — section
    val GapXl = Xl       // 32dp — major section

    // Stack spacing (Colonnes verticales)
    val StackXxs = Xxs   // 4dp — very tight
    val StackXs = Xs     // 8dp — tight
    val StackSm = Sm     // 12dp — standard
    val StackMd = Md     // 16dp — relaxed
    val StackLg = Lg     // 24dp — section break
    val StackXl = Xl     // 32dp — major break

    // Inset (padding interne composants)
    val InsetXxs = Xxs   // 4dp — button icon, chip
    val InsetXs = Xs     // 8dp — button standard, input
    val InsetSm = Sm     // 12dp — button large, list item
    val InsetMd = Md     // 16dp — card content

    // ═══════════════════════════════════════════════
    // COMPONENT DIMENSIONS
    // ═══════════════════════════════════════════════

    // Touch targets (accessibilité 48dp min)
    val TouchTargetMin = 48.dp
    val TouchTargetComfortable = 56.dp

    // Icons
    val IconXxs = 12.dp
    val IconXs = 16.dp
    val IconSm = 20.dp
    val IconMd = 24.dp
    val IconLg = 32.dp
    val IconXl = 48.dp
    val IconXxl = 64.dp

    // Avatar
    val AvatarXs = 24.dp
    val AvatarSm = 32.dp
    val AvatarMd = 40.dp
    val AvatarLg = 56.dp
    val AvatarXl = 80.dp
    val AvatarXxl = 120.dp

    // Button heights
    val ButtonHeightSm = 36.dp
    val ButtonHeightMd = 48.dp
    val ButtonHeightLg = 56.dp

    // Input heights
    val InputHeightSm = 40.dp
    val InputHeightMd = 48.dp
    val InputHeightLg = 56.dp

    // Bottom Navigation
    val BottomNavHeight = 72.dp
    val BottomNavHeightCompact = 64.dp

    // Top App Bar
    val TopAppBarHeight = 64.dp
    val TopAppBarHeightCollapsed = 56.dp

    // FAB
    val FabSize = 56.dp
    val FabSizeMini = 40.dp

    // Divider thickness
    val DividerThickness = 1.dp
    val DividerThicknessBold = 2.dp
    val KenteDividerThickness = 3.dp

    // ═══════════════════════════════════════════════
    // BREAKPOINTS (pour responsive)
    // ═══════════════════════════════════════════════

    /** Mobile < 600dp */
    val BreakpointMobile = 599.dp
    /** Tablette 600-839dp */
    val BreakpointTablet = 839.dp
    /** Desktop 840-1199dp */
    val BreakpointDesktop = 1199.dp
    /** Large desktop ≥ 1200dp */
    val BreakpointLargeDesktop = 1200.dp

    // ═══════════════════════════════════════════════
    // HELPERS COMPOSABLE
    // ═══════════════════════════════════════════════

    @Composable
    fun isTabletOrLarger(): Boolean {
        val width = LocalConfiguration.current.screenWidthDp.dp
        return width >= BreakpointTablet
    }

    @Composable
    fun isDesktopOrLarger(): Boolean {
        val width = LocalConfiguration.current.screenWidthDp.dp
        return width >= BreakpointDesktop
    }

    @Composable
    fun responsiveScreenPadding(): androidx.compose.ui.unit.Dp =
        if (isDesktopOrLarger()) Xxl else if (isTabletOrLarger()) Lg else Md

    @Composable
    fun responsiveGap(): androidx.compose.ui.unit.Dp =
        if (isDesktopOrLarger()) Xl else if (isTabletOrLarger()) Lg else Md
}