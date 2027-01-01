package com.frogobox.urlads

import android.app.Instrumentation
import android.app.UiAutomation
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.frogobox.urlads.api.UrlAdsSdk
import com.frogobox.urlads.api.UrlInterstitialAd
import com.frogobox.urlads.api.UrlInterstitialLoadCallback
import com.frogobox.urlads.api.UrlInterstitialShowCallback
import com.frogobox.urlads.internal.engine.HostResolver
import com.frogobox.urlads.internal.engine.ProbeResult
import com.frogobox.urlads.internal.engine.UrlPreflightProber
import com.frogobox.urlads.internal.lifecycle.UrlAdsRuntime
import com.frogobox.urlads.internal.ui.AffiliateVariantRandomizer
import com.frogobox.urlads.internal.ui.CountdownCloseView
import com.frogobox.urlads.internal.ui.UrlInterstitialActivity
import com.frogobox.urlads.model.AdContentType
import com.frogobox.urlads.model.AffiliateMetadata
import com.frogobox.urlads.model.AffiliatePlatform
import com.frogobox.urlads.model.ClickBehavior
import com.frogobox.urlads.model.UrlAdError
import com.frogobox.urlads.model.UrlAdItem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Taps the close button with real touches that go through the system's input pipeline, so a view that
 * covers the button, a wrong position or a tap that reaches the ad below makes these tests fail.
 */
@RunWith(AndroidJUnit4::class)
class CloseButtonE2ETest {

    private lateinit var instrumentation: Instrumentation
    private val events = CopyOnWriteArrayList<String>()
    private val servers = mutableListOf<ServerSocket>()

    private val recordingCallback = object : UrlInterstitialShowCallback {
        override fun onAdShowed(adItem: UrlAdItem) { events += "showed" }
        override fun onAdClicked(adItem: UrlAdItem, targetUrl: String) { events += "clicked" }
        override fun onAdDismissed(adItem: UrlAdItem) { events += "dismissed" }
        override fun onAdError(adItem: UrlAdItem?, error: UrlAdError) { events += "error:${error.code}" }
    }

    @Before
    fun setUp() {
        instrumentation = InstrumentationRegistry.getInstrumentation()
        UrlAdsRuntime.resetForTesting()
        UrlAdsRuntime.hostResolver = HostResolver { true }
        UrlAdsRuntime.preflightProber = UrlPreflightProber { url, _ ->
            ProbeResult.Success(resolvedUrl = url, statusCode = 200, contentType = "text/html")
        }
    }

    @After
    fun tearDown() {
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0)
        instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)
        servers.forEach { it.close() }
        UrlAdsRuntime.resetForTesting()
    }

    @Test
    fun e2e_closeWorksOnEveryMarketplaceLayout() =
        checkEveryLayout("shopee", card("https://s.shopee.co.id/e2eClose", AffiliatePlatform.SHOPEE))

    @Test
    fun e2e_closeWorksOnEveryPlayStoreLayout() = checkEveryLayout(
        "playStore",
        card("https://play.google.com/store/apps/details?id=com.example.close", AffiliatePlatform.PLAY_STORE)
    )

    @Test
    fun e2e_closeWorksOnEverySocialLayout() =
        checkEveryLayout("social", card("https://www.instagram.com/e2eclose", AffiliatePlatform.INSTAGRAM))

    @Test
    fun e2e_closeWorksOnTikTokVideoCard() = checkLockedThenClosed(
        card("https://www.tiktok.com/@e2e/video/7000000000000000001", AffiliatePlatform.TIKTOK)
    )

    @Test
    fun e2e_closeWorksOnImageAd() = checkLockedThenClosed(
        UrlAdItem(
            url = "https://127.0.0.1:1/ad.png",
            clickUrl = "https://example.com/buy",
            durationSeconds = LOCK_SECONDS,
            contentType = AdContentType.IMAGE
        )
    )

    @Test
    fun e2e_closeStaysAboveAPageThatCoversTheWholeScreen() {
        val link = "<a href='/buy' style='position:fixed;top:0;left:0;width:100%;height:100%;z-index:2147483647'>x</a>"
        val item = page(servePage(link), seconds = LOCK_SECONDS)
        checkLockedThenClosed(item)

        // Shows that the injected touches are real: the same page does report a tap outside the button
        withInterstitial(item) { ad ->
            assertTrue("events=$events", pollUntil(TIMEOUT_MS) { isCloseReady(ad) })
            val root = ad.window.decorView
            tap(root.width / 2f, root.height / 2f)
            assertTrue("events=$events", pollUntil(TIMEOUT_MS) { "clicked" in events })
            tapClose(ad)
            assertTrue("events=$events", waitForDismissal())
        }
    }

    @Test
    fun e2e_closeUnlocksWhenThePageNeverAnswers() =
        withInterstitial(page(servePage("", delayMillis = 60_000L), seconds = 5)) { ad ->
            assertTrue("events=$events", pollUntil(4_500L) { isCloseReady(ad) })
            tapClose(ad)
            assertTrue("events=$events", waitForDismissal())
        }

    @Test
    fun e2e_bothCloseButtonsWorkOnTheErrorScreen() {
        val item = page("https://127.0.0.1:1/ad", seconds = 5)
        withInterstitial(item) { ad ->
            assertTrue("events=$events", pollUntil(TIMEOUT_MS) { events.any { it.startsWith("error") } })
            tapClose(ad)
            assertTrue("X, events=$events", waitForDismissal())
        }
        withInterstitial(item) { ad ->
            assertTrue("events=$events", pollUntil(TIMEOUT_MS) { events.any { it.startsWith("error") } })
            instrumentation.waitForIdleSync()
            val label = ad.getString(R.string.urlads_action_close)
            val button = ad.window.decorView.withDescendants().first { it is TextView && it.text.toString() == label }
            tapCenter(button)
            assertTrue("button, events=$events", waitForDismissal())
        }
    }

    @Test
    fun e2e_closeWorksAfterRotatingTheAd() {
        listOf(UiAutomation.ROTATION_FREEZE_90, UiAutomation.ROTATION_FREEZE_270).forEach { rotation ->
            instrumentation.uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0)
            withInterstitial(card("https://s.shopee.co.id/e2eRotate", AffiliatePlatform.SHOPEE)) { ad ->
                instrumentation.uiAutomation.setRotation(rotation)
                assertTrue("The ad did not rotate", pollUntil(TIMEOUT_MS) {
                    ad.window.decorView.run { width > height }
                })
                assertTrue("events=$events", pollUntil(TIMEOUT_MS) { isCloseReady(ad) })
                SystemClock.sleep(SETTLE_MS)
                tapClose(ad)
                assertTrue("rotation=$rotation events=$events", waitForDismissal())
            }
            assertEquals(listOf("showed", "dismissed"), events)
        }
    }

    @Test
    fun e2e_everyCornerOfTheCloseButtonReacts() {
        listOf(0.1f to 0.1f, 0.9f to 0.1f, 0.1f to 0.9f, 0.9f to 0.9f).forEach { (x, y) ->
            withInterstitial(card("https://s.shopee.co.id/e2eCorner", AffiliatePlatform.SHOPEE, seconds = 0)) { ad ->
                assertTrue(pollUntil(TIMEOUT_MS) { isCloseReady(ad) })
                tapInside(closeViewOf(ad), x, y)
                assertTrue("corner=$x,$y events=$events", waitForDismissal())
            }
            assertEquals(listOf("showed", "dismissed"), events)
        }
    }

    /** A close delay of 5 seconds is the most the SDK promises, also for a page that loads slowly. */
    @Test
    fun e2e_closeUnlocksWithinFiveSecondsOnASlowPage() =
        withInterstitial(page(servePage("slow", delayMillis = 2_500L), seconds = 5)) { ad ->
            val shownAt = SystemClock.elapsedRealtime()
            SystemClock.sleep(2_000L)
            val labelAfterTwoSeconds = closeViewOf(ad).contentDescription
            assertTrue("events=$events", pollUntil(TIMEOUT_MS) { isCloseReady(ad) })
            val waited = SystemClock.elapsedRealtime() - shownAt
            tapClose(ad)
            assertTrue("events=$events", waitForDismissal())
            assertTrue(
                "Close unlocked after $waited ms; after 2 s the button still said '$labelAfterTwoSeconds'",
                waited <= 5_500L
            )
        }

    private fun checkEveryLayout(pickerName: String, item: UrlAdItem) {
        val seen = mutableSetOf<Int>()
        var shows = 0
        while (seen.size < LAYOUT_COUNT && shows < MAX_SHOWS) {
            shows++
            checkLockedThenClosed(item) { seen += shownLayout(pickerName) }
        }
        assertEquals("Layouts seen in $shows shows: $seen", LAYOUT_COUNT, seen.size)
    }

    /** One tap while the countdown runs must do nothing, one tap after it must close the ad. */
    private fun checkLockedThenClosed(item: UrlAdItem, onShown: () -> Unit = {}) {
        var layout = ""
        withInterstitial(item) { ad ->
            onShown()
            layout = ad.window.decorView.withDescendants().count().toString()
            assertFalse("The countdown must run first", isCloseReady(ad))
            tapClose(ad)
            SystemClock.sleep(200L)
            assertFalse("views=$layout: a tap during the countdown closed the ad", ad.isFinishing)

            assertTrue("views=$layout events=$events", pollUntil(TIMEOUT_MS) { isCloseReady(ad) })
            tapClose(ad)
            assertTrue("views=$layout: tapping X did not close the ad, events=$events", waitForDismissal())
        }
        assertEquals("views=$layout", listOf("showed", "dismissed"), events)
    }

    /** The index of the random layout that the ad on screen uses. */
    private fun shownLayout(pickerName: String): Int {
        val picker = AffiliateVariantRandomizer::class.java.getDeclaredField(pickerName)
            .apply { isAccessible = true }
            .get(AffiliateVariantRandomizer)
        return requireNotNull(picker).javaClass.getDeclaredField("lastIndex")
            .apply { isAccessible = true }
            .getInt(picker)
    }

    private fun card(url: String, platform: AffiliatePlatform, seconds: Int = LOCK_SECONDS) = UrlAdItem(
        url = url,
        title = "Close button",
        durationSeconds = seconds,
        contentType = AdContentType.AFFILIATE_CARD,
        affiliate = AffiliateMetadata(platform = platform, price = "10000", shopName = "Shop")
    )

    private fun page(url: String, seconds: Int) =
        UrlAdItem(url = url, durationSeconds = seconds, contentType = AdContentType.WEB_PAGE)

    private fun withInterstitial(item: UrlAdItem, block: (UrlInterstitialActivity) -> Unit) {
        events.clear()
        UrlAdsSdk.initialize(instrumentation.targetContext) {
            adSources = listOf(item)
            clickBehavior = ClickBehavior.CALLBACK_ONLY
            allowHttp = true
        }
        val ad = UrlInterstitialAd(instrumentation.targetContext)
        val loaded = CountDownLatch(1)
        ad.load(object : UrlInterstitialLoadCallback {
            override fun onAdLoaded(adItem: UrlAdItem) = loaded.countDown()
            override fun onAdFailedToLoad(error: UrlAdError) { events += "load:${error.code}" }
        })
        assertTrue("events=$events", loaded.await(TIMEOUT_MS, TimeUnit.MILLISECONDS))

        val monitor = instrumentation.addMonitor(UrlInterstitialActivity::class.java.name, null, false)
        ActivityScenario.launch(TestHostActivity::class.java).use { scenario ->
            scenario.onActivity { ad.show(it, recordingCallback) }
            val interstitial = monitor.waitForActivityWithTimeout(TIMEOUT_MS) as UrlInterstitialActivity?
            instrumentation.removeMonitor(monitor)
            assertNotNull("The interstitial did not open", interstitial)
            assertTrue("The ad never got focus", pollUntil(TIMEOUT_MS) { interstitial!!.hasWindowFocus() })
            block(interstitial!!)
        }
        ad.destroy()
    }

    private fun closeViewOf(ad: UrlInterstitialActivity): CountdownCloseView =
        ad.window.decorView.withDescendants().filterIsInstance<CountdownCloseView>().first()

    private fun isCloseReady(ad: UrlInterstitialActivity): Boolean =
        closeViewOf(ad).contentDescription?.toString() == ad.getString(R.string.urlads_cd_close_ad)

    private fun waitForDismissal(): Boolean = pollUntil(TIMEOUT_MS) { "dismissed" in events }

    private fun tapClose(ad: UrlInterstitialActivity) = tapCenter(closeViewOf(ad))

    private fun tapCenter(view: View) = tapInside(view, 0.5f, 0.5f)

    private fun tapInside(view: View, xFraction: Float, yFraction: Float) {
        val origin = IntArray(2)
        instrumentation.runOnMainSync { view.getLocationOnScreen(origin) }
        tap(origin[0] + view.width * xFraction, origin[1] + view.height * yFraction)
    }

    private fun tap(x: Float, y: Float) {
        val downTime = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).forEach { action ->
            val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            assertTrue("The system refused the touch", instrumentation.uiAutomation.injectInputEvent(event, true))
            event.recycle()
            SystemClock.sleep(50L)
        }
    }

    /** Serves [body] as a page from this device and returns its address. */
    private fun servePage(body: String, delayMillis: Long = 0L): String {
        val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1")).also(servers::add)
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                thread(isDaemon = true) { runCatching { answer(client, body, delayMillis) } }
            }
        }
        return "http://127.0.0.1:${server.localPort}/ad"
    }

    private fun answer(client: Socket, body: String, delayMillis: Long) = client.use {
        val request = it.getInputStream().bufferedReader()
        while (!request.readLine().isNullOrEmpty()) Unit
        SystemClock.sleep(delayMillis)
        val html = "<!DOCTYPE html><html><body>$body</body></html>"
        val head = "HTTP/1.1 200 OK\r\nContent-Type: text/html\r\nContent-Length: ${html.length}\r\nConnection: close"
        it.getOutputStream().write("$head\r\n\r\n$html".toByteArray())
    }

    private companion object {
        const val TIMEOUT_MS = 15_000L
        const val SETTLE_MS = 1_000L
        const val LOCK_SECONDS = 3
        const val LAYOUT_COUNT = 5
        const val MAX_SHOWS = 40
    }
}
