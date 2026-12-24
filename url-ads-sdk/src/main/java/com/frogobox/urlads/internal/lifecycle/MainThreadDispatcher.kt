package com.frogobox.urlads.internal.lifecycle

import android.os.Handler
import android.os.Looper

/**
 * Posts all SDK callbacks cleanly onto the Android Main Looper to guarantee
 * thread safety and prevent re-entrant state corruption.
 */
internal object MainThreadDispatcher {

    @Volatile
    private var cachedHandler: Handler? = null

    fun post(action: () -> Unit) {
        val handler = resolveMainHandler()
        if (handler != null) {
            try {
                handler.post(action)
                return
            } catch (_: RuntimeException) {
                // Fallback for pure JVM unit test environments without Android Looper
            }
        }
        action()
    }

    private fun resolveMainHandler(): Handler? {
        cachedHandler?.let { return it }
        val looper = try {
            Looper.getMainLooper()
        } catch (_: RuntimeException) {
            null
        } ?: return null
        return try {
            Handler(looper).also { cachedHandler = it }
        } catch (_: RuntimeException) {
            null
        }
    }
}
