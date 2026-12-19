// SECT Mobile — Captures d'écran Android — Écran Paiement Wave
package com.sect.mobile.android.screenshots

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.sect.mobile.android.ui.screens.profile.PaiementWaveScreen
import com.sect.mobile.android.ui.viewmodel.PaiementViewModel
import org.junit.Rule
import org.junit.Test
import org.robolectric.RobolectricTestRunner

@org.junit.runner.RunWith(RobolectricTestRunner::class)
class PaiementWaveScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun capturePaiementWaveScreen() {
        val viewModel: PaiementViewModel = org.koin.test.KoinTest.inject()

        composeTestRule.setContent {
            PaiementWaveScreen(
                onBack = {},
                onPaymentCompleted = {},
                viewModel = viewModel
            )
        }

        composeTestRule.onNodeWithText("Souscription Prof Premium").assertExists()
    }
}
