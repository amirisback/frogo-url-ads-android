package com.frogobox.urlads.internal.lifecycle

import android.os.Handler
import android.os.Looper

/**
 * Posts all SDK callbacks cleanly onto the Android Main Looper to guarantee
 * thread safety and prevent re-entrant state corruption.
 */
internal object MainThreadDispatcher {

    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }

    fun post(action: () -> Unit) {
        try {
            mainHandler.post(action)
        } catch (_: RuntimeException) {
            // Fallback for pure JVM unit test environments without Android Looper
            action()
        }
    }
}
