package com.sect.mobile.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sect.mobile.android.navigation.NavigationKt
import com.sect.mobile.android.navigation.Routes
import com.sect.mobile.android.navigation.ScreenRoute
import com.sect.mobile.android.ui.screens.auth.*
import com.sect.mobile.android.ui.screens.dashboard.DashboardScreen
import com.sect.mobile.android.ui.screens.examprep.ExamPrepConsolidatedScreen
import com.sect.mobile.android.ui.screens.messagerie.MessagerieScreen
import com.sect.mobile.android.ui.screens.messagerie.ConversationScreen
import com.sect.mobile.android.ui.screens.corrections.CorrectionDetailScreen
import com.sect.mobile.android.ui.screens.passation.PassationScreen
import com.sect.mobile.android.ui.screens.profile.ProfileScreen
import com.sect.mobile.android.ui.screens.profile.SecurityScreen
import com.sect.mobile.android.ui.screens.profile.NotificationSettingsScreen
import com.sect.mobile.android.ui.screens.profile.SubscriptionScreen
import com.sect.mobile.android.ui.screens.profile.InvoicesScreen
import com.sect.mobile.android.ui.screens.profile.AppearanceSettingsScreen
import com.sect.mobile.android.ui.screens.resultats.ResultatsScreen
import com.sect.mobile.android.ui.screens.travail.TravailScreen
import com.sect.mobile.android.ui.viewmodel.AuthViewModel
import com.sect.mobile.shared.designsystem.SectTheme
import com.sect.mobile.shared.designsystem.tokens.SectColors
import com.sect.mobile.shared.navigation.MobileRole
import com.sect.mobile.shared.navigation.NavigationPolicy
import kotlinx.coroutines.flow.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

/**
 * SECT MainActivity — Point d'entrée Android
 *
 * - Navigation type-safe (ScreenRoute sealed class)
 * - Deep link handling (sect://, https://sect-app.vercel.app/)
 * - Auth state driven navigation
 * - Role-based bottom navigation (Étudiant vs Enseignant)
 * - Design System "Savane" thème
 */
class MainActivity : ComponentActivity() {

    private val authViewModel: AuthViewModel by viewModels()

    // Deep link en attente (reçu avant auth)
    private var pendingDeepLink: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent {
            SectTheme {
                Surface(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    color = SectColors.Light.Background,
                ) {
                    val navController = rememberNavController()
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = navBackStackEntry?.destination?.route

                    // Auth state → navigation
                    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
                    val currentUser by authViewModel.currentUser.collectAsStateWithLifecycle()

                    val isTeacher = currentUser?.role == "ENSEIGNANT"
                    val mobileRole = if (isTeacher) MobileRole.ENSEIGNANT else MobileRole.ETUDIANT

                    // Deep link handling
                    if (pendingDeepLink != null && authState is AuthState.Authenticated) {
                        val deepLink = pendingDeepLink!!
                        pendingDeepLink = null
                        NavigationKt.navigateTo(navController, deepLink)
                    }

                    // Navigation Policy (shared KMP)
                    val showBottomBar = NavigationPolicy.shouldShowBottomBar(currentRoute, mobileRole)

                    NavigationKt.SECTNavigation(
                        navController = navController,
                        startDestination = when (authState) {
                            is AuthState.Authenticated -> Routes.DASHBOARD
                            is AuthState.RedirectToWeb -> Routes.WEB_REDIRECT
                            else -> Routes.SPLASH
                        },
                        showBottomBar = showBottomBar,
                        mobileRole = mobileRole,
                        onNavigate = { route -> NavigationKt.navigateTo(navController, route) },
                    ) {
                        NavHost(navController, startDestination = Routes.SPLASH) {
                            // Auth screens
                            composable(Routes.SPLASH) {
                                SplashScreen(
                                    authState = authState,
                                    onNavigateToLogin = { navController.navigate(Routes.LOGIN) },
                                    onNavigateToDashboard = { navController.navigate(Routes.DASHBOARD) },
                                    onNavigateToWebRedirect = { navController.navigate(Routes.WEB_REDIRECT) },
                                )
                            }

                            composable(Routes.LOGIN) {
                                LoginScreen(
                                    viewModel = authViewModel,
                                    onLoginSuccess = {
                                        navController.navigate(Routes.DASHBOARD) {
                                            popUpTo(Routes.SPLASH) { inclusive = true }
                                        }
                                    },
                                )
                            }

                            composable(Routes.WEB_REDIRECT) {
                                val state = authState as? AuthState.RedirectToWeb
                                WebRedirectScreen(
                                    userName = state?.userName ?: "",
                                    role = state?.role ?: "",
                                    onBackToLogin = {
                                        authViewModel.logout()
                                        navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
                                    }
                                )
                            }

                            composable(Routes.PASSWORD_RESET_REQUEST) {
                                PasswordResetRequestScreen(
                                    viewModel = authViewModel,
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            composable(Routes.PASSWORD_RESET_CONFIRM) {
                                val token = navController.currentBackStackEntry?.arguments?.getString("token") ?: ""
                                PasswordResetConfirmScreen(
                                    token = token,
                                    viewModel = authViewModel,
                                    onSuccess = { navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } } },
                                )
                            }

                            composable(Routes.BIOMETRIC_SETUP) {
                                BiometricSetupScreen(
                                    viewModel = authViewModel,
                                    onComplete = { navController.popBackStack() },
                                )
                            }

                            // Primary tabs
                            composable(Routes.DASHBOARD) {
                                DashboardScreen(
                                    viewModel = koinViewModel(),
                                    onNavigateToEpreuves = { navController.navigate(Routes.TRAVAIL) },
                                    onNavigateToMessagerie = { navController.navigate(Routes.MESSAGERIE) },
                                    onNavigateToProfile = { navController.navigate(Routes.PROFILE) },
                                    onLogout = {
                                        authViewModel.logout()
                                        navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
                                    },
                                )
                            }

                            composable(Routes.TRAVAIL) {
                                TravailScreen(
                                    isEnseignant = isTeacher,
                                    onNavigateToEpreuveDetail = { id -> navController.navigate("epreuves/$id") },
                                    onNavigateToDevoirDetail = { id -> navController.navigate("devoirs/$id") },
                                    onCreateEpreuve = { navController.navigate(Routes.EPREUVE_CREATE) },
                                    onCreateDevoir = { navController.navigate(Routes.DEVOIR_CREATE) }
                                )
                            }

                            composable(Routes.MESSAGERIE) {
                                MessagerieScreen(
                                    viewModel = koinViewModel(),
                                    onConversationClick = { id -> navController.navigate("messagerie/$id") },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(Routes.PROFILE) {
                                ProfileScreen(
                                    viewModel = koinViewModel(),
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            // Profile sub-screens
                            composable(Routes.SETTINGS_SECURITY) {
                                SecurityScreen(
                                    viewModel = koinViewModel(),
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(Routes.SETTINGS_NOTIFICATIONS) {
                                NotificationSettingsScreen(
                                    viewModel = koinViewModel(),
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(Routes.SETTINGS_SUBSCRIPTION) {
                                SubscriptionScreen(
                                    viewModel = koinViewModel(),
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(Routes.SETTINGS_INVOICES) {
                                InvoicesScreen(
                                    viewModel = koinViewModel(),
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(Routes.SETTINGS_APPEARANCE) {
                                AppearanceSettingsScreen(
                                    viewModel = koinViewModel(),
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(Routes.SETTINGS_ACCOUNT) {
                                AccountSettingsScreen(
                                    viewModel = koinViewModel(),
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            // Étudiant only
                            composable(Routes.RESULTATS) {
                                ResultatsScreen(
                                    viewModel = koinViewModel(),
                                    onBackClick = { navController.popBackStack() },
                                    onResultClick = { epreuveId -> navController.navigate("resultats/$epreuveId") },
                                )
                            }

                            composable(Routes.EXAM_PREP_HOME) {
                                ExamPrepConsolidatedScreen(
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            // Enseignant only
                            composable(Routes.CORRECTIONS) {
                                CorrectionsScreen(
                                    viewModel = koinViewModel(),
                                    onBackClick = { navController.popBackStack() },
                                    onSessionClick = { session ->
                                        koinViewModel<CorrectionsViewModel>().selectSession(session)
                                        navController.navigate("corrections/${session.id}")
                                    },
                                )
                            }

                            // Secondary routes
                            composable("epreuves/{epreuveId}") { backStackEntry ->
                                val epreuveId = backStackEntry.arguments?.getString("epreuveId") ?: ""
                                EpreuveDetailScreen(
                                    epreuveId = epreuveId,
                                    viewModel = koinViewModel(),
                                    onStartPassation = { navController.navigate("passation/$epreuveId") },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable("passation/{epreuveId}") { backStackEntry ->
                                val epreuveId = backStackEntry.arguments?.getString("epreuveId") ?: ""
                                PassationScreen(
                                    epreuveId = epreuveId,
                                    viewModel = koinViewModel(),
                                    onFinish = { navController.navigate("results/$epreuveId") },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable("results/{epreuveId}") { backStackEntry ->
                                val epreuveId = backStackEntry.arguments?.getString("epreuveId") ?: ""
                                ResultatsScreen(
                                    epreuveId = epreuveId,
                                    viewModel = koinViewModel(),
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable("corrections/{sessionId}") { backStackEntry ->
                                val sessionId = backStackEntry.arguments?.getString("sessionId") ?: ""
                                CorrectionDetailScreen(
                                    sessionId = sessionId,
                                    viewModel = koinViewModel(),
                                    onBackClick = { navController.popBackStack() },
                                    onReturned = { navController.popBackStack() }
                                )
                            }

                            composable("messagerie/{conversationId}") { backStackEntry ->
                                val conversationId = backStackEntry.arguments?.getString("conversationId") ?: ""
                                ConversationScreen(
                                    conversationId = conversationId,
                                    viewModel = koinViewModel(),
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable("corrections/{sessionId}") { backStackEntry ->
                                val sessionId = backStackEntry.arguments?.getString("sessionId") ?: ""
                                CorrectionDetailScreen(
                                    sessionId = sessionId,
                                    viewModel = koinViewModel(),
                                    onBackClick = { navController.popBackStack() },
                                    onReturned = { navController.popBackStack() },
                                )
                            }

                            composable("devoirs/{devoirId}") { backStackEntry ->
                                val devoirId = backStackEntry.arguments?.getString("devoirId") ?: ""
                                DevoirDetailScreen(
                                    devoirId = devoirId,
                                    onBack = { navController.popBackStack() },
                                    isEnseignant = isTeacher
                                )
                            }

                            composable("resultats/{epreuveId}") { backStackEntry ->
                                val epreuveId = backStackEntry.arguments?.getString("epreuveId") ?: ""
                                ResultatDetailScreen(
                                    epreuveId = epreuveId,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            // Creation
                            composable(Routes.EPREUVE_CREATE) {
                                EpreuveFormScreen(
                                    enseignantId = currentUser?.id ?: "",
                                    onSuccess = { navController.popBackStack() },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(Routes.DEVOIR_CREATE) {
                                DevoirFormScreen(
                                    onSuccess = { navController.popBackStack() },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            // Settings
                            composable(Routes.SETTINGS) {
                                SettingsScreen(
                                    viewModel = koinViewModel(),
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val uri = intent?.dataString
        if (uri != null && (uri.startsWith("sect://") || uri.startsWith("https://sect-app.vercel.app/"))) {
            pendingDeepLink = uri
        }
    }

    companion object {
        fun peekPendingDeepLink(): String? = (androidx.lifecycle.LifecycleOwner.get() as? MainActivity)?.pendingDeepLink
        fun consumePendingDeepLink() {
            (androidx.lifecycle.LifecycleOwner.get() as? MainActivity)?.let { it.pendingDeepLink = null }
        }
    }
}