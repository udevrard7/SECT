// SECT Mobile — Captures d'écran Android — Écran Profil
package com.sect.mobile.android.screenshots

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.sect.mobile.android.ui.screens.profile.ProfileScreen
import com.sect.mobile.shared.presentation.profile.ProfileViewModel
import org.junit.Rule
import org.junit.Test
import org.robolectric.RobolectricTestRunner

@org.junit.runner.RunWith(RobolectricTestRunner::class)
class ProfileScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun captureProfileScreen() {
        val viewModel: ProfileViewModel = org.koin.test.KoinTest.inject()

        composeTestRule.setContent {
            ProfileScreen(
                viewModel = viewModel,
                onBack = {}
            )
        }

        composeTestRule.onNodeWithText("Profil").assertExists()
    }
}
