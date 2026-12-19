// SECT Mobile — Captures d'écran Android — Écran Épreuves
package com.sect.mobile.android.screenshots

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.sect.mobile.android.ui.screens.epreuves.EpreuvesScreen
import com.sect.mobile.shared.presentation.epreuve.EpreuveViewModel
import org.junit.Rule
import org.junit.Test
import org.robolectric.RobolectricTestRunner

@org.junit.runner.RunWith(RobolectricTestRunner::class)
class EpreuvesScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun captureEpreuvesScreen() {
        val viewModel: EpreuveViewModel = org.koin.test.KoinTest.inject()

        composeTestRule.setContent {
            EpreuvesScreen(
                viewModel = viewModel,
                onEpreuveClick = {},
                onBack = {}
            )
        }

        composeTestRule.onNodeWithText("Rechercher une épreuve...").assertExists()
    }
}
