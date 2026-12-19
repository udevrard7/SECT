package com.sect.mobile.shared.designsystem.tokens

import androidx.compose.ui.geometry.CornerSize
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * SECT Design System — Formes (Border Radius)
 *
 * Coins arrondis progressifs : aucun → petit → moyen → grand → pilule → cercle.
 * Cohérence Material 3 + identité "Savane" (douceur organique).
 */
object SectShapes {

    // ═══════════════════════════════════════════════
    // CORE SHAPES
    // ═══════════════════════════════════════════════

    /** Aucun arrondi — rectangles purs (rares) */
    val None = androidx.compose.foundation.shape.RectangleShape

    /** Micro — 4dp (chips, badges, small inputs) */
    val Xxs = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)

    /** Petit — 8dp (boutons, inputs standards, cards compactes) */
    val Xs = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)

    /** Moyen — 12dp (cards standard, dialogs, bottom sheets) */
    val Sm = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)

    /** Standard — 16dp (cards principales, modales, FAB) */
    val Md = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)

    /** Grand — 24dp (hero cards, splash, empty states) */
    val Lg = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)

    /** Très grand — 32dp (containers majeurs) */
    val Xl = androidx.compose.foundation.shape.RoundedCornerShape(32.dp)

    /** Pilule — hauteur/2 (boutons arrondis, chips, avatars) */
    val Pill = androidx.compose.foundation.shape.RoundedCornerShape(50.dp)

    /** Cercle parfait (avatars, FAB, indicateurs) */
    val Circle = androidx.compose.foundation.shape.CircleShape

    // ═══════════════════════════════════════════════
    // SEMANTIC SHAPES — Usage contextuel
    // ═══════════════════════════════════════════════

    /** Carte standard (contenu, liste, dashboard) */
    val Card = Md

    /** Carte compacte (list items, chips étendus) */
    val CardCompact = Sm

    /** Carte hero / mise en avant */
    val CardHero = Lg

    /** Bouton standard */
    val Button = Xs

    /** Bouton pilule (CTA principal, FAB étendu) */
    val ButtonPill = Pill

    /** Input / Champ de saisie */
    val Input = Xs

    /** Dialog / Bottom Sheet / Modal */
    val Modal = Lg

    /** Chip / Badge / Tag */
    val Chip = Pill

    /** Avatar / Photo profil */
    val Avatar = Circle

    /** Image décorative / Illustration */
    val Image = Sm

    /** Onglet / Tab */
    val Tab = Xs

    /** Barre de navigation (bottom/top) */
    val NavBar = None // géré par container

    /** FAB */
    val Fab = Circle

    /** Tooltip / Popover */
    val Tooltip = Sm

    /** Menu / Dropdown */
    val Menu = Sm

    /** Divider / Séparateur */
    val Divider = None

    /** Kente Divider (bande décorative) */
    val KenteDivider = None

    // ═══════════════════════════════════════════════
    // CUSTOM SHAPES — Formes spécialisées
    // ═══════════════════════════════════════════════

    /**
     * Carte avec coin supérieur arrondi seulement (bottom sheets, modales)
     */
    val TopRounded = object : Shape {
        override fun createOutline(
            size: androidx.compose.ui.geometry.Size,
            layoutDirection: androidx.compose.ui.layout.LayoutDirection,
            density: androidx.compose.ui.unit.Density
        ): Outline {
            val radius = 24.dp.toPx(density)
            return Outline.RoundRect(
                RoundRect(
                    left = 0f, top = 0f, right = size.width, bottom = size.height,
                    topLeft = CornerSize(radius, radius),
                    topRight = CornerSize(radius, radius),
                    bottomLeft = CornerSize(0f, 0f),
                    bottomRight = CornerSize(0f, 0f)
                )
            )
        }
    }

    /**
     * Carte avec coin inférieur arrondi seulement (headers expansibles)
     */
    val BottomRounded = object : Shape {
        override fun createOutline(
            size: androidx.compose.ui.geometry.Size,
            layoutDirection: androidx.compose.ui.layout.LayoutDirection,
            density: androidx.compose.ui.unit.Density
        ): Outline {
            val radius = 24.dp.toPx(density)
            return Outline.RoundRect(
                RoundRect(
                    left = 0f, top = 0f, right = size.width, bottom = size.height,
                    topLeft = CornerSize(0f, 0f),
                    topRight = CornerSize(0f, 0f),
                    bottomLeft = CornerSize(radius, radius),
                    bottomRight = CornerSize(radius, radius)
                )
            )
        }
    }

    /**
     * Forme "Galets" — organique, asymétrique (identité Savane)
     * Utilisé pour illustrations décoratives, empty states
     */
    val Pebble = object : Shape {
        override fun createOutline(
            size: androidx.compose.ui.geometry.Size,
            layoutDirection: androidx.compose.ui.layout.LayoutDirection,
            density: androidx.compose.ui.unit.Density
        ): Outline {
            val r1 = (16.dp.toPx(density))
            val r2 = (28.dp.toPx(density))
            val r3 = (20.dp.toPx(density))
            val r4 = (32.dp.toPx(density))
            return Outline.RoundRect(
                RoundRect(
                    left = 0f, top = 0f, right = size.width, bottom = size.height,
                    topLeft = CornerSize(r1, r1),
                    topRight = CornerSize(r2, r2),
                    bottomLeft = CornerSize(r3, r3),
                    bottomRight = CornerSize(r4, r4)
                )
            )
        }
    }
}