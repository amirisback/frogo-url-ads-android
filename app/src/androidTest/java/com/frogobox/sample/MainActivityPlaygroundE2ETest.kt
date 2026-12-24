package com.frogobox.sample

import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.frogobox.urlads.api.UrlAdsSdk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class MainActivityPlaygroundE2ETest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        UrlAdsSdk.resetSessionFrequencyCap()
    }

    @After
    fun tearDown() {
        UrlAdsSdk.resetSessionFrequencyCap()
    }

    @Test
    fun e2e_playgroundInitializesAndSwitchesPresetsWithoutLeakingAllowedDomains() {
        composeRule.onNodeWithText("URL Ads Playground").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            UrlAdsSdk.isInitialized()
        }
        assertTrue("SDK must initialize on Playground launch", UrlAdsSdk.isInitialized())

        composeRule.onNodeWithText("Shopee CSV (19)")
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            UrlAdsSdk.getActiveSourceCount() == 19
        }
        assertEquals(19, UrlAdsSdk.getActiveSourceCount())

        composeRule.onNodeWithText("Security Mix")
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            UrlAdsSdk.getActiveSourceCount() == 1
        }
        assertEquals(
            "Security Mix must keep 1 valid HTTPS item and not leak Shopee allowedDomains",
            1,
            UrlAdsSdk.getActiveSourceCount()
        )

        composeRule.onNodeWithText("Play Store")
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            UrlAdsSdk.getActiveSourceCount() == 1
        }
        assertEquals(1, UrlAdsSdk.getActiveSourceCount())
    }

    @Test
    fun e2e_oneTapRequestAndShowLaunchesInterstitialUnlocksClosesAndLogsDismissed() {
        composeRule.onNodeWithText("URL Ads Playground").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            UrlAdsSdk.isInitialized()
        }

        // Reset cap first so session impression starts at 0
        composeRule.onNodeWithText("Reset Cap")
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            UrlAdsSdk.getSessionImpressionCount() == 0
        }

        // Switch to Play Store preset (offline-safe native affiliate card)
        composeRule.onNodeWithText("Play Store")
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            UrlAdsSdk.getActiveSourceCount() == 1
        }

        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val monitor = instrumentation.addMonitor(INTERSTITIAL_ACTIVITY_CLASS, null, false)
        try {
            composeRule.onNodeWithText("Request & Show Ad")
                .performScrollTo()
                .performClick()

            val interstitialActivity = monitor.waitForActivityWithTimeout(10_000L)
            assertNotNull("Expected UrlInterstitialActivity to launch on one-tap Request & Show", interstitialActivity)

            // Wait for default 3s countdown to unlock "Close ad" button
            val closeClicked = AtomicBoolean(false)
            val unlocked = waitUntil(timeoutMs = 8_000L) {
                var ready = false
                if (!interstitialActivity.isFinishing && !interstitialActivity.isDestroyed) {
                    instrumentation.runOnMainSync {
                        val decor = interstitialActivity.window?.decorView ?: return@runOnMainSync
                        val closeView = findViewByContentDescription(decor, CLOSE_AD_CONTENT_DESCRIPTION)
                        if (closeView != null) {
                            ready = true
                        }
                    }
                }
                ready
            }
            assertTrue("Expected Close ad button to unlock after countdown", unlocked)

            instrumentation.runOnMainSync {
                val decor = interstitialActivity.window?.decorView
                val closeView = decor?.let { findViewByContentDescription(it, CLOSE_AD_CONTENT_DESCRIPTION) }
                if (closeView != null) {
                    closeView.performClick()
                    closeClicked.set(true)
                }
            }
            assertTrue("Failed to click unlocked Close ad button", closeClicked.get())

            assertTrue(
                "UrlInterstitialActivity must finish after clicking Close ad",
                waitUntil(timeoutMs = 5_000L) {
                    interstitialActivity.isFinishing || interstitialActivity.isDestroyed
                }
            )
        } finally {
            instrumentation.removeMonitor(monitor)
        }

        // Back in MainActivity: verify impression count and live callback log
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            UrlAdsSdk.getSessionImpressionCount() >= 1
        }
        assertTrue(
            "Expected session impression count >= 1 after interstitial display",
            UrlAdsSdk.getSessionImpressionCount() >= 1
        )

        composeRule.onNodeWithText("LIVE CALLBACK EVENT LOG", substring = true)
            .performScrollTo()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("SHOWED", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty() &&
                composeRule.onAllNodesWithText("DISMISSED", substring = true)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
        }

        composeRule.onNodeWithText("Reset Cap")
            .performScrollTo()
            .performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            UrlAdsSdk.getSessionImpressionCount() == 0
        }
        assertEquals(0, UrlAdsSdk.getSessionImpressionCount())
    }

    @Test
    fun e2e_addAndRemoveCustomUrlUpdatesPool() {
        composeRule.onNodeWithText("URL Ads Playground").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            UrlAdsSdk.isInitialized()
        }

        val initialCount = UrlAdsSdk.getActiveSourceCount()
        val customUrl = "https://example.org/promo"

        composeRule.onNodeWithText("Ad URL (https://...)")
            .performScrollTo()
            .performTextInput(customUrl)

        composeRule.onNodeWithText("+ Add")
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            UrlAdsSdk.getActiveSourceCount() == initialCount + 1
        }
        assertEquals(initialCount + 1, UrlAdsSdk.getActiveSourceCount())

        composeRule.onNodeWithText(customUrl)
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithText("LIVE CALLBACK EVENT LOG", substring = true)
            .performScrollTo()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Added URL item", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        // Remove the newly added item and verify pool count restores cleanly
        composeRule.onAllNodesWithText("Remove")
            .onLast()
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            UrlAdsSdk.getActiveSourceCount() == initialCount
        }
        assertEquals(initialCount, UrlAdsSdk.getActiveSourceCount())

        composeRule.onNodeWithText("LIVE CALLBACK EVENT LOG", substring = true)
            .performScrollTo()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Removed URL item", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    private fun findViewByContentDescription(root: View, description: String): View? {
        if (root.contentDescription?.toString() == description) {
            return root
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val found = findViewByContentDescription(root.getChildAt(i), description)
                if (found != null) return found
            }
        }
        return null
    }

    private fun waitUntil(timeoutMs: Long, pollIntervalMs: Long = 50L, condition: () -> Boolean): Boolean {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (condition()) return true
            SystemClock.sleep(pollIntervalMs)
        }
        return condition()
    }

    private companion object {
        const val INTERSTITIAL_ACTIVITY_CLASS = "com.frogobox.urlads.internal.ui.UrlInterstitialActivity"
        const val CLOSE_AD_CONTENT_DESCRIPTION = "Close ad"
    }
}
