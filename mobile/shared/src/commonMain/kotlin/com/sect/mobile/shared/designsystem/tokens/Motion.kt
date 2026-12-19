package com.sect.mobile.shared.designsystem.tokens

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.ms

/**
 * SECT Design System — Motion & Animation
 *
 * Animations fluides, organiques (ressort "Savane") + transitions standard.
 * Respecte `prefersReducedMotion` accessibilité.
 */
object SectMotion {

    // ═══════════════════════════════════════════════
    // DURATIONS
    // ═══════════════════════════════════════════════

    val Instant = 0.ms
    val XFast = 50.ms
    val Fast = 100.ms
    val Medium = 200.ms
    val MediumSlow = 300.ms
    val Slow = 400.ms
    val XSlow = 500.ms
    val XXSlow = 700.ms

    // ═══════════════════════════════════════════════
    // EASINGS (Courbes de Bézier)
    // ═══════════════════════════════════════════════

    /** Standard — entrée/sortie équilibrée */
    val EasingStandard = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0.0f, 0.38f, 0.9f)

    /** Accéléré — sortie rapide */
    val EasingAccelerate = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 1f, 1f)

    /** Ralenti — entrée douce */
    val EasingDecelerate = androidx.compose.animation.core.CubicBezierEasing(0.0f, 0.0f, 0.2f, 1f)

    /** Accéléré-Ralenti — transitions complexes */
    val EasingAccelerateDecelerate = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0.0f, 0.2f, 1f)

    /** "Savane" — ressort organique, rebond naturel */
    val EasingSavane = androidx.compose.animation.core.CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

    // ═══════════════════════════════════════════════
    // ANIMATION SPECS — Prêts à l'emploi
    // ═══════════════════════════════════════════════

    /** Transition standard (navigation, tabs, cards) */
    val Standard = tween<Int>(
        durationMillis = Medium,
        easing = EasingStandard
    )

    /** Transition rapide (chips, badges, toggles) */
    val FastSpec = tween<Int>(
        durationMillis = Fast,
        easing = EasingDecelerate
    )

    /** Transition lente (modals, bottom sheets, hero) */
    val SlowSpec = tween<Int>(
        durationMillis = Slow,
        easing = EasingStandard
    )

    /** Ressort "Savane" — organique, vivant (FAB, pull-to-refresh, empty state) */
    val SavaneSpring = spring<Int>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessLow
    )

    /** Ressort doux — modals, dialogs */
    val GentleSpring = spring<Int>(
        dampingRatio = Spring.DampingRatioHighBouncy,
        stiffness = Spring.StiffnessMedium
    )

    /** Ressort réactif — boutons, interactions tactiles */
    val ResponsiveSpring = spring<Int>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessHigh
    )

    /** Entrée d'écran (fade + slide up) */
    val ScreenEnter = tween<Int>(
        durationMillis = MediumSlow,
        easing = EasingDecelerate
    )

    /** Sortie d'écran (fade + slide down) */
    val ScreenExit = tween<Int>(
        durationMillis = Fast,
        easing = EasingAccelerate
    )

    /** Partage d'élément (shared element transition) */
    val SharedElement = tween<Int>(
        durationMillis = Slow,
        easing = EasingStandard
    )

    // ═══════════════════════════════════════════════
    // SEMANTIC ANIMATIONS
    // ═══════════════════════════════════════════════

    /** Bouton pressé (scale down rapide) */
    val ButtonPress = tween<Float>(durationMillis = XFast, easing = EasingAccelerate)

    /** Bouton relâché (spring back) */
    val ButtonRelease = ResponsiveSpring

    /** Ripple / InkWell */
    val Ripple = tween<Float>(durationMillis = Fast, easing = EasingDecelerate)

    /** Chargement / Skeleton pulse */
    val SkeletonPulse = tween<Float>(
        durationMillis = 1500,
        easing = EasingAccelerateDecelerate,
        delayMillis = 0,
        repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
        infiniteRepeatable = true
    )

    /** Shimmer (contenu en chargement) */
    val Shimmer = tween<Float>(
        durationMillis = 1200,
        easing = EasingStandard,
        infiniteRepeatable = true
    )

    /** Pull-to-refresh */
    val PullToRefresh = SavaneSpring

    /** Swipe action (delete, archive) */
    val SwipeAction = tween<Int>(durationMillis = Medium, easing = EasingStandard)

    /** Expansion / Collapse (accordion, expandable card) */
    val ExpandCollapse = tween<Int>(durationMillis = Medium, easing = EasingStandard)

    /** Navigation rail / Bottom bar adaptatif */
    val NavAdaptive = tween<Int>(durationMillis = MediumSlow, easing = EasingDecelerate)

    /** FAB morph (extended ↔ collapsed) */
    val FabMorph = tween<Int>(durationMillis = Medium, easing = EasingStandard)

    /** Toast / Snackbar appear */
    val ToastAppear = tween<Int>(durationMillis = Medium, easing = EasingDecelerate)

    /** Toast / Snackbar dismiss */
    val ToastDismiss = tween<Int>(durationMillis = Fast, easing = EasingAccelerate)

    // ═══════════════════════════════════════════════
    // PAGE TRANSITIONS (Navigation)
    // ═══════════════════════════════════════════════

    /** Push vers nouvelle page (défaut) */
    val NavPush = tween<Int>(durationMillis = Medium, easing = EasingStandard)

    /** Pop retour (plus rapide) */
    val NavPop = tween<Int>(durationMillis = Fast, easing = EasingDecelerate)

    /** Deep link / external open */
    val NavDeepLink = tween<Int>(durationMillis = MediumSlow, easing = EasingDecelerate)

    /** Tab switch (bottom nav) */
    val NavTab = tween<Int>(durationMillis = Fast, easing = EasingDecelerate)

    // ═══════════════════════════════════════════════
    // REDUCED MOTION SUPPORT
    // ═══════════════════════════════════════════════

    /** Retourne spec adaptée selon prefersReducedMotion */
    @Composable
    fun reducedMotionSpec<T>(normal: AnimationSpec<T>, reduced: AnimationSpec<T> = tween(0)): AnimationSpec<T> {
        val prefersReducedMotion = LocalPreferences.current.preferences.getBoolean(
            "reduced_motion", false
        )
        return if (prefersReducedMotion) reduced else normal
    }

    // Note : LocalPreferences doit être fourni par la plateforme (Android/iOS)
    // via CompositionLocal. Voir PlatformModule.kt
}