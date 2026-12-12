package com.mustafashakir.peek

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test

class ClipboardNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun copiedWebUrlNavigatesToViewer() {
        setClipboard("https://www.instagram.com/reel/C_D4p1yOZE8/")

        composeRule.onNodeWithContentDescription("Paste from clipboard").assertIsDisplayed().performClick()

        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithContentDescription("Back").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
    }

    @Test
    fun textWithoutWebUrlShowsFeedbackAndStaysHome() {
        setClipboard("This clipboard has no link")

        composeRule.onNodeWithContentDescription("Paste from clipboard").performClick()

        composeRule.onNodeWithText("Copy a valid web link, then try again").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Paste from clipboard").assertIsDisplayed()
    }

    private fun setClipboard(text: String) {
        composeRule.waitUntil(timeoutMillis = 10_000) { composeRule.activity.hasWindowFocus() }
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        composeRule.runOnIdle { clipboard.setPrimaryClip(ClipData.newPlainText("Vista test link", text)) }
        composeRule.waitUntil(timeoutMillis = 5000) { clipboard.primaryClip?.getItemAt(0)?.text?.toString() == text }
    }
}
