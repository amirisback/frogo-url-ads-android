package com.frogobox.urlads.api

import android.content.Context
import com.frogobox.urlads.internal.lifecycle.UrlAdsRuntime
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig

/**
 * Primary static entry point for configuring and managing the URL-Based Interstitial Ads SDK.
 *
 * Call [initialize] once during application startup (or before creating/loading ads).
 * Supports both Kotlin DSL and Java [UrlAdsConfig.Builder].
 */
object UrlAdsSdk {

    @JvmStatic
    fun initialize(context: Context, config: UrlAdsConfig) {
        UrlAdsRuntime.initialize(context, config)
    }

    /** Kotlin DSL initializer. */
    fun initialize(context: Context, block: UrlAdsConfig.Builder.() -> Unit) {
        initialize(context, UrlAdsConfig.Builder().apply(block).build())
    }

    @JvmStatic
    fun isInitialized(): Boolean = UrlAdsRuntime.isInitialized()

    /**
     * Atomically replaces the active ad pool at runtime (e.g., after Firebase Remote Config fetch).
     * All items are sanitized through the active [UrlAdsConfig] security rules.
     */
    @JvmStatic
    fun updateSources(items: List<UrlAdItem>) {
        UrlAdsRuntime.updateSources(items)
    }

    @JvmStatic
    fun updateUrls(urls: List<String>) {
        updateSources(urls.map(UrlAdItem::fromUrl))
    }

    /** Resets in-memory session impression count and cooldown timer. */
    @JvmStatic
    fun resetSessionFrequencyCap() {
        UrlAdsRuntime.resetSessionFrequencyCap()
    }

    /** Returns the number of valid sanitized ad sources currently in the pool. */
    @JvmStatic
    fun getActiveSourceCount(): Int = UrlAdsRuntime.currentSanitizedPool().size

    /** Returns the number of impressions displayed during the current app session. */
    @JvmStatic
    fun getSessionImpressionCount(): Int = UrlAdsRuntime.frequencyCapManager.getImpressionsInSession()

    /** Returns remaining cooldown duration in milliseconds, or `0` if ready. */
    @JvmStatic
    fun getRemainingCooldownMillis(): Long {
        val config = UrlAdsRuntime.currentConfig() ?: return 0L
        return UrlAdsRuntime.frequencyCapManager.getRemainingCooldownMillis(config)
    }
}
