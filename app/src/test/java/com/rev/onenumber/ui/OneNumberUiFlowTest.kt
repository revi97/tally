package com.rev.onenumber.ui

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.rev.onenumber.MainActivity
import com.rev.onenumber.OneNumberApp
import com.rev.onenumber.data.ExchangeRateService
import com.rev.onenumber.data.SpendDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-420dpi")
class OneNumberUiFlowTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Before
    fun resetDbBefore() {
        SpendDatabase.resetInstanceForTests()
        val app = ApplicationProvider.getApplicationContext<Context>().applicationContext as OneNumberApp
        app.exchangeRateService = ExchangeRateService(
            httpGet = { """{"result":"success","rates":{"USD":1.0,"INR":85.0,"EUR":0.92}}""" }
        )
    }

    @After
    fun resetDbAfter() {
        SpendDatabase.resetInstanceForTests()
    }

    @Test
    fun endToEndAddMoneySpendUndoHistoryGraphDarkModeCurrencyAndPin() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Home starts clean with ₹ 0
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Spent this month").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Spent this month").assertIsDisplayed()
            composeRule.onNodeWithText("Today ₹ 0").assertIsDisplayed()

            // Toggle dark mode from Home and verify saved in SQLite
            composeRule.onNodeWithContentDescription("Switch to dark mode").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithContentDescription("Switch to light mode").fetchSemanticsNodes().isNotEmpty()
            }
            lateinit var app: OneNumberApp
            scenario.onActivity { activity ->
                app = activity.application as OneNumberApp
            }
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

        // Log spend ₹ 120 via Debit card -> Food
        composeRule.onNodeWithText("+ I spent").performClick()
        composeRule.onNodeWithText("1").performClick()
        composeRule.onNodeWithText("2").performClick()
        composeRule.onNodeWithText("0").performClick()
        composeRule.onNodeWithText("Debit card").performClick()
        composeRule.onNodeWithText("Food").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Balance ₹ 880 · Added ₹ 1,000").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Today ₹ 120").assertIsDisplayed()

        // Log decimal spend ₹ 10.50 via Credit card -> Other ("Medicine")
        composeRule.onNodeWithText("+ I spent").performClick()
        composeRule.onNodeWithText("1").performClick()
        composeRule.onNodeWithText("0").performClick()
        composeRule.onNodeWithText(".").performClick()
        composeRule.onNodeWithText("5").performClick()
        composeRule.onNodeWithText("0").performClick()
        composeRule.onNodeWithText("Credit card").performClick()
        composeRule.onNodeWithText("Other").performClick()
        composeRule.onNodeWithText("What was this spend for?").assertIsDisplayed()
        composeRule.onNodeWithText("Details (optional)").performTextInput("Medicine")
        composeRule.onNodeWithText("Save").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Balance ₹ 869.50 · Added ₹ 1,000").fetchSemanticsNodes().isNotEmpty()
        }

        // Navigate to History -> Line Graph (Per day / Per month) -> Settings -> Back to History
        composeRule.onNodeWithText("History").performClick()
        composeRule.onNodeWithText("Other (Medicine) · Credit card").assertIsDisplayed()
        composeRule.onNodeWithText("Food · Debit card").assertIsDisplayed()
        composeRule.onNodeWithText("Money added · UPI").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Show spend graph").performClick()
        composeRule.onNodeWithText("Spend graph").assertIsDisplayed()
        composeRule.onNodeWithText("Per day").assertIsDisplayed()
        composeRule.onNodeWithText("Per month").performClick()
        composeRule.onNodeWithText("Last 6 months").assertIsDisplayed()

        // Access Settings right from History
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithText("Daily reminder at 9:00 PM").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Reminder time").performScrollTo().performClick()
        composeRule.onNodeWithText("Cancel").assertIsDisplayed()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithText("Notification permission").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Export to CSV").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Share CSV").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Currency").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Local currency").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("PIN lock").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Fingerprint unlock").performScrollTo().assertIsDisplayed()

        // Back from Settings returns to History graph
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Spend graph").assertIsDisplayed()

        // Switch back to History list, edit Food ₹ 120 -> ₹ 250, delete Other (Medicine) and Money added
        composeRule.onNodeWithContentDescription("Show list").performClick()
        composeRule.onNodeWithText("Food · Debit card").performClick()
        composeRule.onNodeWithText("120").performTextReplacement("250")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.onNodeWithText("₹ 250").assertIsDisplayed()

        composeRule.onNodeWithText("Other (Medicine) · Credit card").performClick()
        composeRule.onNodeWithText("Delete").performClick()

        composeRule.onNodeWithText("Money added · UPI").performClick()
        composeRule.onNodeWithText("Delete").performClick()

        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Today ₹ 250").fetchSemanticsNodes().isNotEmpty()
        }

        // Open Settings -> search & set Local currency INR, Currency USD -> enable PIN 1357 -> verify on Home
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.onNodeWithText("Local currency").performScrollTo().performClick()
        composeRule.onNodeWithText("Search currency or code (USD, INR...)").performTextInput("INR")
        composeRule.onNodeWithText("₹ · Indian Rupee").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("₹ · Indian Rupee (INR)").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("Currency").performScrollTo().performClick()
        composeRule.onNodeWithText("Search currency or code (USD, INR...)").performTextInput("USD")
        composeRule.onNodeWithText("$ · US Dollar").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("$ · US Dollar (USD)").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText("PIN lock").performScrollTo().performClick()
        composeRule.onNodeWithText("Choose a 4-digit PIN").assertIsDisplayed()
        listOf("1", "3", "5", "7").forEach { composeRule.onNodeWithText(it).performClick() }
        composeRule.onNodeWithText("Confirm your 4-digit PIN").assertIsDisplayed()
        listOf("1", "3", "5", "7").forEach { composeRule.onNodeWithText(it).performClick() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("4-digit PIN is on").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(runBlocking { app.settingsRepository.verifyPin("1357") })

            composeRule.onNodeWithContentDescription("Back").performClick()
            composeRule.onNodeWithText("$ 250").assertIsDisplayed()
            composeRule.onNodeWithText("≈ ₹ 21,250").assertIsDisplayed()
            composeRule.onNodeWithText("Today $ 250").assertIsDisplayed()
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-420dpi")
class LockAndDeepLinkUiTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Before
    fun resetDbBefore() {
        SpendDatabase.resetInstanceForTests()
        val app = ApplicationProvider.getApplicationContext<Context>().applicationContext as OneNumberApp
        app.exchangeRateService = ExchangeRateService(
            httpGet = { """{"result":"success","rates":{"USD":1.0,"INR":85.0,"EUR":0.92}}""" }
        )
    }

    @After
    fun resetDbAfter() {
        SpendDatabase.resetInstanceForTests()
    }

    @Test
    fun pinLockGatesLaunchRejectsWrongPinAndUnlocksWithCorrectPin() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as OneNumberApp
        runBlocking { app.settingsRepository.setPin("2468") }

        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Enter PIN").fetchSemanticsNodes().isNotEmpty()
            }
            listOf("0", "0", "0", "0").forEach { composeRule.onNodeWithText(it).performClick() }
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Try again").fetchSemanticsNodes().isNotEmpty()
            }

            listOf("2", "4", "6", "8").forEach { composeRule.onNodeWithText(it).performClick() }
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Spent this month").fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    @Test
    fun widgetAddIntentLaunchesDirectlyToAddSpendScreen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_START_SCREEN, MainActivity.START_ADD_SPEND)
        }
        ActivityScenario.launch<MainActivity>(intent).use {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Add spend").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("● UPI").assertIsDisplayed()
        }
    }
}
