package com.frogobox.urlads.internal.ui

import com.frogobox.urlads.internal.engine.UrlAdsClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CountdownControllerTest {

    private class FakeClock(var nowMs: Long = 1_000L) : UrlAdsClock {
        override fun elapsedRealtimeMillis(): Long = nowMs
        fun advanceBy(millis: Long) {
            nowMs += millis
        }
    }

    private class FakeScheduler : CountdownScheduler {
        var pendingRunnable: Runnable? = null
        var lastDelayMs: Long = -1L

        override fun postDelayed(runnable: Runnable, delayMillis: Long) {
            pendingRunnable = runnable
            lastDelayMs = delayMillis
        }

        override fun removeCallbacks(runnable: Runnable) {
            if (pendingRunnable === runnable) {
                pendingRunnable = null
            }
        }

        fun runNextTick() {
            val r = pendingRunnable ?: return
            pendingRunnable = null
            r.run()
        }
    }

    @Test
    fun resumeBeforeStartIsNoOpAndDoesNotUnlock() {
        val clock = FakeClock()
        val scheduler = FakeScheduler()
        var unlockCount = 0
        var tickCount = 0

        val controller = CountdownController(
            onTick = { _, _ -> tickCount++ },
            onUnlocked = { unlockCount++ },
            clock = clock,
            scheduler = scheduler
        )

        // Simulates Activity.onResume() firing before WebView.onPageFinished() calls start()
        controller.resume()

        assertFalse("resume() before start() must NOT unlock Close button", controller.isUnlocked)
        assertTrue("Controller must remain locked while loading before start()", controller.isLocked)
        assertEquals(0, unlockCount)
        assertEquals(0, tickCount)
    }

    @Test
    fun escapeHatchUnlockIsNotReLockedBySubsequentStart() {
        val clock = FakeClock()
        val scheduler = FakeScheduler()
        var unlockCount = 0
        var tickCount = 0

        val controller = CountdownController(
            onTick = { _, _ -> tickCount++ },
            onUnlocked = { unlockCount++ },
            clock = clock,
            scheduler = scheduler
        )

        // Loading stalls > 3s -> escape hatch unlocks Close button
        controller.unlockImmediately()
        assertTrue(controller.isUnlocked)
        assertFalse(controller.isLocked)
        assertEquals(1, unlockCount)

        // Slow page eventually finishes and calls start(3) -> MUST NOT re-lock!
        controller.start(3)
        controller.resume()

        assertTrue(controller.isUnlocked)
        assertFalse(controller.isLocked)
        assertEquals(1, unlockCount)
        assertEquals(0, tickCount)
    }

    @Test
    fun pauseAndResumePreservesRemainingTimeAndUnlocksAtZero() {
        val clock = FakeClock(nowMs = 10_000L)
        val scheduler = FakeScheduler()
        val ticks = mutableListOf<Long>()
        var unlockCount = 0

        val controller = CountdownController(
            onTick = { remaining, _ -> ticks.add(remaining) },
            onUnlocked = { unlockCount++ },
            clock = clock,
            scheduler = scheduler
        )

        controller.start(3)
        assertTrue(controller.isLocked)
        assertEquals(3_000L, ticks.last())

        // Advance 1200ms then pause (user minimizes app)
        clock.advanceBy(1_200L)
        controller.pause()
        assertEquals(0, unlockCount)

        // 10 seconds pass while app is paused -> MUST NOT drain countdown
        clock.advanceBy(10_000L)
        controller.resume()
        assertTrue(controller.isLocked)
        assertEquals(1_800L, ticks.last())

        // Advance 1800ms and tick -> unlocks cleanly
        clock.advanceBy(1_800L)
        scheduler.runNextTick()

        assertTrue(controller.isUnlocked)
        assertFalse(controller.isLocked)
        assertEquals(1, unlockCount)
    }

    @Test
    fun zeroDelayUnlocksImmediately() {
        val clock = FakeClock()
        val scheduler = FakeScheduler()
        var unlockCount = 0

        val controller = CountdownController(
            onTick = { _, _ -> },
            onUnlocked = { unlockCount++ },
            clock = clock,
            scheduler = scheduler
        )

        controller.start(0)

        assertTrue(controller.isUnlocked)
        assertFalse(controller.isLocked)
        assertEquals(1, unlockCount)
    }

    @Test
    fun clampsDelayAboveFiveSecondsToFiveSeconds() {
        val clock = FakeClock()
        val scheduler = FakeScheduler()
        var recordedTotal = -1L

        val controller = CountdownController(
            onTick = { _, total -> recordedTotal = total },
            onUnlocked = {},
            clock = clock,
            scheduler = scheduler
        )

        controller.start(15)
        assertEquals(5_000L, recordedTotal)
    }

    @Test
    fun restoreStateResumesRemainingCountdownWithoutResetting() {
        val clock = FakeClock(nowMs = 5_000L)
        val scheduler = FakeScheduler()
        val ticks = mutableListOf<Long>()
        var unlockCount = 0

        val restored = CountdownController(
            onTick = { remaining, _ -> ticks.add(remaining) },
            onUnlocked = { unlockCount++ },
            clock = clock,
            scheduler = scheduler
        )

        restored.restoreState(
            savedRemainingMillis = 1_400L,
            savedTotalMillis = 4_000L,
            wasStarted = true,
            wasUnlocked = false
        )

        assertTrue(restored.isStarted)
        assertTrue(restored.isLocked)
        assertEquals(1_400L, ticks.last())

        // Subsequent start() must NOT reset restored remaining duration
        restored.start(4)
        assertEquals(1_400L, restored.remainingMillisSnapshot)

        restored.resume()
        clock.advanceBy(1_400L)
        scheduler.runNextTick()

        assertTrue(restored.isUnlocked)
        assertEquals(1, unlockCount)
    }

    @Test
    fun restoreStatePreservesUnlockedStateAcrossRecreation() {
        val clock = FakeClock()
        val scheduler = FakeScheduler()
        var unlockCount = 0

        val restored = CountdownController(
            onTick = { _, _ -> },
            onUnlocked = { unlockCount++ },
            clock = clock,
            scheduler = scheduler
        )

        restored.restoreState(
            savedRemainingMillis = 0L,
            savedTotalMillis = 3_000L,
            wasStarted = true,
            wasUnlocked = true
        )

        assertTrue(restored.isUnlocked)
        assertFalse(restored.isLocked)
        assertEquals(1, unlockCount)

        restored.start(3)
        restored.resume()
        assertTrue(restored.isUnlocked)
        assertEquals(1, unlockCount)
    }
}
