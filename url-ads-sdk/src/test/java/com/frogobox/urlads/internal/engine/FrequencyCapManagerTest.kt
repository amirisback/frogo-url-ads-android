package com.frogobox.urlads.internal.engine

import com.frogobox.urlads.model.UrlAdsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrequencyCapManagerTest {

    private class FakeClock(var nowMs: Long = 1_000L) : UrlAdsClock {
        override fun elapsedRealtimeMillis(): Long = nowMs
        fun advanceBy(millis: Long) {
            nowMs += millis
        }
    }

    @Test
    fun enforcesExactCooldownBoundaryAndMaxImpressionsPerSession() {
        val clock = FakeClock(nowMs = 10_000L)
        val manager = FrequencyCapManager(clock)
        val config = UrlAdsConfig.Builder()
            .cooldownSeconds(60)
            .maxImpressionsPerSession(2)
            .build()

        // Initially allowed
        assertEquals(FrequencyCapManager.CheckResult.Allowed, manager.checkEligibility(config))

        // First impression shown & dismissed at t=0
        manager.recordImpression()
        manager.recordDismissal()
        assertEquals(1, manager.getImpressionsInSession())

        // At t=20s -> capped with 40s remaining
        clock.advanceBy(20_000L)
        val checkAt20s = manager.checkEligibility(config)
        assertTrue(checkAt20s is FrequencyCapManager.CheckResult.Capped)
        assertEquals(40_000L, manager.getRemainingCooldownMillis(config))

        // At t=59.999s -> still capped (1ms remaining)
        clock.advanceBy(39_999L)
        val checkAt59999 = manager.checkEligibility(config)
        assertTrue(checkAt59999 is FrequencyCapManager.CheckResult.Capped)
        assertEquals(1L, manager.getRemainingCooldownMillis(config))

        // At t=60.000s -> allowed
        clock.advanceBy(1L)
        assertEquals(FrequencyCapManager.CheckResult.Allowed, manager.checkEligibility(config))
        assertEquals(0L, manager.getRemainingCooldownMillis(config))

        // Second impression shown & dismissed
        manager.recordImpression()
        manager.recordDismissal()
        assertEquals(2, manager.getImpressionsInSession())

        // Even after cooldown elapses, 3rd impression is blocked by session cap
        clock.advanceBy(120_000L)
        val checkThird = manager.checkEligibility(config)
        assertTrue(checkThird is FrequencyCapManager.CheckResult.Capped)
    }

    @Test
    fun unlimitedWhenMaxImpressionsNullOrZeroAndCooldownZero() {
        val clock = FakeClock()
        val manager = FrequencyCapManager(clock)
        val config = UrlAdsConfig.Builder()
            .cooldownSeconds(0)
            .maxImpressionsPerSession(0)
            .build()

        repeat(20) {
            assertEquals(FrequencyCapManager.CheckResult.Allowed, manager.checkEligibility(config))
            manager.recordImpression()
            manager.recordDismissal()
        }
        assertEquals(20, manager.getImpressionsInSession())
    }

    @Test
    fun resetClearsImpressionsAndCooldown() {
        val clock = FakeClock(nowMs = 5_000L)
        val manager = FrequencyCapManager(clock)
        val config = UrlAdsConfig.Builder()
            .cooldownSeconds(60)
            .maxImpressionsPerSession(1)
            .build()

        manager.recordImpression()
        manager.recordDismissal()
        assertTrue(manager.checkEligibility(config) is FrequencyCapManager.CheckResult.Capped)

        manager.reset()
        assertEquals(0, manager.getImpressionsInSession())
        assertEquals(0L, manager.getRemainingCooldownMillis(config))
        assertEquals(FrequencyCapManager.CheckResult.Allowed, manager.checkEligibility(config))
    }
}
