package com.frogobox.urlads.internal.lifecycle

import com.frogobox.urlads.api.UrlInterstitialShowCallback
import com.frogobox.urlads.internal.engine.SystemElapsedClock
import com.frogobox.urlads.internal.engine.UrlAdsClock
import com.frogobox.urlads.model.AdContentType
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

internal class InterstitialSession(
    val token: String,
    val adItem: UrlAdItem,
    val resolvedUrl: String,
    val resolvedContentType: AdContentType,
    val configSnapshot: UrlAdsConfig,
    val showCallback: UrlInterstitialShowCallback?,
    val createdAtRealtimeMs: Long,
    val onShowedInternal: () -> Unit,
    val onDismissedInternal: () -> Unit
) {
    val attachedToActivity: AtomicBoolean = AtomicBoolean(false)
    val impressionDispatched: AtomicBoolean = AtomicBoolean(false)
    val dismissedDispatched: AtomicBoolean = AtomicBoolean(false)

    fun tryMarkImpressionDispatched(): Boolean = impressionDispatched.compareAndSet(false, true)

    fun tryMarkDismissedDispatched(): Boolean = dismissedDispatched.compareAndSet(false, true)
}

/**
 * In-memory registry handing off active interstitial sessions via opaque 36-byte UUID tokens
 * so Activities never receive raw URLs or retain leaked host callbacks.
 */
internal class InterstitialSessionRegistry(
    private val clock: UrlAdsClock = SystemElapsedClock,
    private val orphanTtlMillis: Long = DEFAULT_ORPHAN_TTL_MILLIS
) {
    private val sessions = ConcurrentHashMap<String, InterstitialSession>()
    private val activeDisplay = AtomicBoolean(false)

    /**
     * Whether an interstitial currently owns the display. Expired orphans are swept first, so a
     * launch the system silently blocked (e.g. from the background) cannot hold the display forever.
     */
    val isShowing: Boolean
        get() {
            sweepOrphans()
            return activeDisplay.get()
        }

    fun tryAcquireDisplay(): Boolean {
        sweepOrphans()
        return activeDisplay.compareAndSet(false, true)
    }

    fun releaseDisplay() {
        activeDisplay.set(false)
    }

    fun register(
        adItem: UrlAdItem,
        resolvedUrl: String,
        resolvedContentType: AdContentType,
        configSnapshot: UrlAdsConfig,
        showCallback: UrlInterstitialShowCallback?,
        onShowedInternal: () -> Unit = {},
        onDismissedInternal: () -> Unit = {}
    ): InterstitialSession {
        sweepOrphans()
        val token = UUID.randomUUID().toString()
        val session = InterstitialSession(
            token = token,
            adItem = adItem,
            resolvedUrl = resolvedUrl,
            resolvedContentType = resolvedContentType,
            configSnapshot = configSnapshot,
            showCallback = showCallback,
            createdAtRealtimeMs = clock.elapsedRealtimeMillis(),
            onShowedInternal = onShowedInternal,
            onDismissedInternal = onDismissedInternal
        )
        sessions[token] = session
        return session
    }

    fun get(token: String?): InterstitialSession? {
        if (token.isNullOrBlank()) return null
        return sessions[token]
    }

    fun markAttached(token: String?): InterstitialSession? {
        if (token.isNullOrBlank()) return null
        val session = sessions[token] ?: return null
        session.attachedToActivity.set(true)
        return session
    }

    fun remove(token: String?): InterstitialSession? {
        if (token.isNullOrBlank()) return null
        return sessions.remove(token)
    }

    fun sweepOrphans(): Int {
        val now = clock.elapsedRealtimeMillis()
        var removedCount = 0
        val iterator = sessions.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val session = entry.value
            val age = now - session.createdAtRealtimeMs
            if (!session.attachedToActivity.get() && age >= orphanTtlMillis) {
                iterator.remove()
                removedCount++
            }
        }
        if (removedCount > 0 && sessions.isEmpty()) {
            activeDisplay.set(false)
        }
        return removedCount
    }

    fun activeSessionCount(): Int = sessions.size

    fun clearAll() {
        sessions.clear()
        activeDisplay.set(false)
    }

    companion object {
        const val DEFAULT_ORPHAN_TTL_MILLIS: Long = 60_000L
    }
}
