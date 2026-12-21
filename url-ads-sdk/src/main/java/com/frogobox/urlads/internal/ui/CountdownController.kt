package com.frogobox.urlads.internal.ui

import android.os.Handler
import android.os.Looper
import com.frogobox.urlads.internal.engine.SystemElapsedClock
import com.frogobox.urlads.internal.engine.UrlAdsClock
import com.frogobox.urlads.model.UrlAdsConfig

/**
 * Minimal scheduler abstraction so [CountdownController] can be verified deterministically
 * on pure JVM unit tests without an Android Looper.
 */
internal interface CountdownScheduler {
    fun postDelayed(runnable: Runnable, delayMillis: Long)
    fun removeCallbacks(runnable: Runnable)
}

internal class MainHandlerCountdownScheduler : CountdownScheduler {
    private val handler = Handler(Looper.getMainLooper())

    override fun postDelayed(runnable: Runnable, delayMillis: Long) {
        handler.postDelayed(runnable, delayMillis)
    }

    override fun removeCallbacks(runnable: Runnable) {
        handler.removeCallbacks(runnable)
    }
}

/**
 * Pause/resume-aware countdown timer driven by monotonic [UrlAdsClock].
 * Preserves remaining duration across pauses and prevents premature unlock before [start]
 * or re-locking after [unlockImmediately].
 */
internal class CountdownController(
    private val onTick: (remainingMillis: Long, totalMillis: Long) -> Unit,
    private val onUnlocked: () -> Unit,
    private val clock: UrlAdsClock = SystemElapsedClock,
    private val scheduler: CountdownScheduler = MainHandlerCountdownScheduler()
) {
    private var totalMillis: Long = 0L
    private var remainingMillis: Long = 0L
    private var lastTickRealtimeMs: Long = 0L
    private var started: Boolean = false
    private var running: Boolean = false
    private var unlocked: Boolean = false

    val isUnlocked: Boolean
        get() = unlocked

    val isStarted: Boolean
        get() = started

    val isLocked: Boolean
        get() = !unlocked

    val remainingMillisSnapshot: Long
        get() {
            if (unlocked) return 0L
            if (!started) return totalMillis
            if (!running) return remainingMillis
            val elapsed = (clock.elapsedRealtimeMillis() - lastTickRealtimeMs).coerceAtLeast(0L)
            return (remainingMillis - elapsed).coerceAtLeast(0L)
        }

    val totalMillisSnapshot: Long
        get() = totalMillis

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!started || !running || unlocked) return
            val now = clock.elapsedRealtimeMillis()
            val elapsed = (now - lastTickRealtimeMs).coerceAtLeast(0L)
            lastTickRealtimeMs = now
            remainingMillis = (remainingMillis - elapsed).coerceAtLeast(0L)

            if (remainingMillis <= 0L) {
                unlockImmediately()
            } else {
                onTick(remainingMillis, totalMillis)
                scheduler.postDelayed(this, TICK_INTERVAL_MS)
            }
        }
    }

    fun start(delaySeconds: Int) {
        if (unlocked || started) return

        val clamped = delaySeconds.coerceIn(
            UrlAdsConfig.MIN_CLOSE_DELAY_SECONDS,
            UrlAdsConfig.MAX_CLOSE_DELAY_SECONDS
        )
        started = true
        totalMillis = clamped * 1_000L
        remainingMillis = totalMillis

        if (totalMillis <= 0L) {
            unlockImmediately()
            return
        }

        running = true
        lastTickRealtimeMs = clock.elapsedRealtimeMillis()
        onTick(remainingMillis, totalMillis)
        scheduler.removeCallbacks(tickRunnable)
        scheduler.postDelayed(tickRunnable, TICK_INTERVAL_MS)
    }

    fun pause() {
        if (!started || !running || unlocked) return
        val now = clock.elapsedRealtimeMillis()
        val elapsed = (now - lastTickRealtimeMs).coerceAtLeast(0L)
        remainingMillis = (remainingMillis - elapsed).coerceAtLeast(0L)
        running = false
        scheduler.removeCallbacks(tickRunnable)
    }

    fun resume() {
        if (!started || unlocked || running) return
        if (remainingMillis <= 0L) {
            unlockImmediately()
            return
        }
        running = true
        lastTickRealtimeMs = clock.elapsedRealtimeMillis()
        onTick(remainingMillis, totalMillis)
        scheduler.removeCallbacks(tickRunnable)
        scheduler.postDelayed(tickRunnable, TICK_INTERVAL_MS)
    }

    fun unlockImmediately() {
        if (unlocked) return
        unlocked = true
        running = false
        remainingMillis = 0L
        scheduler.removeCallbacks(tickRunnable)
        onUnlocked()
    }

    fun restoreState(
        savedRemainingMillis: Long,
        savedTotalMillis: Long,
        wasStarted: Boolean,
        wasUnlocked: Boolean
    ) {
        scheduler.removeCallbacks(tickRunnable)
        running = false
        totalMillis = savedTotalMillis.coerceAtLeast(0L)
        started = wasStarted

        if (wasUnlocked) {
            unlocked = true
            remainingMillis = 0L
            onUnlocked()
            return
        }

        if (wasStarted) {
            remainingMillis = savedRemainingMillis.coerceIn(0L, totalMillis)
            if (remainingMillis <= 0L) {
                unlockImmediately()
            } else {
                unlocked = false
                onTick(remainingMillis, totalMillis)
            }
        }
    }

    fun stop() {
        running = false
        scheduler.removeCallbacks(tickRunnable)
    }

    companion object {
        internal const val TICK_INTERVAL_MS = 50L
    }
}
