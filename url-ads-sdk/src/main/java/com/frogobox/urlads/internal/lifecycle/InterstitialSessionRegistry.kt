package com.frogobox.urlads.internal.lifecycle

import com.frogobox.urlads.api.UrlInterstitialShowCallback
import com.frogobox.urlads.internal.engine.SystemElapsedClock
import com.frogobox.urlads.internal.engine.UrlAdsClock
import com.frogobox.urlads.model.AdContentType
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig
import java.util.UUID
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
    private val lock = Any()
    private val sessions = HashMap<String, InterstitialSession>()
    private var displayActive: Boolean = false
    private var displayAcquiredAtMs: Long? = null

    /**
     * Whether an interstitial currently owns the display. Expired orphans are swept first, so a
     * launch the system silently blocked (e.g. from the background) cannot hold the display forever.
     */
    val isShowing: Boolean
        get() = synchronized(lock) {
            sweepOrphansLocked()
            displayActive
        }

    fun tryAcquireDisplay(): Boolean = synchronized(lock) {
        sweepOrphansLocked()
        if (displayActive) return@synchronized false
        displayActive = true
        displayAcquiredAtMs = clock.elapsedRealtimeMillis()
        true
    }

    fun releaseDisplay() {
        synchronized(lock) {
            displayActive = false
            displayAcquiredAtMs = null
        }
    }

    fun register(
        adItem: UrlAdItem,
        resolvedUrl: String,
        resolvedContentType: AdContentType,
        configSnapshot: UrlAdsConfig,
        showCallback: UrlInterstitialShowCallback?,
        onShowedInternal: () -> Unit = {},
        onDismissedInternal: () -> Unit = {}
    ): InterstitialSession = synchronized(lock) {
        sweepOrphansLocked()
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
        displayAcquiredAtMs = null
        session
    }

    fun get(token: String?): InterstitialSession? {
        if (token.isNullOrBlank()) return null
        return synchronized(lock) { sessions[token] }
    }

    fun markAttached(token: String?): InterstitialSession? {
        if (token.isNullOrBlank()) return null
        return synchronized(lock) {
            val session = sessions[token] ?: return@synchronized null
            session.attachedToActivity.set(true)
            session
        }
    }

    fun remove(token: String?): InterstitialSession? {
        if (token.isNullOrBlank()) return null
        return synchronized(lock) { sessions.remove(token) }
    }

    fun sweepOrphans(): Int = synchronized(lock) {
        sweepOrphansLocked()
    }

    fun activeSessionCount(): Int = synchronized(lock) { sessions.size }

    fun clearAll() {
        synchronized(lock) {
            sessions.clear()
            displayActive = false
            displayAcquiredAtMs = null
        }
    }

    private fun sweepOrphansLocked(): Int {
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
        val pendingAcquiredAt = displayAcquiredAtMs
        val hasFreshPendingDisplay = pendingAcquiredAt != null && (now - pendingAcquiredAt) < orphanTtlMillis
        if (sessions.isEmpty() && !hasFreshPendingDisplay && (removedCount > 0 || pendingAcquiredAt != null)) {
            displayActive = false
            displayAcquiredAtMs = null
        }
        return removedCount
    }

    companion object {
        const val DEFAULT_ORPHAN_TTL_MILLIS: Long = 60_000L
    }
}
