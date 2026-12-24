package com.frogobox.urlads.internal.lifecycle

import com.frogobox.urlads.internal.engine.UrlAdsClock
import com.frogobox.urlads.model.AdContentType
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InterstitialSessionRegistryTest {

    private class FakeClock(var nowMs: Long = 1_000L) : UrlAdsClock {
        override fun elapsedRealtimeMillis(): Long = nowMs
    }

    private val sampleItem = UrlAdItem(id = "ad-1", url = "https://example.com/ad")
    private val sampleConfig = UrlAdsConfig.Builder().build()

    @Test
    fun registersRetrievesMarksAttachedAndRemovesSessions() {
        val clock = FakeClock()
        val registry = InterstitialSessionRegistry(clock)

        assertTrue(registry.tryAcquireDisplay())
        assertFalse("Second concurrent display acquisition must fail", registry.tryAcquireDisplay())
        assertTrue(registry.isShowing)

        val session = registry.register(
            adItem = sampleItem,
            resolvedUrl = sampleItem.url,
            resolvedContentType = AdContentType.WEB_PAGE,
            configSnapshot = sampleConfig,
            showCallback = null
        )

        assertEquals(1, registry.activeSessionCount())
        assertNotNull(registry.get(session.token))
        assertFalse(session.attachedToActivity.get())

        val attached = registry.markAttached(session.token)
        assertNotNull(attached)
        assertTrue(session.attachedToActivity.get())

        assertNull(registry.get(null))
        assertNull(registry.get(""))
        assertNull(registry.get("non-existent-token"))

        registry.remove(session.token)
        registry.releaseDisplay()
        assertEquals(0, registry.activeSessionCount())
        assertFalse(registry.isShowing)
    }

    @Test
    fun isShowingReleasesDisplayHeldByLaunchThatNeverAttached() {
        val clock = FakeClock(nowMs = 10_000L)
        val registry = InterstitialSessionRegistry(clock, orphanTtlMillis = 60_000L)

        assertTrue(registry.tryAcquireDisplay())
        registry.register(
            adItem = sampleItem,
            resolvedUrl = sampleItem.url,
            resolvedContentType = AdContentType.WEB_PAGE,
            configSnapshot = sampleConfig,
            showCallback = null
        )

        clock.nowMs += 59_999L
        assertTrue(registry.isShowing)

        // No explicit sweepOrphans(): show() only consults isShowing before giving up
        clock.nowMs += 1L
        assertFalse(registry.isShowing)
        assertTrue(registry.tryAcquireDisplay())
    }

    @Test
    fun sweepsUnattachedOrphanSessionsAfterTtlWithoutAffectingAttachedSessions() {
        val clock = FakeClock(nowMs = 10_000L)
        val registry = InterstitialSessionRegistry(clock, orphanTtlMillis = 60_000L)

        assertTrue(registry.tryAcquireDisplay())
        val orphanSession = registry.register(
            adItem = sampleItem,
            resolvedUrl = sampleItem.url,
            resolvedContentType = AdContentType.WEB_PAGE,
            configSnapshot = sampleConfig,
            showCallback = null
        )

        // Not expired yet at +59.999s
        clock.nowMs += 59_999L
        assertEquals(0, registry.sweepOrphans())
        assertNotNull(registry.get(orphanSession.token))

        // Expired at +60.000s -> swept and display flag released
        clock.nowMs += 1L
        assertEquals(1, registry.sweepOrphans())
        assertNull(registry.get(orphanSession.token))
        assertFalse(registry.isShowing)

        // Attached session is NOT swept even past TTL
        assertTrue(registry.tryAcquireDisplay())
        val attachedSession = registry.register(
            adItem = sampleItem,
            resolvedUrl = sampleItem.url,
            resolvedContentType = AdContentType.WEB_PAGE,
            configSnapshot = sampleConfig,
            showCallback = null
        )
        registry.markAttached(attachedSession.token)
        clock.nowMs += 120_000L
        assertEquals(0, registry.sweepOrphans())
        assertNotNull(registry.get(attachedSession.token))
    }

    @Test
    fun sweepOrphansDoesNotReleaseFreshPendingDisplayBeforeRegister() {
        val clock = FakeClock(nowMs = 1_000L)
        val registry = InterstitialSessionRegistry(clock, orphanTtlMillis = 60_000L)

        // Register an orphan session at t=1_000 without attaching
        val oldOrphan = registry.register(
            adItem = sampleItem,
            resolvedUrl = sampleItem.url,
            resolvedContentType = AdContentType.WEB_PAGE,
            configSnapshot = sampleConfig,
            showCallback = null
        )

        // Another caller acquires display right before orphan expires, then orphan ages past TTL
        clock.nowMs = 59_500L
        assertTrue(registry.tryAcquireDisplay())
        clock.nowMs = 61_500L

        // Sweeping removes the stale orphan, but MUST keep displayActive = true for the fresh acquisition
        assertEquals(1, registry.sweepOrphans())
        assertNull(registry.get(oldOrphan.token))
        assertTrue("Fresh pending display acquisition must not be cleared by sweepOrphans", registry.isShowing)

        // If the pending display is permanently abandoned past TTL without register(), sweep recovers it
        clock.nowMs += 60_000L
        assertEquals(0, registry.sweepOrphans())
        assertFalse("Abandoned pending display acquisition should recover after TTL", registry.isShowing)
    }
}
