package com.rev.onenumber.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.rev.onenumber.MainActivity
import com.rev.onenumber.OneNumberApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-420dpi")
class OneNumberUiFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun endToEndAddMoneySpendUndoHistoryGraphDarkModeAndSettings() {
        // Home starts clean with ₹ 0
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Spent this month").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Spent this month").assertIsDisplayed()
        composeRule.onNodeWithText("Today ₹ 0").assertIsDisplayed()

        // Toggle dark mode from Home and verify saved in DataStore
        composeRule.onNodeWithContentDescription("Switch to dark mode").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithContentDescription("Switch to light mode").fetchSemanticsNodes().isNotEmpty()
        }
        val app = composeRule.activity.application as OneNumberApp
        val savedDark = runBlocking { app.settingsRepository.darkModeOverride.first() }
        assertEquals(true, savedDark)

        // Add money ₹ 1,000
        composeRule.onNodeWithText("+ Add money").performClick()
        composeRule.onNodeWithText("1").performClick()
        composeRule.onNodeWithText("0").performClick()
        composeRule.onNodeWithText("0").performClick()
        composeRule.onNodeWithText("0").performClick()
        composeRule.onNodeWithText("Add to balance").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Balance ₹ 1,000 · Added ₹ 1,000").fetchSemanticsNodes().isNotEmpty()
        }

        // Log spend ₹ 200 and Undo it
        composeRule.onNodeWithText("+ I spent").performClick()
        composeRule.onNodeWithText("2").performClick()
        composeRule.onNodeWithText("0").performClick()
        composeRule.onNodeWithText("0").performClick()
        composeRule.onNodeWithText("Travel").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Undo").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Undo").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Balance ₹ 1,000 · Added ₹ 1,000").fetchSemanticsNodes().isNotEmpty()
        }

        // Log spend ₹ 120 via Food (UPI selected by default)
        composeRule.onNodeWithText("+ I spent").performClick()
        composeRule.onNodeWithText("1").performClick()
        composeRule.onNodeWithText("2").performClick()
        composeRule.onNodeWithText("0").performClick()
        composeRule.onNodeWithText("Food").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Balance ₹ 880 · Added ₹ 1,000").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Today ₹ 120").assertIsDisplayed()

        // Navigate to History -> Graph (Per day / Per month) -> Settings -> Back to History
        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("Food · UPI").assertIsDisplayed()
        composeRule.onNodeWithText("Money added · UPI").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Show spend graph").performClick()
        composeRule.onNodeWithText("Spend graph").assertIsDisplayed()
        composeRule.onNodeWithText("Per day").assertIsDisplayed()
        composeRule.onNodeWithText("Per month").performClick()
        composeRule.onNodeWithText("Last 6 months").assertIsDisplayed()

        // Access Settings right from History
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithText("Daily reminder at 9 PM").assertIsDisplayed()
        composeRule.onNodeWithText("Export to CSV").assertIsDisplayed()
        composeRule.onNodeWithText("Share CSV").assertIsDisplayed()
        composeRule.onNodeWithText("PIN lock").assertIsDisplayed()
        composeRule.onNodeWithText("Fingerprint unlock").assertIsDisplayed()

        // Back from Settings returns to History
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Spend graph").assertIsDisplayed()

        // Switch back to History list, edit Food ₹ 120 -> ₹ 250, then verify Home updates
        composeRule.onNodeWithContentDescription("Show list").performClick()
        composeRule.onNodeWithText("Food · UPI").performClick()
        composeRule.onNodeWithText("120").performTextReplacement("250")
        composeRule.onNodeWithText("Save").performClick()

        composeRule.onNodeWithText("₹ 250").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Balance ₹ 750 · Added ₹ 1,000").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Today ₹ 250").assertIsDisplayed()

        // Open Settings -> change currency to USD -> verify Settings & Home update
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithText("Currency").performClick()
        composeRule.onNodeWithText("$ · US Dollar").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("$ · US Dollar (USD)").fetchSemanticsNodes().isNotEmpty()
        }

        // Enable PIN 1357 -> verify stored in SQLite
        composeRule.onNodeWithText("PIN lock").performClick()
        composeRule.onNodeWithText("Choose a 4-digit PIN").assertIsDisplayed()
        listOf("1", "3", "5", "7").forEach { composeRule.onNodeWithText(it).performClick() }
        composeRule.onNodeWithText("Confirm your 4-digit PIN").assertIsDisplayed()
        listOf("1", "3", "5", "7").forEach { composeRule.onNodeWithText(it).performClick() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("4-digit PIN is on").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(runBlocking { app.settingsRepository.verifyPin("1357") })

        // Back to Home shows USD symbol
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("$ 250").assertIsDisplayed()
        composeRule.onNodeWithText("Today $ 250").assertIsDisplayed()
    }
}
