package com.sect.mobile.shared.designsystem.tokens

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * SECT Design System — Typographie
 *
 * Police système par défaut (Inter/Roboto/San Francisco) + tailles fluides.
 * Pas de police custom pour réduire la taille du bundle et garantir le rendu natif.
 *
 * Échelle : 12, 14, 16, 18, 20, 24, 30, 36, 48, 60
 * Ratio ~1.25 (Major Third) — harmonie visuelle
 */
object SectTypography {

    // ═══════════════════════════════════════════════
    // FONT FAMILIES
    // ═══════════════════════════════════════════════

    /** Police par défaut (système) */
    val FontFamilyDefault = FontFamily.Default

    /** Police monospace (code, matricules) */
    val FontFamilyMono = FontFamily.Monospace

    /** Police serif (lecture longue, éditorial) — optionnel */
    val FontFamilySerif = FontFamily.Serif

    // ═══════════════════════════════════════════════
    // TEXT STYLES — Material 3 aligned
    // ═══════════════════════════════════════════════

    // Display — Grands titres d'écran, hero
    val DisplayLarge = TextStyle(
        fontFamily = FontFamilyDefault,
        fontWeight = FontWeight.Bold,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = -0.25.sp
    )

    val DisplayMedium = TextStyle(
        fontFamily = FontFamilyDefault,
        fontWeight = FontWeight.Bold,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp
    )

    val DisplaySmall = TextStyle(
        fontFamily = FontFamilyDefault,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp
    )

    // Headline — Titres de sections principales
    val HeadlineLarge = TextStyle(
        fontFamily = FontFamilyDefault,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp
    )

    val HeadlineMedium = TextStyle(
        fontFamily = FontFamilyDefault,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.sp
    )

    val HeadlineSmall = TextStyle(
        fontFamily = FontFamilyDefault,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp
    )

    // Title — Titres de cartes, dialogs, bottom sheets
    val TitleLarge = TextStyle(
        fontFamily = FontFamilyDefault,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    )

    val TitleMedium = TextStyle(
        fontFamily = FontFamilyDefault,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    )

    val TitleSmall = TextStyle(
        fontFamily = FontFamilyDefault,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp
    )

    // Body — Texte de fond, paragraphes
    val BodyLarge = TextStyle(
        fontFamily = FontFamilyDefault,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )

    val BodyMedium = TextStyle(
        fontFamily = FontFamilyDefault,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp
    )

    val BodySmall = TextStyle(
        fontFamily = FontFamilyDefault,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    )

    // Label — Boutons, chips, tabs, labels de formulaires
    val LabelLarge = TextStyle(
        fontFamily = FontFamilyDefault,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    )

    val LabelMedium = TextStyle(
        fontFamily = FontFamilyDefault,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )

    val LabelSmall = TextStyle(
        fontFamily = FontFamilyDefault,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )

    // ═══════════════════════════════════════════════
    // SEMANTIC STYLES — Usage contextuel
    // ═══════════════════════════════════════════════

    /** Titre d'écran (AppBar, header principal) */
    val ScreenTitle = HeadlineSmall.copy(fontWeight = FontWeight.Bold)

    /** Sous-titre d'écran / section */
    val SectionTitle = TitleLarge.copy(fontWeight = FontWeight.SemiBold)

    /** Titre de carte / item de liste */
    val CardTitle = TitleMedium

    /** Sous-titre de carte / métadonnées */
    val CardSubtitle = BodyMedium

    /** Texte de corps principal */
    val Paragraph = BodyLarge

    /** Texte secondaire / aide / hint */
    val Caption = BodySmall.copy(color = SectColors.Light.OnSurfaceVariant)

    /** Bouton principal */
    val Button = LabelLarge

    /** Bouton texte / lien */
    val ButtonText = LabelLarge.copy(fontWeight = FontWeight.Normal)

    /** Onglet navigation */
    val Tab = LabelMedium

    /** Chip / Badge */
    val Chip = LabelSmall

    /** Input label */
    val InputLabel = BodySmall.copy(fontWeight = FontWeight.Medium)

    /** Input value */
    val InputValue = BodyLarge

    /** Message d'erreur */
    val Error = BodySmall.copy(color = SectColors.Light.Error)

    /** Succès / Validation */
    val Success = BodySmall.copy(color = SectColors.Light.Success)

    /** Code / Monospace (matricule, JSON, etc.) */
    val Code = BodyMedium.copy(fontFamily = FontFamilyMono)

    /** Citation / Bloc éditorial */
    val Quote = BodyLarge.copy(
        fontFamily = FontFamilySerif,
        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
        color = SectColors.Light.OnSurfaceVariant
    )

    // ═══════════════════════════════════════════════
    // RESPONSIVE HELPERS
    // ═══════════════════════════════════════════════

    /**
     * Adapte la taille selon la densité / taille d'écran.
     * À utiliser dans les composants pour fluidité tablette/desktop.
     */
    @Composable
    fun responsiveFontSize(base: TextStyle, scale: Float = 1.0f): TextStyle = base

    // Note : l'implémentation réelle utilise LocalConfiguration.current
    // et LocalDensity.current pour calculer le scale dynamiquement.
}