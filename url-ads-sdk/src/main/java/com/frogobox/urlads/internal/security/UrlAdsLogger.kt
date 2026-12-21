package com.frogobox.urlads.internal.security

import android.util.Log

internal object UrlAdsLogger {

    private const val TAG = "UrlAdsSdk"

    @Volatile
    var enabled: Boolean = false

    fun d(message: String) {
        if (!enabled) return
        try {
            Log.d(TAG, message)
        } catch (_: RuntimeException) {
            // Ignored in pure JVM unit test environments without Android Log stub
        }
    }

    fun w(message: String, throwable: Throwable? = null) {
        if (!enabled) return
        try {
            if (throwable != null) {
                Log.w(TAG, message, throwable)
            } else {
                Log.w(TAG, message)
            }
        } catch (_: RuntimeException) {
            // Ignored in pure JVM unit test environments
        }
    }
}
