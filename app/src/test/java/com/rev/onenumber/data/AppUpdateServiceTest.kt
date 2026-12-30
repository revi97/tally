package com.rev.onenumber.data

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.rev.onenumber.ui.settings.SettingsScreen
import com.rev.onenumber.ui.theme.OneNumberTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppUpdateServiceTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun versionComparisonHandlesSemverCorrectly() {
        assertTrue(AppUpdateService.isNewerVersion("v1.2.0", "1.1.0"))
        assertTrue(AppUpdateService.isNewerVersion("1.10.0", "1.2.0"))
        assertTrue(AppUpdateService.isNewerVersion("1.2.1", "1.2"))
        assertFalse(AppUpdateService.isNewerVersion("v1.1.0", "1.1.0"))
        assertFalse(AppUpdateService.isNewerVersion("v1.0.9", "1.1.0"))
    }

    @Test
    fun parsesGitHubReleaseJsonAndApkAsset() = runBlocking {
        val sampleJson = """
            {
              "tag_name": "v1.2.0",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/revi97/tally/releases/tag/v1.2.0",
              "body": "* Opt-in GitHub release checker",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 128,
                  "browser_download_url": "https://github.com/revi97/tally/releases/download/v1.2.0/checksums.txt"
                },
                {
                  "name": "Tally-universal-release.apk",
                  "size": 2250000,
                  "browser_download_url": "https://github.com/revi97/tally/releases/download/v1.2.0/Tally-universal-release.apk"
                }
              ]
            }
        """.trimIndent()

        val service = AppUpdateService(httpGet = { sampleJson })
        val release = service.fetchLatestRelease().getOrThrow()
        assertEquals("v1.2.0", release.tagName)
        assertEquals("1.2.0", release.versionName)
        assertEquals(
            "https://github.com/revi97/tally/releases/download/v1.2.0/Tally-universal-release.apk",
            release.apkDownloadUrl
        )
        assertEquals(2_250_000L, release.apkSizeBytes)
        assertNotNull(release.releaseNotes)

        assertNull(AppUpdateService.parseReleaseJson("""{"tag_name":"v1.2.0","prerelease":true}"""))
    }

    @Test
    fun settingsUpdateCardOpensDialogAndLaunchesApkDownloadUrl() {
        val available = AppUpdateRelease(
            tagName = "v1.3.0",
            versionName = "1.3.0",
            htmlUrl = "https://github.com/revi97/tally/releases/tag/v1.3.0",
            apkDownloadUrl = "https://github.com/revi97/tally/releases/download/v1.3.0/Tally-universal-release.apk",
            apkSizeBytes = 2_300_000L,
            releaseNotes = "* Added 24h cooldown drawer"
        )

        composeRule.setContent {
            OneNumberTheme {
                SettingsScreen(
                    reminderEnabled = false,
                    reminderTime = ReminderTime(21, 0),
                    notificationPermissionAsked = true,
                    currency = AppCurrency.INR,
                    localCurrency = AppCurrency.INR,
                    securitySettings = SecuritySettings(),
                    currentVersionName = "1.2.0",
                    autoUpdateCheckEnabled = true,
                    availableUpdate = available,
                    onBack = {},
                    onSetReminderEnabled = {},
                    onSetCurrency = {},
                    onSetPin = {},
                    onClearPin = {},
                    onVerifyPin = { false },
                    onSetFingerprintEnabled = {},
                    onSuppressNextLock = {},
                    onLoadSpendsForExport = { emptyList() }
                )
            }
        }

        composeRule.onNodeWithText("Update available · v1.3.0").performScrollTo().performClick()
        composeRule.onNodeWithText("Update available (v1.3.0)").assertIsDisplayed()
        composeRule.onNodeWithText("Download APK").performClick()

        val launched = Shadows.shadowOf(composeRule.activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, launched.action)
        assertEquals(available.apkDownloadUrl, launched.data.toString())
    }
}
