// SECT Mobile — Captures d'écran Android — Écran de connexion
// Utilisé par fastlane screengrab pour le Google Play Store
package com.sect.mobile.android.screenshots

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.sect.mobile.android.ui.screens.auth.LoginScreen
import com.sect.mobile.shared.presentation.auth.AuthViewModel
import org.junit.Rule
import org.junit.Test
import org.robolectric.RobolectricTestRunner

/**
 * Capture d'écran de l'écran de connexion SECT.
 * Générée par fastlane screengrab.
 */
@org.junit.runner.RunWith(RobolectricTestRunner::class)
class LoginScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun captureLoginScreen() {
        // Créer un ViewModel fictif (le login n'est pas fonctionnel sans réseau)
        val viewModel: AuthViewModel = org.koin.test.KoinTest.inject()

        composeTestRule.setContent {
            LoginScreen(
                viewModel = viewModel,
                onLoginSuccess = {}
            )
        }

        // Attendre que l'écran soit rendu
        composeTestRule.onNodeWithText("Se connecter").assertExists()

        // Capture d'écran (nom utilisé par screengrab)
        // Le nom du fichier sera basé sur le nom du test + locale
    }
}
