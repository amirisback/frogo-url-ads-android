package com.frogobox.urlads.internal.lifecycle

import android.content.Context
import com.frogobox.urlads.internal.engine.AdRotationEngine
import com.frogobox.urlads.internal.engine.DnsHostResolver
import com.frogobox.urlads.internal.engine.FrequencyCapManager
import com.frogobox.urlads.internal.engine.HostResolver
import com.frogobox.urlads.internal.engine.HttpPreflightProber
import com.frogobox.urlads.internal.engine.OpenGraphMetadataFetcher
import com.frogobox.urlads.internal.engine.SystemElapsedClock
import com.frogobox.urlads.internal.engine.UrlPreflightProber
import com.frogobox.urlads.internal.security.UrlAdsLogger
import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.internal.ui.SafeImageLoader
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Internal process-wide runtime container owned by [com.frogobox.urlads.api.UrlAdsSdk].
 * Retains no Activity or Context references and exposes atomic config/pool snapshots.
 */
internal object UrlAdsRuntime {

    internal data class RuntimeState(
        val config: UrlAdsConfig,
        val sanitizedPool: List<UrlAdItem>
    )

    private val stateLock = Any()
    private val stateRef = AtomicReference<RuntimeState?>(null)

    val rotationEngine = AdRotationEngine()
    val frequencyCapManager = FrequencyCapManager(SystemElapsedClock)
    val sessionRegistry = InterstitialSessionRegistry(SystemElapsedClock)

    @Volatile
    var preflightProber: UrlPreflightProber = HttpPreflightProber(SystemElapsedClock)

    @Volatile
    var hostResolver: HostResolver = DnsHostResolver

    val backgroundExecutor: ExecutorService = Executors.newFixedThreadPool(
        2,
        createDaemonThreadFactory("url-ads-preflight-")
    )

    val mediaExecutor: ExecutorService = Executors.newFixedThreadPool(
        2,
        createDaemonThreadFactory("url-ads-media-")
    )

    fun initialize(context: Context, config: UrlAdsConfig) {
        // Resolve applicationContext to validate caller context without retaining any reference.
        context.applicationContext
        val sanitized = synchronized(stateLock) {
            UrlAdsLogger.enabled = config.enableDebugLogging
            val items = UrlSanitizer.sanitizeItems(config.adSources, config)
            stateRef.set(RuntimeState(config = config, sanitizedPool = items))
            rotationEngine.reset()
            OpenGraphMetadataFetcher.clearCache()
            SafeImageLoader.clearCache()
            items
        }

        UrlAdsLogger.d(
            "UrlAdsSdk initialized: ${sanitized.size}/${config.adSources.size} valid sources, " +
                "strategy=${config.rotationStrategy}, delay=${config.defaultCloseDelaySeconds}s, " +
                "allowHttp=${config.allowHttp}"
        )
    }

    fun isInitialized(): Boolean = stateRef.get() != null

    fun currentState(): RuntimeState? = stateRef.get()

    fun currentConfig(): UrlAdsConfig? = stateRef.get()?.config

    fun currentSanitizedPool(): List<UrlAdItem> = stateRef.get()?.sanitizedPool.orEmpty()

    fun updateSources(items: List<UrlAdItem>) {
        val sanitizedSize = synchronized(stateLock) {
            val current = stateRef.get() ?: return
            val sanitized = UrlSanitizer.sanitizeItems(items, current.config)
            stateRef.set(current.copy(sanitizedPool = sanitized))
            rotationEngine.reset()
            sanitized.size
        }
        UrlAdsLogger.d("Updated ad sources: $sanitizedSize/${items.size} valid")
    }

    fun resetSessionFrequencyCap() {
        frequencyCapManager.reset()
    }

    internal fun resetForTesting() {
        synchronized(stateLock) {
            stateRef.set(null)
            rotationEngine.reset()
            frequencyCapManager.reset()
            sessionRegistry.clearAll()
            OpenGraphMetadataFetcher.clearCache()
            SafeImageLoader.clearCache()
            preflightProber = HttpPreflightProber(SystemElapsedClock)
            hostResolver = DnsHostResolver
            UrlAdsLogger.enabled = false
        }
    }

    private fun createDaemonThreadFactory(namePrefix: String): ThreadFactory =
        object : ThreadFactory {
            private val threadIndex = AtomicInteger(1)
            override fun newThread(r: Runnable): Thread =
                Thread(r, "$namePrefix${threadIndex.getAndIncrement()}").apply {
                    isDaemon = true
                }
        }
}
