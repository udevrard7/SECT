package com.sect.mobile.android.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.weight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.BottomNavigation
import androidx.compose.material3.BottomNavigationItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sect.mobile.android.ui.components.BadgeManager
import com.sect.mobile.android.ui.components.KenteDivider
import com.sect.mobile.android.ui.components.navigation.SectAdaptiveNavigation
import com.sect.mobile.android.ui.components.navigation.SectBottomNavigation
import com.sect.mobile.android.ui.components.navigation.SectNavigationRail
import com.sect.mobile.shared.designsystem.sectColors
import com.sect.mobile.shared.designsystem.sectMotion
import com.sect.mobile.shared.designsystem.sectSpacing
import com.sect.mobile.shared.navigation.MobileRole
import com.sect.mobile.shared.navigation.NavigationPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.koin.androidx.compose.koinViewModel

/**
 * SECT Navigation — Composants navigation Android (Compose)
 *
 * - SECTNavigation : Host principal avec BottomBar/Rail adaptatif
 * - SECTBottomNavigation : Barre inférieure (mobile)
 * - SECTNavigationRail : Rail latéral (tablette/desktop)
 * - SECTAdaptiveNavigation : Switch automatique selon taille écran
 */

// ═══════════════════════════════════════════════════════════════
// MAIN NAVIGATION HOST
// ═══════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SECTNavigation(
    navController: androidx.navigation.NavHostController,
    startDestination: String,
    showBottomBar: Boolean,
    mobileRole: MobileRole,
    onNavigate: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    val palette = sectColors()
    val spacing = sectSpacing()
    val motion = sectMotion()

    // Items selon rôle
    val navItems = remember { getNavItemsForRole(mobileRole) }
    val navItemsWithBadges = navItems.map { item ->
        item.copy(badgeCount = when (item.route) {
            Routes.MESSAGERIE -> BadgeManager.unreadMessages.value
            Routes.CORRECTIONS -> BadgeManager.pendingCorrections.value
            else -> 0
        })
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Contenu principal
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Top
        ) {
            // Top App Bar (toujours visible sauf immersif)
            TopAppBar(
                modifier = Modifier.fillMaxWidth(),
                title = { /* Titre géré par chaque écran */ },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.Surface,
                    titleContentColor = palette.OnSurface,
                ),
            )

            // Contenu navigation
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                content()
            }
        }

        // Bottom Navigation (mobile) ou Navigation Rail (tablette)
        if (showBottomBar) {
            // Vérifier si tablette/desktop pour Rail
            val isTablet = androidx.compose.material3.LocalWindowSizeClass.current.windowWidthSizeClass != androidx.compose.material3.WindowWidthSizeClass.Compact

            if (isTablet) {
                // Navigation Rail à gauche
                SectNavigationRail(
                    items = navItemsWithBadges,
                    selectedRoute = navController.currentBackStackEntry?.destination?.route ?: "",
                    onNavigate = onNavigate,
                    modifier = Modifier.fillMaxHeight(),
                    expanded = true,
                )
            } else {
                // Bottom Navigation
                SectBottomNavigation(
                    items = navItemsWithBadges,
                    selectedRoute = navController.currentBackStackEntry?.destination?.route ?: "",
                    onNavigate = onNavigate,
                )
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
// NAV ITEMS FACTORY
// ═══════════════════════════════════════════════════════════════

import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material.icons.filled.AssignmentTurnedIn

fun getNavItemsForRole(role: MobileRole): List<NavItem> = when (role) {
    MobileRole.ETUDIANT -> listOf(
        NavItem(Routes.DASHBOARD, "Accueil", Dashboard, badgeCount = 0),
        NavItem(Routes.TRAVAIL, "Travail", WorkOutline, badgeCount = 0),
        NavItem(Routes.EXAM_PREP_HOME, "Prépa", School, badgeCount = 0),
        NavItem(Routes.RESULTATS, "Résultats", Assessment, badgeCount = 0),
        NavItem(Routes.MESSAGERIE, "Messages", Chat, badgeCount = 0),
    )
    MobileRole.ENSEIGNANT -> listOf(
        NavItem(Routes.DASHBOARD, "Accueil", Dashboard, badgeCount = 0),
        NavItem(Routes.TRAVAIL, "Travail", WorkOutline, badgeCount = 0),
        NavItem(Routes.CORRECTIONS, "Corrections", AssignmentTurnedIn, badgeCount = 0),
        NavItem(Routes.MESSAGERIE, "Messages", Chat, badgeCount = 0),
    )
}

// ═══════════════════════════════════════════════════════════════
// ADAPTIVE NAVIGATION (Mobile ↔ Tablette)
// ═══════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SectAdaptiveNavigation(
    showNav: Boolean,
    items: List<NavItem>,
    currentRoute: String,
    onNavigate: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    val isTablet = androidx.compose.material3.LocalWindowSizeClass.current.windowWidthSizeClass != androidx.compose.material3.WindowWidthSizeClass.Compact

    if (isTablet && !showNav) {
        // Tablette sans bottom bar : Rail seulement
        Row(modifier = Modifier.fillMaxSize()) {
            SectNavigationRail(
                items = items,
                selectedRoute = currentRoute,
                onNavigate = onNavigate,
                modifier = Modifier.fillMaxHeight(),
                expanded = true,
            )
            androidx.compose.foundation.layout.Divider(
                color = sectColors().OutlineVariant,
                modifier = Modifier.fillMaxHeight()
            )
            Box(modifier = Modifier.weight(1f).fillMaxSize(), content = content)
        }
    } else {
        // Mobile ou tablette avec bottom bar
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxSize(), content = content)
            if (showNav) {
                if (isTablet) {
                    // Tablette avec bottom bar : les deux (optionnel)
                    SectBottomNavigation(
                        items = items,
                        selectedRoute = currentRoute,
                        onNavigate = onNavigate,
                    )
                } else {
                    // Mobile : bottom bar seulement
                    SectBottomNavigation(
                        items = items,
                        selectedRoute = currentRoute,
                        onNavigate = onNavigate,
                    )
                }
            }
        }
    }
}