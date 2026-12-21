package com.frogobox.urlads.internal.engine

import android.os.SystemClock

/**
 * Monotonic time source abstraction for deterministic unit testing.
 */
internal fun interface UrlAdsClock {
    fun elapsedRealtimeMillis(): Long
}

internal object SystemElapsedClock : UrlAdsClock {
    override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()
}
