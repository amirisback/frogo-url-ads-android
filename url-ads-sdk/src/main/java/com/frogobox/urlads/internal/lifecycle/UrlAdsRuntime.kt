package com.frogobox.urlads.internal.lifecycle

import android.content.Context
import com.frogobox.urlads.internal.engine.AdRotationEngine
import com.frogobox.urlads.internal.engine.FrequencyCapManager
import com.frogobox.urlads.internal.engine.HttpPreflightProber
import com.frogobox.urlads.internal.engine.SystemElapsedClock
import com.frogobox.urlads.internal.engine.UrlPreflightProber
import com.frogobox.urlads.internal.security.UrlAdsLogger
import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Internal process-wide runtime container owned by [com.frogobox.urlads.api.UrlAdsSdk].
 * Retains only `applicationContext` (never an Activity) and thread-safe state.
 */
internal object UrlAdsRuntime {

    private val initializedFlag = AtomicBoolean(false)
    private val appContextRef = AtomicReference<Context?>(null)
    private val configRef = AtomicReference<UrlAdsConfig?>(null)
    private val sanitizedPoolRef = AtomicReference<List<UrlAdItem>>(emptyList())

    val rotationEngine = AdRotationEngine()
    val frequencyCapManager = FrequencyCapManager(SystemElapsedClock)
    val sessionRegistry = InterstitialSessionRegistry(SystemElapsedClock)

    @Volatile
    var preflightProber: UrlPreflightProber = HttpPreflightProber(SystemElapsedClock)

    val backgroundExecutor: ExecutorService = Executors.newFixedThreadPool(
        2,
        object : ThreadFactory {
            private val threadIndex = AtomicInteger(1)
            override fun newThread(r: Runnable): Thread =
                Thread(r, "url-ads-preflight-${threadIndex.getAndIncrement()}").apply {
                    isDaemon = true
                }
        }
    )

    val mediaExecutor: ExecutorService = Executors.newFixedThreadPool(
        2,
        object : ThreadFactory {
            private val threadIndex = AtomicInteger(1)
            override fun newThread(r: Runnable): Thread =
                Thread(r, "url-ads-media-${threadIndex.getAndIncrement()}").apply {
                    isDaemon = true
                }
        }
    )

    fun initialize(context: Context, config: UrlAdsConfig) {
        val appContext = context.applicationContext ?: context
        appContextRef.set(appContext)
        configRef.set(config)
        UrlAdsLogger.enabled = config.enableDebugLogging

        val sanitized = UrlSanitizer.sanitizeItems(config.adSources, config)
        sanitizedPoolRef.set(sanitized)
        rotationEngine.reset()
        initializedFlag.set(true)

        UrlAdsLogger.d(
            "UrlAdsSdk initialized: ${sanitized.size}/${config.adSources.size} valid sources, " +
                "strategy=${config.rotationStrategy}, delay=${config.defaultCloseDelaySeconds}s, " +
                "allowHttp=${config.allowHttp}"
        )
    }

    fun isInitialized(): Boolean = initializedFlag.get()

    fun currentConfig(): UrlAdsConfig? = configRef.get()

    fun currentSanitizedPool(): List<UrlAdItem> = sanitizedPoolRef.get()

    fun updateSources(items: List<UrlAdItem>) {
        val config = configRef.get() ?: return
        val sanitized = UrlSanitizer.sanitizeItems(items, config)
        sanitizedPoolRef.set(sanitized)
        rotationEngine.reset()
        UrlAdsLogger.d("Updated ad sources: ${sanitized.size}/${items.size} valid")
    }

    fun resetSessionFrequencyCap() {
        frequencyCapManager.reset()
    }

    internal fun resetForTesting() {
        initializedFlag.set(false)
        appContextRef.set(null)
        configRef.set(null)
        sanitizedPoolRef.set(emptyList())
        rotationEngine.reset()
        frequencyCapManager.reset()
        sessionRegistry.clearAll()
        preflightProber = HttpPreflightProber(SystemElapsedClock)
        UrlAdsLogger.enabled = false
    }
}
