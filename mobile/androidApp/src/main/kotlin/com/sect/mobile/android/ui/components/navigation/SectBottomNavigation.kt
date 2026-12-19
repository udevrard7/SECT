package com.sect.mobile.android.ui.components.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.BottomNavigation
import androidx.compose.material3.BottomNavigationItem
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
 * SECT Bottom Navigation — Barre de navigation inférieure adaptative
 *
 * - 4 onglets par rôle (Étudiant/Enseignant)
 * - Badges dynamiques (non-lus, corrections en attente)
 * - Animation fluide (slide + scale)
 * - Compact sur mobile, Rail sur tablette/desktop
 * - Kente divider décoratif en haut
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectBottomNavigation(
    items: List<NavItem>,
    selectedRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    showLabels: Boolean = true,
    compact: Boolean = false,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val motion = sectMotion()

    val navBarHeight = if (compact) spacing.BottomNavHeightCompact else spacing.BottomNavHeight
    val iconSize = if (compact) spacing.IconMd else spacing.IconLg
    val labelSize = if (compact) SectTypography.LabelSmall else SectTypography.Tab

    BottomNavigation(
        modifier = modifier
            .fillMaxWidth()
            .height(navBarHeight),
        backgroundColor = palette.Surface,
        tonalElevation = sectShadows().NavBar.blurRadius.value.toFloat(),
        contentColor = palette.OnSurface,
    ) {
        // Kente divider decoratif
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(spacing.KenteDividerThickness)
                .background(
                    brush = androidx.compose.ui.graphics.Brush.horizontalGradient(
                        colors = listOf(
                            palette.KentePrimary,
                            palette.KenteSecondary,
                            palette.KenteTertiary,
                            palette.KenteQuaternary,
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.GapSm, vertical = spacing.GapXxs),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = item.route == selectedRoute
                val badgeCount = item.badgeCount

                val itemModifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxHeight()
                    .let { if (!compact) it.padding(horizontal = spacing.GapXxs) else it }

                Box(modifier = itemModifier, contentAlignment = Alignment.Center) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .wrapContentSize(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        // Icon avec animation
                        Box(
                            modifier = Modifier
                                .size(iconSize)
                                .graphicsLayer {
                                    scaleX = if (isSelected) 1.15f else 1f
                                    scaleY = if (isSelected) 1.15f else 1f
                                }
                                .animateGraphicsLayer(
                                    animationSpec = motion.NavTab,
                                    scaleX = if (isSelected) 1.15f else 1f,
                                    scaleY = if (isSelected) 1.15f else 1f,
                                )
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = if (isSelected) palette.Primary else palette.OnSurfaceVariant,
                            )
                        }

                        // Badge count
                        if (badgeCount > 0) {
                            Box(
                                modifier = Modifier
                                    .padding(top = -spacing.GapXxs, start = spacing.IconMd / 2)
                            ) {
                                androidx.compose.material3.Badge(
                                    badgeContent = {
                                        Text(
                                            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                                            style = SectTypography.LabelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = palette.OnError,
                                        )
                                    },
                                    colors = androidx.compose.material3.BadgeDefaults.badgeColors(
                                        containerColor = palette.Error,
                                    ),
                                    shape = shapes.Circle,
                                ) {}
                            }
                        }

                        // Label
                        if (showLabels && !compact) {
                            androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(spacing.GapXxxs))
                            Text(
                                text = item.label,
                                style = labelSize,
                                color = if (isSelected) palette.Primary else palette.OnSurfaceVariant,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.TextOverflow.Ellipsis,
                            )
                        }
                    }
                }.clickable { onNavigate(item.route) }
            }
        }
    }
}

/**
 * Navigation Rail (tablette/desktop) — version latérale
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectNavigationRail(
    items: List<NavItem>,
    selectedRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = true,
) {
    val palette = sectColors()
    val spacing = sectSpacing()

    androidx.compose.material3.NavigationRail(
        modifier = modifier
            .fillMaxHeight()
            .width(if (expanded) 240.dp else 72.dp),
        backgroundColor = palette.Surface,
        containerColor = palette.Surface,
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(spacing.GapXs)
        ) {
            // Logo/Brand
            if (expanded) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .padding(spacing.ScreenPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text("SECT", style = SectTypography.HeadlineSmall.copy(fontWeight = FontWeight.Bold), color = palette.Primary)
                }
                androidx.compose.foundation.layout.Divider(color = palette.OutlineVariant)
            }

            items.forEach { item ->
                val isSelected = item.route == selectedRoute

                androidx.compose.material3.NavigationRailItem(
                    selected = isSelected,
                    onClick = { onNavigate(item.route) },
                    modifier = Modifier.fillMaxWidth(),
                    icon = { Icon(item.icon, contentDescription = null) },
                    label = { if (expanded) Text(item.label, style = SectTypography.LabelMedium) else null },
                    alwaysShowLabel = expanded,
                    selectedIcon = { Icon(item.icon, contentDescription = null) },
                    colors = androidx.compose.material3.NavigationRailDefaults.itemColors(
                        selectedIconColor = palette.Primary,
                        unselectedIconColor = palette.OnSurfaceVariant,
                        selectedLabelColor = palette.Primary,
                        unselectedLabelColor = palette.OnSurfaceVariant,
                        selectedContainerColor = palette.PrimaryContainer,
                        unselectedContainerColor = Color.Transparent,
                    ),
                )
            }
        }
    }
}

/**
 * Navigation adaptative — BottomBar (mobile) ou Rail (tablette+)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectAdaptiveNavigation(
    items: List<NavItem>,
    selectedRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    showBottomBar: Boolean = true,
) {
    val isTablet = androidx.compose.material3.LocalWindowSizeClass.current.windowWidthSizeClass != androidx.compose.material3.WindowWidthSizeClass.Compact

    if (isTablet && !showBottomBar) {
        // Tablette/Desktop : Navigation Rail à gauche
        androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxSize()) {
            SectNavigationRail(
                items = items,
                selectedRoute = selectedRoute,
                onNavigate = onNavigate,
                modifier = Modifier.fillMaxHeight(),
                expanded = true,
            )
            androidx.compose.foundation.layout.Divider(
                color = sectColors().OutlineVariant,
                modifier = Modifier.fillMaxHeight()
            )
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                // Contenu principal
            }
        }
    } else {
        // Mobile : Bottom Navigation
        androidx.compose.foundation.layout.Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                // Contenu principal
            }
            if (showBottomBar) {
                SectBottomNavigation(
                    items = items,
                    selectedRoute = selectedRoute,
                    onNavigate = onNavigate,
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// DATA MODELS
// ═══════════════════════════════════════════════════════════════

data class NavItem(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val badgeCount: Int = 0,
    val role: String? = null, // "STUDENT" | "TEACHER" | null (both)
)

// ═══════════════════════════════════════════════════════════════
// ROLE-BASED NAV ITEMS FACTORY
// ═══════════════════════════════════════════════════════════════

object SectNavItems {
    import androidx.compose.material.icons.filled.*

    /** Étudiant : Accueil · Travail · Prépa · Résultats · Messages (5) */
    val studentItems = listOf(
        NavItem("dashboard", "Accueil", Icons.Default.Home),
        NavItem("travail", "Travail", Icons.Default.WorkOutline),
        NavItem("examprep/home", "Prépa", Icons.Default.School),
        NavItem("resultats", "Résultats", Icons.Default.Assessment),
        NavItem("messagerie", "Messages", Icons.Default.Chat, badgeCount = 0),
    )

    /** Enseignant : Accueil · Travail · Corrections · Messages (4) */
    val teacherItems = listOf(
        NavItem("dashboard", "Accueil", Icons.Default.Home),
        NavItem("travail", "Travail", Icons.Default.WorkOutline),
        NavItem("corrections", "Corrections", Icons.Default.AssignmentTurnedIn, badgeCount = 0),
        NavItem("messagerie", "Messages", Icons.Default.Chat, badgeCount = 0),
    )

    fun forRole(isTeacher: Boolean): List<NavItem> = if (isTeacher) teacherItems else studentItems
}