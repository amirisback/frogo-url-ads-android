package com.frogobox.urlads

import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.graphics.createBitmap
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.frogobox.urlads.api.UrlAdsSdk
import com.frogobox.urlads.api.UrlInterstitialAd
import com.frogobox.urlads.api.UrlInterstitialLoadCallback
import com.frogobox.urlads.api.UrlInterstitialShowCallback
import com.frogobox.urlads.internal.engine.HostResolver
import com.frogobox.urlads.internal.lifecycle.UrlAdsRuntime
import com.frogobox.urlads.internal.security.ExternalUrlLauncher
import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.internal.security.UrlValidationResult
import com.frogobox.urlads.internal.ui.CountdownCloseView
import com.frogobox.urlads.internal.ui.InteractiveSwipeDeckView
import com.frogobox.urlads.internal.ui.MiniRhythmTilesView
import com.frogobox.urlads.internal.ui.ReactionBurstCanvasView
import com.frogobox.urlads.internal.ui.ScratchRevealOverlayView
import com.frogobox.urlads.internal.ui.UrlInterstitialActivity
import com.frogobox.urlads.model.AdContentType
import com.frogobox.urlads.model.AffiliateMetadata
import com.frogobox.urlads.model.AffiliatePlatform
import com.frogobox.urlads.model.ClickBehavior
import com.frogobox.urlads.model.UrlAdError
import com.frogobox.urlads.model.UrlAdErrorCode
import com.frogobox.urlads.model.UrlAdItem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Deterministic, offline-safe instrumentation E2E suite verifying the `:url-ads-sdk`
 * Activity lifecycle, countdown lock/unlock & Back handling, AffiliateCardView CTA dispatch,
 * invalid session recovery, frequency cap lifecycle, security sanitization, concurrent show
 * guard, and playable mini-game view lifecycles on a live Android runtime.
 */
@RunWith(AndroidJUnit4::class)
class UrlInterstitialE2ETest {

    private lateinit var instrumentation: Instrumentation
    private val trackedAds = mutableListOf<UrlInterstitialAd>()

    @Before
    fun setUp() {
        instrumentation = InstrumentationRegistry.getInstrumentation()
        UrlAdsRuntime.resetForTesting()
        UrlAdsRuntime.hostResolver = HostResolver { true }
        trackedAds.clear()
    }

    @After
    fun tearDown() {
        trackedAds.forEach { it.destroy() }
        trackedAds.clear()
        UrlAdsRuntime.resetForTesting()
    }

    @Test
    fun e2e_invalidAndMissingSessionTokenRecoversCleanly() {
        val targetContext = instrumentation.targetContext

        val missingTokenIntent = Intent(targetContext, UrlInterstitialActivity::class.java)
        ActivityScenario.launch<UrlInterstitialActivity>(missingTokenIntent).use { scenario ->
            assertTrue(
                "Activity with missing session token must finish cleanly",
                pollUntil(timeoutMs = 3_000L) { scenario.state == Lifecycle.State.DESTROYED }
            )
        }

        val invalidTokenIntent = Intent(targetContext, UrlInterstitialActivity::class.java).apply {
            putExtra(UrlInterstitialActivity.EXTRA_SESSION_TOKEN, "invalid-token-123")
        }
        ActivityScenario.launch<UrlInterstitialActivity>(invalidTokenIntent).use { scenario ->
            assertTrue(
                "Activity with bogus session token must finish cleanly",
                pollUntil(timeoutMs = 3_000L) { scenario.state == Lifecycle.State.DESTROYED }
            )
        }

        assertFalse(UrlAdsRuntime.sessionRegistry.isShowing)
        assertEquals(0, UrlAdsRuntime.sessionRegistry.activeSessionCount())
    }

    @Test
    fun e2e_affiliateCardFullLifecycle_loadShowCountdownLockUnlockClickAndDismiss() {
        val appContext = instrumentation.targetContext.applicationContext
        val shopeeItem = createOfflineShopeeItem()

        UrlAdsSdk.initialize(appContext) {
            adSources = listOf(shopeeItem)
            defaultCloseDelaySeconds = 3
            maxImpressionsPerSession = 2
            clickBehavior = ClickBehavior.CALLBACK_ONLY
            allowedDomains = AffiliatePlatform.ALL_DOMAINS
        }

        val ad = UrlInterstitialAd(appContext).also(trackedAds::add)
        val loadedItem = awaitLoadSuccess(ad)
        assertEquals(shopeeItem.id, loadedItem.id)
        assertTrue("Loaded interstitial ad must report isReady == true", ad.isReady)

        val showedCount = AtomicInteger(0)
        val showedLatch = CountDownLatch(1)
        val clickedLatch = CountDownLatch(1)
        val dismissedLatch = CountDownLatch(1)
        val clickedUrlRef = AtomicReference<String?>(null)
        val errorRef = AtomicReference<UrlAdError?>(null)

        val closeLabel = appContext.getString(R.string.urlads_cd_close_ad)
        val expectedCtaText = appContext.getString(
            R.string.urlads_affiliate_cta_format,
            AffiliatePlatform.SHOPEE.defaultCtaText
        )

        val monitor = instrumentation.addMonitor(UrlInterstitialActivity::class.java.name, null, false)
        try {
            ActivityScenario.launch(TestHostActivity::class.java).use { hostScenario ->
                hostScenario.onActivity { host ->
                    ad.show(host, object : UrlInterstitialShowCallback {
                        override fun onAdShowed(adItem: UrlAdItem) {
                            showedCount.incrementAndGet()
                            showedLatch.countDown()
                        }

                        override fun onAdClicked(adItem: UrlAdItem, targetUrl: String) {
                            clickedUrlRef.set(targetUrl)
                            clickedLatch.countDown()
                        }

                        override fun onAdDismissed(adItem: UrlAdItem) {
                            dismissedLatch.countDown()
                        }

                        override fun onAdError(adItem: UrlAdItem?, error: UrlAdError) {
                            errorRef.set(error)
                        }
                    })
                }

                val interstitial = monitor.waitForActivityWithTimeout(ACTIVITY_TIMEOUT_MS)
                assertNotNull("Expected UrlInterstitialActivity to launch", interstitial)
                assertTrue("Expected onAdShowed callback", showedLatch.await(CALLBACK_TIMEOUT_MS, TimeUnit.MILLISECONDS))
                assertEquals("onAdShowed must fire exactly once", 1, showedCount.get())
                assertTrue("Display lock must be held while showing", UrlAdsRuntime.sessionRegistry.isShowing)

                // Verify premature close click and back press while countdown is locked do NOT dismiss
                val closeViewRef = AtomicReference<CountdownCloseView?>(null)
                val wasLockedBeforeClick = AtomicBoolean(false)
                val stillOpenAfterLockedActions = AtomicBoolean(false)
                instrumentation.runOnMainSync {
                    val closeView = findViewOfType(interstitial.window.decorView, CountdownCloseView::class.java)
                    closeViewRef.set(closeView)
                    if (closeView != null && closeView.contentDescription?.toString() != closeLabel) {
                        wasLockedBeforeClick.set(true)
                        closeView.performClick()
                        (interstitial as UrlInterstitialActivity).onBackPressedDispatcher.onBackPressed()
                        stillOpenAfterLockedActions.set(!interstitial.isFinishing)
                    }
                }
                assertNotNull("CountdownCloseView must exist in interstitial hierarchy", closeViewRef.get())
                assertTrue("Countdown must start locked for 3s close delay", wasLockedBeforeClick.get())
                assertTrue("Premature close click & back press must NOT dismiss", stillOpenAfterLockedActions.get())
                assertEquals("onAdDismissed must not fire while locked", 1L, dismissedLatch.count)

                // Wait for countdown to unlock to "Close ad"
                val unlocked = pollUntil(timeoutMs = 8_000L) {
                    var ready = false
                    instrumentation.runOnMainSync {
                        ready = closeViewRef.get()?.contentDescription?.toString() == closeLabel
                    }
                    ready
                }
                assertTrue("CountdownCloseView must unlock to '$closeLabel'", unlocked)

                // Click AffiliateCardView primary CTA and verify normalized URL callback
                val ctaClicked = AtomicBoolean(false)
                instrumentation.runOnMainSync {
                    val ctaView = findTextViewWithExactText(interstitial.window.decorView, expectedCtaText)
                    if (ctaView != null) {
                        ctaView.performClick()
                        ctaClicked.set(true)
                    }
                }
                assertTrue("Expected CTA button '$expectedCtaText' in AffiliateCardView", ctaClicked.get())
                assertTrue("Expected onAdClicked callback", clickedLatch.await(CALLBACK_TIMEOUT_MS, TimeUnit.MILLISECONDS))
                assertEquals(shopeeItem.url, clickedUrlRef.get())

                // Click unlocked Close ad button and verify dismissal & impression count
                instrumentation.runOnMainSync {
                    closeViewRef.get()?.performClick()
                }
                assertTrue("Expected onAdDismissed callback", dismissedLatch.await(CALLBACK_TIMEOUT_MS, TimeUnit.MILLISECONDS))

                val registryClean = pollUntil(timeoutMs = 5_000L) {
                    !UrlAdsRuntime.sessionRegistry.isShowing &&
                        UrlAdsRuntime.sessionRegistry.activeSessionCount() == 0
                }
                assertTrue("Session registry must clean up after dismissal", registryClean)
            }
        } finally {
            instrumentation.removeMonitor(monitor)
        }

        assertEquals("Unexpected ad error: ${errorRef.get()}", null, errorRef.get())
        assertEquals("onAdShowed must fire exactly once", 1, showedCount.get())
        assertEquals("Session impression count must be 1", 1, UrlAdsSdk.getSessionImpressionCount())
    }

    @Test
    fun e2e_frequencyCapEnforcementAndReset() {
        val appContext = instrumentation.targetContext.applicationContext
        val item = createOfflineShopeeItem(id = "e2e_cap_item")

        UrlAdsSdk.initialize(appContext) {
            adSources = listOf(item)
            defaultCloseDelaySeconds = 0
            maxImpressionsPerSession = 1
            clickBehavior = ClickBehavior.CALLBACK_ONLY
            allowedDomains = AffiliatePlatform.ALL_DOMAINS
        }

        val ad = UrlInterstitialAd(appContext).also(trackedAds::add)
        awaitLoadSuccess(ad)

        val showedLatch = CountDownLatch(1)
        val dismissedLatch = CountDownLatch(1)
        val monitor = instrumentation.addMonitor(UrlInterstitialActivity::class.java.name, null, false)
        try {
            ActivityScenario.launch(TestHostActivity::class.java).use { hostScenario ->
                hostScenario.onActivity { host ->
                    ad.show(host, object : UrlInterstitialShowCallback {
                        override fun onAdShowed(adItem: UrlAdItem) {
                            showedLatch.countDown()
                        }

                        override fun onAdClicked(adItem: UrlAdItem, targetUrl: String) = Unit

                        override fun onAdDismissed(adItem: UrlAdItem) {
                            dismissedLatch.countDown()
                        }

                        override fun onAdError(adItem: UrlAdItem?, error: UrlAdError) = Unit
                    })
                }

                val interstitial = monitor.waitForActivityWithTimeout(ACTIVITY_TIMEOUT_MS)
                assertNotNull(interstitial)
                assertTrue(showedLatch.await(CALLBACK_TIMEOUT_MS, TimeUnit.MILLISECONDS))

                instrumentation.runOnMainSync {
                    val closeView = findViewOfType(interstitial.window.decorView, CountdownCloseView::class.java)
                    closeView?.performClick()
                }
                assertTrue(dismissedLatch.await(CALLBACK_TIMEOUT_MS, TimeUnit.MILLISECONDS))
            }
        } finally {
            instrumentation.removeMonitor(monitor)
        }

        assertEquals(1, UrlAdsSdk.getSessionImpressionCount())

        // Second load must fail with FREQUENCY_CAPPED
        val capError = awaitLoadFailure(ad)
        assertEquals(UrlAdErrorCode.FREQUENCY_CAPPED, capError.code)
        assertFalse(ad.isReady)

        // Reset session frequency cap -> load succeeds again
        UrlAdsSdk.resetSessionFrequencyCap()
        assertEquals(0, UrlAdsSdk.getSessionImpressionCount())

        val reloaded = awaitLoadSuccess(ad)
        assertEquals(item.id, reloaded.id)
        assertTrue(ad.isReady)
    }

    @Test
    fun e2e_securitySanitizationRejectsDangerousSchemesAndDownloads() {
        val appContext = instrumentation.targetContext.applicationContext

        UrlAdsSdk.initialize(appContext) {
            adSources = listOf(
                UrlAdItem(id = "bad_js", url = "javascript:alert(1)"),
                UrlAdItem(id = "bad_file", url = "file:///etc/hosts"),
                UrlAdItem(id = "bad_http", url = "http://example.com"),
                UrlAdItem(id = "safe_https", url = "https://example.com/valid-offer")
            )
            allowHttp = false
            maxFallbackAttempts = 0
        }

        assertEquals(
            "Only valid HTTPS URL must survive sanitization when allowHttp=false",
            1,
            UrlAdsSdk.getActiveSourceCount()
        )

        val apkUrl = "https://evil.example.com/payload.apk"
        assertTrue(
            "UrlSanitizer must classify .apk URLs as blocked downloads",
            UrlSanitizer.isBlockedDownload(apkUrl, null)
        )
        val config = requireNotNull(UrlAdsRuntime.currentConfig())
        assertTrue(
            "ExternalUrlLauncher must block .apk download targets",
            ExternalUrlLauncher.validateLaunchTarget(apkUrl, config) is UrlValidationResult.Invalid
        )

        // Verify APK download URL is rejected offline during preflight without reaching network
        UrlAdsSdk.initialize(appContext) {
            urls = listOf(apkUrl)
            allowHttp = false
            maxFallbackAttempts = 0
        }
        val ad = UrlInterstitialAd(appContext).also(trackedAds::add)
        val apkError = awaitLoadFailure(ad)
        assertEquals(UrlAdErrorCode.WEB_RENDER_ERROR, apkError.code)
        assertFalse(ad.isReady)
    }

    @Test
    fun e2e_alreadyShowingPreservesSecondAdReadyState() {
        val appContext = instrumentation.targetContext.applicationContext
        val shopeeItem = createOfflineShopeeItem(id = "e2e_already_showing")

        UrlAdsSdk.initialize(appContext) {
            adSources = listOf(shopeeItem)
            defaultCloseDelaySeconds = 0
            clickBehavior = ClickBehavior.CALLBACK_ONLY
            allowedDomains = AffiliatePlatform.ALL_DOMAINS
        }

        val secondAd = UrlInterstitialAd(appContext).also(trackedAds::add)
        awaitLoadSuccess(secondAd)
        assertTrue("Second ad must be ready before show attempt", secondAd.isReady)

        // Simulate an active interstitial display holding the display lock
        assertTrue(UrlAdsRuntime.sessionRegistry.tryAcquireDisplay())

        val errorLatch = CountDownLatch(1)
        val errorRef = AtomicReference<UrlAdError?>(null)

        ActivityScenario.launch(TestHostActivity::class.java).use { hostScenario ->
            hostScenario.onActivity { host ->
                secondAd.show(host, object : UrlInterstitialShowCallback {
                    override fun onAdShowed(adItem: UrlAdItem) = Unit
                    override fun onAdClicked(adItem: UrlAdItem, targetUrl: String) = Unit
                    override fun onAdDismissed(adItem: UrlAdItem) = Unit
                    override fun onAdError(adItem: UrlAdItem?, error: UrlAdError) {
                        errorRef.set(error)
                        errorLatch.countDown()
                    }
                })
            }

            assertTrue("Expected onAdError for ALREADY_SHOWING", errorLatch.await(CALLBACK_TIMEOUT_MS, TimeUnit.MILLISECONDS))
            assertEquals(UrlAdErrorCode.ALREADY_SHOWING, errorRef.get()?.code)
            assertTrue("Second ad must retain isReady == true after ALREADY_SHOWING", secondAd.isReady)
        }

        UrlAdsRuntime.sessionRegistry.releaseDisplay()
        secondAd.destroy()
        assertFalse(secondAd.isReady)
    }

    @Test
    fun e2e_playableMiniGamesRenderInteractAndReleaseMidAnimationWithoutCrash() {
        ActivityScenario.launch(TestHostActivity::class.java).use { hostScenario ->
            // 1. ScratchRevealOverlayView: rub strokes -> revealImmediately -> post-unlock onSizeChanged -> draw -> release
            val scratchProgress = AtomicInteger(0)
            val scratchUnlocked = AtomicBoolean(false)
            hostScenario.onActivity { host ->
                val scratch = ScratchRevealOverlayView(host).apply {
                    configure(
                        startColor = 0xFFEE4D2D.toInt(),
                        endColor = 0xFFFF7337.toInt(),
                        onProgress = { pct -> scratchProgress.set(maxOf(scratchProgress.get(), pct)) },
                        onUnlocked = { scratchUnlocked.set(true) }
                    )
                    layoutParams = FrameLayout.LayoutParams(400, 500)
                }
                host.rootContainer.removeAllViews()
                host.rootContainer.addView(scratch)
                layoutAndDraw(scratch, 400, 500)

                val now = SystemClock.uptimeMillis()
                val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 80f, 100f, 0)
                val move1 = MotionEvent.obtain(now, now + 16L, MotionEvent.ACTION_MOVE, 200f, 200f, 0)
                val move2 = MotionEvent.obtain(now, now + 32L, MotionEvent.ACTION_MOVE, 320f, 340f, 0)
                val up = MotionEvent.obtain(now, now + 48L, MotionEvent.ACTION_UP, 320f, 340f, 0)
                try {
                    scratch.dispatchTouchEvent(down)
                    scratch.dispatchTouchEvent(move1)
                    scratch.dispatchTouchEvent(move2)
                    scratch.dispatchTouchEvent(up)
                } finally {
                    down.recycle()
                    move1.recycle()
                    move2.recycle()
                    up.recycle()
                }
                scratch.revealImmediately()
                // Post-unlock resize triggers onSizeChanged; must not re-allocate foil or crash
                layoutAndDraw(scratch, 420, 520)
                scratch.release()
            }
            assertTrue("Expected scratch progress > 0", scratchProgress.get() > 0)
            assertTrue("Expected scratch reveal to unlock", scratchUnlocked.get())

            // 2. MiniRhythmTilesView: tap active lanes until goal reached -> release
            val rhythmScore = AtomicInteger(0)
            val rhythmCompleted = AtomicBoolean(false)
            hostScenario.onActivity { host ->
                val rhythm = MiniRhythmTilesView(host).apply {
                    configure(
                        accentColor = 0xFF01875F.toInt(),
                        accentEndColor = 0xFF00C853.toInt(),
                        targetGoal = 3,
                        onScoreChanged = { score, _ -> rhythmScore.set(score) },
                        onCompleted = { rhythmCompleted.set(true) }
                    )
                    layoutParams = FrameLayout.LayoutParams(600, 300)
                }
                host.rootContainer.removeAllViews()
                host.rootContainer.addView(rhythm)
                layoutAndDraw(rhythm, 600, 300)

                repeat(3) {
                    val activeTile = findActiveRhythmTile(rhythm)
                    assertNotNull("Expected an active lit rhythm lane tile", activeTile)
                    activeTile?.performClick()
                }
                rhythm.release()
            }
            assertEquals(3, rhythmScore.get())
            assertTrue("Expected MiniRhythmTilesView completion", rhythmCompleted.get())

            // 3. InteractiveSwipeDeckView: advanceNext() immediately followed by release() mid-animation
            val deckIndexCallbackCount = AtomicInteger(0)
            val deckBitmaps = listOf(
                createBitmap(64, 64, Bitmap.Config.ARGB_8888),
                createBitmap(64, 64, Bitmap.Config.ARGB_8888),
                createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            )
            try {
                hostScenario.onActivity { host ->
                    val deck = InteractiveSwipeDeckView(host).apply {
                        configure(
                            accentColor = 0xFF00C853.toInt(),
                            onIndexChanged = { _, _ -> deckIndexCallbackCount.incrementAndGet() }
                        )
                        layoutParams = FrameLayout.LayoutParams(360, 480)
                    }
                    host.rootContainer.removeAllViews()
                    host.rootContainer.addView(deck)
                    layoutAndDraw(deck, 360, 480)

                    deck.setScreenshots(deckBitmaps)
                    deck.advanceNext(1)
                    // Immediately release mid-animation to verify zero IndexOutOfBoundsException
                    deck.release()
                }
                SystemClock.sleep(250L)
                instrumentation.waitForIdleSync()
                assertTrue("Expected index callbacks on deck setup & advance", deckIndexCallbackCount.get() >= 2)
            } finally {
                deckBitmaps.forEach { bmp ->
                    if (!bmp.isRecycled) bmp.recycle()
                }
            }

            // 4. ReactionBurstCanvasView: 70 rapid DOWN events -> verify particle cap <= 60 -> release
            val burstTaps = AtomicInteger(0)
            val particleCountAfterStorm = AtomicInteger(-1)
            hostScenario.onActivity { host ->
                val burst = ReactionBurstCanvasView(host).apply {
                    configure(
                        symbols = listOf("❤️", "🔥", "⚡", "✨"),
                        goal = 5,
                        onTapCount = { count, _ -> burstTaps.set(count) }
                    )
                    layoutParams = FrameLayout.LayoutParams(400, 400)
                }
                host.rootContainer.removeAllViews()
                host.rootContainer.addView(burst)
                layoutAndDraw(burst, 400, 400)

                val now = SystemClock.uptimeMillis()
                repeat(70) { idx ->
                    val x = 40f + (idx % 10) * 32f
                    val y = 60f + (idx % 7) * 40f
                    val tap = MotionEvent.obtain(now, now + idx * 2L, MotionEvent.ACTION_DOWN, x, y, 0)
                    try {
                        burst.dispatchTouchEvent(tap)
                    } finally {
                        tap.recycle()
                    }
                }
                val particlesField = ReactionBurstCanvasView::class.java.getDeclaredField("particles")
                particlesField.isAccessible = true
                val activeParticles = particlesField.get(burst) as Collection<*>
                particleCountAfterStorm.set(activeParticles.size)

                layoutAndDraw(burst, 400, 400)
                burst.release()
            }
            assertEquals(70, burstTaps.get())
            assertTrue(
                "ReactionBurstCanvasView must cap active particles <= 60 (actual=${particleCountAfterStorm.get()})",
                particleCountAfterStorm.get() in 1..60
            )
        }
    }

    private fun createOfflineShopeeItem(id: String = "e2e_shopee_affiliate_card"): UrlAdItem = UrlAdItem(
        id = id,
        url = "https://s.shopee.co.id/e2ePromoCard",
        title = "E2E Hijab Instan Two Tone Premium",
        ctaText = AffiliatePlatform.SHOPEE.defaultCtaText,
        clickUrl = "https://s.shopee.co.id/e2ePromoCard",
        contentType = AdContentType.AFFILIATE_CARD,
        clickBehavior = ClickBehavior.CALLBACK_ONLY,
        affiliate = AffiliateMetadata(
            platform = AffiliatePlatform.SHOPEE,
            productId = "50471598414",
            price = "21,8RB",
            soldCount = "4RB+",
            shopName = "E2E Official Store"
        )
    )

    private fun awaitLoadSuccess(ad: UrlInterstitialAd): UrlAdItem {
        val latch = CountDownLatch(1)
        val loadedRef = AtomicReference<UrlAdItem?>(null)
        val errorRef = AtomicReference<UrlAdError?>(null)
        ad.load(object : UrlInterstitialLoadCallback {
            override fun onAdLoaded(adItem: UrlAdItem) {
                loadedRef.set(adItem)
                latch.countDown()
            }

            override fun onAdFailedToLoad(error: UrlAdError) {
                errorRef.set(error)
                latch.countDown()
            }
        })
        assertTrue("Timed out waiting for ad load", latch.await(CALLBACK_TIMEOUT_MS, TimeUnit.MILLISECONDS))
        assertEquals("Unexpected load error: ${errorRef.get()}", null, errorRef.get())
        return requireNotNull(loadedRef.get())
    }

    private fun awaitLoadFailure(ad: UrlInterstitialAd): UrlAdError {
        val latch = CountDownLatch(1)
        val loadedRef = AtomicReference<UrlAdItem?>(null)
        val errorRef = AtomicReference<UrlAdError?>(null)
        ad.load(object : UrlInterstitialLoadCallback {
            override fun onAdLoaded(adItem: UrlAdItem) {
                loadedRef.set(adItem)
                latch.countDown()
            }

            override fun onAdFailedToLoad(error: UrlAdError) {
                errorRef.set(error)
                latch.countDown()
            }
        })
        assertTrue("Timed out waiting for load failure", latch.await(CALLBACK_TIMEOUT_MS, TimeUnit.MILLISECONDS))
        assertEquals("Expected load failure, but got loaded item", null, loadedRef.get())
        return requireNotNull(errorRef.get())
    }

    private fun layoutAndDraw(view: View, widthPx: Int, heightPx: Int) {
        val wSpec = View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY)
        val hSpec = View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
        view.measure(wSpec, hSpec)
        view.layout(0, 0, widthPx, heightPx)
        val bitmap = createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        try {
            view.draw(Canvas(bitmap))
        } finally {
            bitmap.recycle()
        }
    }

    private fun findActiveRhythmTile(rhythm: MiniRhythmTilesView): View? {
        for (i in 0 until rhythm.childCount) {
            val tile = rhythm.getChildAt(i) as? ViewGroup ?: continue
            val label = tile.getChildAt(0)
            if (label != null && label.visibility == View.VISIBLE) {
                return tile
            }
        }
        return null
    }

    private fun <T : View> findViewOfType(root: View, clazz: Class<T>): T? {
        if (clazz.isInstance(root)) return clazz.cast(root)
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val found = findViewOfType(root.getChildAt(i), clazz)
                if (found != null) return found
            }
        }
        return null
    }

    private fun findTextViewWithExactText(root: View, expectedText: String): TextView? {
        if (root is TextView && root.text?.toString() == expectedText) {
            return root
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val found = findTextViewWithExactText(root.getChildAt(i), expectedText)
                if (found != null) return found
            }
        }
        return null
    }

    private fun pollUntil(timeoutMs: Long, intervalMs: Long = 50L, condition: () -> Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            if (condition()) return true
            SystemClock.sleep(intervalMs)
        }
        return condition()
    }

    private companion object {
        const val ACTIVITY_TIMEOUT_MS = 8_000L
        const val CALLBACK_TIMEOUT_MS = 8_000L
    }
}
