package com.frogobox.urlads.api

import android.app.Activity
import android.content.ContextWrapper
import com.frogobox.urlads.internal.engine.ProbeResult
import com.frogobox.urlads.internal.engine.UrlPreflightProber
import com.frogobox.urlads.internal.lifecycle.UrlAdsRuntime
import com.frogobox.urlads.model.UrlAdError
import com.frogobox.urlads.model.UrlAdErrorCode
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class UrlInterstitialAdTest {

    private val testContext = ContextWrapper(null)

    @Before
    fun setUp() {
        UrlAdsRuntime.resetForTesting()
    }

    @After
    fun tearDown() {
        UrlAdsRuntime.resetForTesting()
    }

    @Test
    fun loadBeforeInitializeFailsWithNotInitialized() {
        val ad = UrlInterstitialAd(testContext)
        val errorRef = AtomicReference<UrlAdError?>()

        ad.load(object : UrlInterstitialLoadCallback {
            override fun onAdLoaded(adItem: UrlAdItem) = Unit
            override fun onAdFailedToLoad(error: UrlAdError) {
                errorRef.set(error)
            }
        })

        assertFalse(ad.isReady)
        assertEquals(UrlAdErrorCode.NOT_INITIALIZED, errorRef.get()?.code)
    }

    @Test
    fun showWhenAlreadyShowingPreservesReadyAdState() {
        initializeWithStubProber(
            UrlPreflightProber { url, _ ->
                ProbeResult.Success(resolvedUrl = url, statusCode = 200, contentType = "text/html")
            }
        )

        val ad = UrlInterstitialAd(testContext)
        loadAndAwaitSuccess(ad)
        assertTrue(ad.isReady)

        // Simulate another interstitial currently displaying
        assertTrue(UrlAdsRuntime.sessionRegistry.tryAcquireDisplay())

        val errorRef = AtomicReference<UrlAdError?>()
        ad.show(Activity(), object : UrlInterstitialShowCallback {
            override fun onAdShowed(adItem: UrlAdItem) = Unit
            override fun onAdClicked(adItem: UrlAdItem, targetUrl: String) = Unit
            override fun onAdDismissed(adItem: UrlAdItem) = Unit
            override fun onAdError(adItem: UrlAdItem?, error: UrlAdError) {
                errorRef.set(error)
            }
        })

        assertEquals(UrlAdErrorCode.ALREADY_SHOWING, errorRef.get()?.code)
        assertTrue("Ready ad must NOT be lost on ALREADY_SHOWING", ad.isReady)

        ad.destroy()
        assertFalse("destroy() must clear ready state", ad.isReady)
    }

    @Test
    fun concurrentShowRacePreservesLosingReadyAd() {
        initializeWithStubProber(
            UrlPreflightProber { url, _ ->
                ProbeResult.Success(resolvedUrl = url, statusCode = 200, contentType = "text/html")
            }
        )

        val adA = UrlInterstitialAd(testContext)
        val adB = UrlInterstitialAd(testContext)
        loadAndAwaitSuccess(adA)
        loadAndAwaitSuccess(adB)
        assertTrue(adA.isReady)
        assertTrue(adB.isReady)

        val startGate = CountDownLatch(1)
        val doneGate = CountDownLatch(2)
        val alreadyShowingCount = AtomicInteger(0)
        val executor = Executors.newFixedThreadPool(2)
        try {
            listOf(adA, adB).forEach { candidate ->
                executor.submit {
                    try {
                        startGate.await(5, TimeUnit.SECONDS)
                        candidate.show(Activity(), object : UrlInterstitialShowCallback {
                            override fun onAdShowed(adItem: UrlAdItem) = Unit
                            override fun onAdClicked(adItem: UrlAdItem, targetUrl: String) = Unit
                            override fun onAdDismissed(adItem: UrlAdItem) = Unit
                            override fun onAdError(adItem: UrlAdItem?, error: UrlAdError) {
                                if (error.code == UrlAdErrorCode.ALREADY_SHOWING) {
                                    alreadyShowingCount.incrementAndGet()
                                }
                            }
                        })
                    } finally {
                        doneGate.countDown()
                    }
                }
            }
            startGate.countDown()
            assertTrue(doneGate.await(5, TimeUnit.SECONDS))
        } finally {
            executor.shutdownNow()
        }

        assertEquals("Exactly one concurrent show() must receive ALREADY_SHOWING", 1, alreadyShowingCount.get())
        assertEquals(
            "Exactly one ad must remain ready after concurrent show() race",
            1,
            listOf(adA.isReady, adB.isReady).count { it }
        )
    }

    @Test
    fun destroyCancelsInFlightLoadAndPreventsCallbacksAndShow() {
        val probeStarted = CountDownLatch(1)
        val releaseProbe = CountDownLatch(1)
        initializeWithStubProber(
            UrlPreflightProber { url, _ ->
                probeStarted.countDown()
                try {
                    releaseProbe.await(5, TimeUnit.SECONDS)
                } catch (_: InterruptedException) {
                    // Expected on cancellation
                }
                ProbeResult.Success(resolvedUrl = url, statusCode = 200, contentType = "text/html")
            }
        )

        val ad = UrlInterstitialAd(testContext)
        val loadedCount = AtomicInteger(0)
        ad.load(object : UrlInterstitialLoadCallback {
            override fun onAdLoaded(adItem: UrlAdItem) {
                loadedCount.incrementAndGet()
            }

            override fun onAdFailedToLoad(error: UrlAdError) = Unit
        })

        assertTrue(probeStarted.await(5, TimeUnit.SECONDS))
        ad.destroy()
        releaseProbe.countDown()

        assertFalse(ad.isReady)
        assertEquals(0, loadedCount.get())

        val showError = AtomicReference<UrlAdError?>()
        ad.show(Activity(), object : UrlInterstitialShowCallback {
            override fun onAdShowed(adItem: UrlAdItem) = Unit
            override fun onAdClicked(adItem: UrlAdItem, targetUrl: String) = Unit
            override fun onAdDismissed(adItem: UrlAdItem) = Unit
            override fun onAdError(adItem: UrlAdItem?, error: UrlAdError) {
                showError.set(error)
            }
        })
        assertEquals(UrlAdErrorCode.AD_NOT_READY, showError.get()?.code)
    }

    @Test
    fun loadDuringRunningLoadDeliversSameResultToBothCallbacks() {
        val probeStarted = CountDownLatch(1)
        val releaseProbe = CountDownLatch(1)
        val probeCount = AtomicInteger(0)
        initializeWithStubProber(
            UrlPreflightProber { url, _ ->
                probeCount.incrementAndGet()
                probeStarted.countDown()
                releaseProbe.await(5, TimeUnit.SECONDS)
                ProbeResult.Success(resolvedUrl = url, statusCode = 200, contentType = "text/html")
            }
        )

        val ad = UrlInterstitialAd(testContext)
        val loaded = CountDownLatch(2)
        val callback = object : UrlInterstitialLoadCallback {
            override fun onAdLoaded(adItem: UrlAdItem) = loaded.countDown()
            override fun onAdFailedToLoad(error: UrlAdError) = Unit
        }
        ad.load(callback)
        assertTrue(probeStarted.await(5, TimeUnit.SECONDS))
        ad.load(callback)
        releaseProbe.countDown()

        assertTrue("Both load() callers must be notified", loaded.await(5, TimeUnit.SECONDS))
        assertEquals("The second call must join the first load", 1, probeCount.get())
    }

    @Test
    fun loadJoinsRunningLoadEvenWhenSourcesWereCleared() {
        val probeStarted = CountDownLatch(1)
        val releaseProbe = CountDownLatch(1)
        initializeWithStubProber(
            UrlPreflightProber { url, _ ->
                probeStarted.countDown()
                releaseProbe.await(5, TimeUnit.SECONDS)
                ProbeResult.Success(resolvedUrl = url, statusCode = 200, contentType = "text/html")
            }
        )

        val ad = UrlInterstitialAd(testContext)
        val loaded = CountDownLatch(2)
        val callback = object : UrlInterstitialLoadCallback {
            override fun onAdLoaded(adItem: UrlAdItem) = loaded.countDown()
            override fun onAdFailedToLoad(error: UrlAdError) = Unit
        }
        ad.load(callback)
        assertTrue(probeStarted.await(5, TimeUnit.SECONDS))
        UrlAdsSdk.updateSources(emptyList())
        ad.load(callback)
        releaseProbe.countDown()

        assertTrue("Both load() callers must get the running load's result", loaded.await(5, TimeUnit.SECONDS))
    }

    private fun initializeWithStubProber(prober: UrlPreflightProber) {
        UrlAdsSdk.initialize(
            testContext,
            UrlAdsConfig.Builder()
                .urls(listOf("https://example.com/ad"))
                .build()
        )
        UrlAdsRuntime.preflightProber = prober
    }

    private fun loadAndAwaitSuccess(ad: UrlInterstitialAd) {
        val latch = CountDownLatch(1)
        val loadedItem = AtomicReference<UrlAdItem?>()
        ad.load(object : UrlInterstitialLoadCallback {
            override fun onAdLoaded(adItem: UrlAdItem) {
                loadedItem.set(adItem)
                latch.countDown()
            }

            override fun onAdFailedToLoad(error: UrlAdError) {
                latch.countDown()
            }
        })
        assertTrue("Timed out waiting for ad load", latch.await(5, TimeUnit.SECONDS))
        assertNotNull("Expected ad to load successfully", loadedItem.get())
    }
}
