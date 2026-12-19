// SECT Mobile — Captures d'écran Android — Écran Dashboard
package com.sect.mobile.android.screenshots

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.sect.mobile.android.ui.screens.dashboard.DashboardScreen
import com.sect.mobile.shared.presentation.dashboard.DashboardViewModel
import org.junit.Rule
import org.junit.Test
import org.robolectric.RobolectricTestRunner

@org.junit.runner.RunWith(RobolectricTestRunner::class)
class DashboardScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun captureDashboardScreen() {
        val viewModel: DashboardViewModel = org.koin.test.KoinTest.inject()

        composeTestRule.setContent {
            DashboardScreen(
                viewModel = viewModel,
                onNavigateToEpreuves = {},
                onNavigateToMessagerie = {},
                onNavigateToProfile = {},
                onNavigateToSettings = {},
                onLogout = {}
            )
        }

        composeTestRule.onNodeWithText("Bonjour").assertExists()
    }
}
