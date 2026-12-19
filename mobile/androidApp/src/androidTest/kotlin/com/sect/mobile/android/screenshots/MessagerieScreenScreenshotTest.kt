// SECT Mobile — Captures d'écran Android — Écran Messagerie
package com.sect.mobile.android.screenshots

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.sect.mobile.android.ui.screens.messagerie.MessagerieScreen
import com.sect.mobile.shared.presentation.messagerie.MessagerieViewModel
import org.junit.Rule
import org.junit.Test
import org.robolectric.RobolectricTestRunner

@org.junit.runner.RunWith(RobolectricTestRunner::class)
class MessagerieScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun captureMessagerieScreen() {
        val viewModel: MessagerieViewModel = org.koin.test.KoinTest.inject()

        composeTestRule.setContent {
            MessagerieScreen(
                viewModel = viewModel,
                onConversationClick = {},
                onBack = {}
            )
        }

        composeTestRule.onNodeWithText("Conversation").assertExists()
    }
}
