package com.sect.mobile.shared.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import com.sect.mobile.shared.presentation.auth.AuthViewModel
import com.sect.mobile.shared.presentation.base.BaseViewModel
import org.koin.core.qualifier.named
import org.koin.core.scope.Scope

/**
 * SECT Navigation — Routes type-safe (Shared KMP)
 *
 * Inspiré du routing Next.js (frontend/web).
 * Parité Android/iOS garantie par NavigationPolicy.
 *
 * Structure :
 * - Auth : splash, login, web_redirect, password_reset
 * - Primary (Bottom Nav) : dashboard, travail, examprep/home, resultats, messagerie, corrections
 * - Secondary (Stack) : epreuves/{id}, passation/{id}, messagerie/{id}, corrections/{id}, profile, settings
 * - ExamPrep (Nested) : documents, reader, review, practice, progress, qa, flashcards, audio, planning, help
 * - Immersive : passation/*
 */

// ═══════════════════════════════════════════════════════════════
// ROUTE CONSTANTS
// ═══════════════════════════════════════════════════════════════

object Routes {
    // Auth
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val WEB_REDIRECT = "web_redirect"
    const val PASSWORD_RESET_REQUEST = "password_reset_request"
    const val PASSWORD_RESET_CONFIRM = "password_reset_confirm"
    const val BIOMETRIC_SETUP = "biometric_setup"

    // Primary (Bottom Nav) — 4/5 tabs selon rôle
    const val DASHBOARD = "dashboard"
    const val TRAVAIL = "travail"           // Épreuves + Devoirs (conteneur tabs)
    const val MESSAGERIE = "messagerie"
    const val PROFILE = "profile"           // Secondaire (via avatar)

    // Role-specific primary
    const val EXAM_PREP_HOME = "examprep/home"  // Étudiant uniquement
    const val RESULTATS = "resultats"           // Étudiant uniquement
    const val CORRECTIONS = "corrections"       // Enseignant uniquement

    // Secondary (Stack, bottom bar masquée)
    const val EPREUVE_DETAIL = "epreuves/{epreuveId}"
    const val PASSATION = "passation/{epreuveId}"
    const val RESULTS = "results/{epreuveId}"
    const val CONVERSATION = "messagerie/{conversationId}"
    const val CORRECTION_DETAIL = "corrections/{sessionId}"
    const val DEVOIR_DETAIL = "devoirs/{devoirId}"
    const val RESULTAT_DETAIL = "resultats/{epreuveId}"

    // Creation (Enseignant)
    const val EPREUVE_CREATE = "epreuves/create"
    const val DEVOIR_CREATE = "devoirs/create"

    // ExamPrep (Nested sous examprep/home)
    const val EXAM_PREP_DOCUMENTS = "examprep/documents"
    const val EXAM_PREP_READER = "examprep/reader/{documentId}"
    const val EXAM_PREP_REVIEW = "examprep/review"
    const val EXAM_PREP_PRACTICE = "examprep/practice"
    const val EXAM_PREP_PROGRESS = "examprep/progress"
    const val EXAM_PREP_QA = "examprep/qa"
    const val EXAM_PREP_FLASHCARDS = "examprep/flashcards"
    const val EXAM_PREP_AUDIO = "examprep/audio/{documentId}"
    const val EXAM_PREP_PLANNING = "examprep/planning"
    const val EXAM_PREP_HELP = "examprep/help"

    // Settings
    const val SETTINGS = "settings"
    const val SETTINGS_NOTIFICATIONS = "settings/notifications"
    const val SETTINGS_SECURITY = "settings/security"
    const val SETTINGS_SUBSCRIPTION = "settings/subscription"
    const val SETTINGS_ACCOUNT = "settings/account"
}

// ═══════════════════════════════════════════════════════════════
// TYPE-SAFE ROUTES (Sealed Class)
// ═══════════════════════════════════════════════════════════════

sealed class ScreenRoute(val route: String) {
    // Auth
    object Splash : ScreenRoute(Routes.SPLASH)
    object Login : ScreenRoute(Routes.LOGIN)
    object WebRedirect : ScreenRoute(Routes.WEB_REDIRECT)
    object PasswordResetRequest : ScreenRoute(Routes.PASSWORD_RESET_REQUEST)
    object PasswordResetConfirm : ScreenRoute(Routes.PASSWORD_RESET_CONFIRM)
    object BiometricSetup : ScreenRoute(Routes.BIOMETRIC_SETUP)

    // Primary
    object Dashboard : ScreenRoute(Routes.DASHBOARD)
    object Travail : ScreenRoute(Routes.TRAVAIL)
    object Messagerie : ScreenRoute(Routes.MESSAGERIE)
    object Profile : ScreenRoute(Routes.PROFILE)
    object ExamPrepHome : ScreenRoute(Routes.EXAM_PREP_HOME)
    object Resultats : ScreenRoute(Routes.RESULTATS)
    object Corrections : ScreenRoute(Routes.CORRECTIONS)

    // Secondary with args
    data class EpreuveDetail(val epreuveId: String) : ScreenRoute("epreuves/$epreuveId")
    data class Passation(val epreuveId: String) : ScreenRoute("passation/$epreuveId")
    data class Results(val epreuveId: String) : ScreenRoute("results/$epreuveId")
    data class Conversation(val conversationId: String) : ScreenRoute("messagerie/$conversationId")
    data class CorrectionDetail(val sessionId: String) : ScreenRoute("corrections/$sessionId")
    data class DevoirDetail(val devoirId: String) : ScreenRoute("devoirs/$devoirId")
    data class ResultatDetail(val epreuveId: String) : ScreenRoute("resultats/$epreuveId")

    // Creation
    object EpreuveCreate : ScreenRoute(Routes.EPREUVE_CREATE)
    object DevoirCreate : ScreenRoute(Routes.DEVOIR_CREATE)

    // ExamPrep nested
    object ExamPrepDocuments : ScreenRoute(Routes.EXAM_PREP_DOCUMENTS)
    data class ExamPrepReader(val documentId: String) : ScreenRoute("examprep/reader/$documentId")
    object ExamPrepReview : ScreenRoute(Routes.EXAM_PREP_REVIEW)
    object ExamPrepPractice : ScreenRoute(Routes.EXAM_PREP_PRACTICE)
    object ExamPrepProgress : ScreenRoute(Routes.EXAM_PREP_PROGRESS)
    object ExamPrepQA : ScreenRoute(Routes.EXAM_PREP_QA)
    object ExamPrepFlashcards : ScreenRoute(Routes.EXAM_PREP_FLASHCARDS)
    data class ExamPrepAudio(val documentId: String) : ScreenRoute("examprep/audio/$documentId")
    object ExamPrepPlanning : ScreenRoute(Routes.EXAM_PREP_PLANNING)
    object ExamPrepHelp : ScreenRoute(Routes.EXAM_PREP_HELP)

    // Settings
    object Settings : ScreenRoute(Routes.SETTINGS)
    object SettingsNotifications : ScreenRoute(Routes.SETTINGS_NOTIFICATIONS)
    object SettingsSecurity : ScreenRoute(Routes.SETTINGS_SECURITY)
    object SettingsSubscription : ScreenRoute(Routes.SETTINGS_SUBSCRIPTION)
    object SettingsAccount : ScreenRoute(Routes.SETTINGS_ACCOUNT)

    companion object {
        /** Parse string route → ScreenRoute (pour deep links) */
        fun fromRoute(route: String): ScreenRoute? {
            return when {
                route == Routes.SPLASH -> Splash
                route == Routes.LOGIN -> Login
                route == Routes.WEB_REDIRECT -> WebRedirect
                route == Routes.PASSWORD_RESET_REQUEST -> PasswordResetRequest
                route == Routes.PASSWORD_RESET_CONFIRM -> PasswordResetConfirm
                route == Routes.BIOMETRIC_SETUP -> BiometricSetup
                route == Routes.DASHBOARD -> Dashboard
                route == Routes.TRAVAIL -> Travail
                route == Routes.MESSAGERIE -> Messagerie
                route == Routes.PROFILE -> Profile
                route == Routes.EXAM_PREP_HOME -> ExamPrepHome
                route == Routes.RESULTATS -> Resultats
                route == Routes.CORRECTIONS -> Corrections
                route.startsWith("epreuves/") && route != Routes.EPREUVE_CREATE -> {
                    val id = route.removePrefix("epreuves/")
                    EpreuveDetail(id)
                }
                route.startsWith("passation/") -> {
                    val id = route.removePrefix("passation/")
                    Passation(id)
                }
                route.startsWith("results/") -> {
                    val id = route.removePrefix("results/")
                    Results(id)
                }
                route.startsWith("corrections/") && route != Routes.CORRECTIONS -> {
                    val id = route.removePrefix("corrections/")
                    CorrectionDetail(id)
                }
                route.startsWith("devoirs/") && route != Routes.DEVOIR_CREATE -> {
                    val id = route.removePrefix("devoirs/")
                    DevoirDetail(id)
                }
                route.startsWith("resultats/") && route != Routes.RESULTATS -> {
                    val id = route.removePrefix("resultats/")
                    ResultatDetail(id)
                }
                route.startsWith("messagerie/") && route != Routes.MESSAGERIE -> {
                    val id = route.removePrefix("messagerie/")
                    Conversation(id)
                }
                route == Routes.EPREUVE_CREATE -> EpreuveCreate
                route == Routes.DEVOIR_CREATE -> DevoirCreate
                route == Routes.EXAM_PREP_DOCUMENTS -> ExamPrepDocuments
                route.startsWith("examprep/reader/") -> {
                    val id = route.removePrefix("examprep/reader/")
                    ExamPrepReader(id)
                }
                route == Routes.EXAM_PREP_REVIEW -> ExamPrepReview
                route == Routes.EXAM_PREP_PRACTICE -> ExamPrepPractice
                route == Routes.EXAM_PREP_PROGRESS -> ExamPrepProgress
                route == Routes.EXAM_PREP_QA -> ExamPrepQA
                route == Routes.EXAM_PREP_FLASHCARDS -> ExamPrepFlashcards
                route.startsWith("examprep/audio/") -> {
                    val id = route.removePrefix("examprep/audio/")
                    ExamPrepAudio(id)
                }
                route == Routes.EXAM_PREP_PLANNING -> ExamPrepPlanning
                route == Routes.EXAM_PREP_HELP -> ExamPrepHelp
                route == Routes.SETTINGS -> Settings
                route == Routes.SETTINGS_NOTIFICATIONS -> SettingsNotifications
                route == Routes.SETTINGS_SECURITY -> SettingsSecurity
                route == Routes.SETTINGS_SUBSCRIPTION -> SettingsSubscription
                route == Routes.SETTINGS_ACCOUNT -> SettingsAccount
                else -> null
            }
        }

        /** Convert ScreenRoute → string pour navigation */
        fun toRoute(screenRoute: ScreenRoute): String = screenRoute.route
    }
}

// ═══════════════════════════════════════════════════════════════
// NAVIGATION HELPERS
// ═══════════════════════════════════════════════════════════════

@Composable
fun navigateTo(navController: NavHostController, route: ScreenRoute) {
    navController.navigate(route.route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun navigateTo(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun popBackStack(navController: NavHostController, inclusive: Boolean = false) {
    navController.popBackStack(inclusive)
}

@Composable
fun popUpTo(navController: NavHostController, route: String, inclusive: Boolean = false) {
    navController.popBackStack(route, inclusive)
}

// ═══════════════════════════════════════════════════════════════
// DEEP LINK PARSING
// ═══════════════════════════════════════════════════════════════

data class DeepLink(
    val route: ScreenRoute,
    val queryParams: Map<String, String> = emptyMap(),
)

object DeepLinkParser {
    /** Parse URI → DeepLink (ex: sect://epreuves/abc123?tab=questions) */
    fun parse(uri: String): DeepLink? {
        val cleanUri = uri.removePrefix("sect://").removePrefix("https://sect-app.vercel.app/")
        val parts = cleanUri.split("?")
        val path = parts[0]
        val queryParams = if (parts.size > 1) {
            parts[1].split("&").associate { it.split("=").let { (k, v) -> k to v } }
        } else emptyMap()

        val route = ScreenRoute.fromRoute(path)
        return route?.let { DeepLink(it, queryParams) }
    }
}