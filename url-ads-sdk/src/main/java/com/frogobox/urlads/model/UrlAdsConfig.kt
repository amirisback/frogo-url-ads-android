package com.frogobox.urlads.model

import java.util.Collections
import java.util.Locale

/**
 * Immutable SDK configuration produced via Kotlin DSL (`UrlAdsSdk.initialize(context) { ... }`)
 * or Java [Builder].
 *
 * Enforces Play Store Better Ads compliance by clamping [defaultCloseDelaySeconds] to `0..5` seconds
 * and defaults to HTTPS-only (`allowHttp = false`).
 */
class UrlAdsConfig private constructor(
    val adSources: List<UrlAdItem>,
    val rotationStrategy: RotationStrategy,
    val defaultCloseDelaySeconds: Int,
    val loadTimeoutMillis: Long,
    val maxFallbackAttempts: Int,
    val cooldownSeconds: Int,
    val maxImpressionsPerSession: Int?,
    val allowHttp: Boolean,
    val clickBehavior: ClickBehavior,
    val allowedDomains: Set<String>,
    val blockedDomains: Set<String>,
    val enableDebugLogging: Boolean
) {

    /**
     * Resolves the effective close delay for a given [item], strictly clamped to `0..5` seconds.
     */
    fun resolveCloseDelaySeconds(item: UrlAdItem): Int {
        val requested = item.durationSeconds ?: defaultCloseDelaySeconds
        return requested.coerceIn(MIN_CLOSE_DELAY_SECONDS, MAX_CLOSE_DELAY_SECONDS)
    }

    /**
     * Resolves the effective click behavior for [item].
     */
    fun resolveClickBehavior(item: UrlAdItem): ClickBehavior =
        item.clickBehavior ?: clickBehavior

    /**
     * Dual Kotlin DSL & Java fluent Builder for [UrlAdsConfig].
     */
    class Builder {
        var adSources: List<UrlAdItem> = emptyList()
        var urls: List<String> = emptyList()
        var rotationStrategy: RotationStrategy = RotationStrategy.SEQUENTIAL
        var defaultCloseDelaySeconds: Int = DEFAULT_CLOSE_DELAY_SECONDS
        var loadTimeoutMillis: Long = DEFAULT_LOAD_TIMEOUT_MILLIS
        var maxFallbackAttempts: Int = DEFAULT_MAX_FALLBACK_ATTEMPTS
        var cooldownSeconds: Int = 0
        var maxImpressionsPerSession: Int? = null
        var allowHttp: Boolean = false
        var clickBehavior: ClickBehavior = ClickBehavior.EXTERNAL_BROWSER
        var allowedDomains: Set<String> = emptySet()
        var blockedDomains: Set<String> = emptySet()
        var enableDebugLogging: Boolean = false

        fun adSources(items: List<UrlAdItem>) = apply { this.adSources = items }
        fun urls(urls: List<String>) = apply { this.urls = urls }
        fun rotationStrategy(strategy: RotationStrategy) = apply { this.rotationStrategy = strategy }
        fun defaultCloseDelaySeconds(seconds: Int) = apply { this.defaultCloseDelaySeconds = seconds }
        fun loadTimeoutMillis(millis: Long) = apply { this.loadTimeoutMillis = millis }
        fun maxFallbackAttempts(attempts: Int) = apply { this.maxFallbackAttempts = attempts }
        fun cooldownSeconds(seconds: Int) = apply { this.cooldownSeconds = seconds }
        fun maxImpressionsPerSession(max: Int?) = apply { this.maxImpressionsPerSession = max }
        fun allowHttp(allow: Boolean) = apply { this.allowHttp = allow }
        fun clickBehavior(behavior: ClickBehavior) = apply { this.clickBehavior = behavior }
        fun allowedDomains(domains: Set<String>) = apply { this.allowedDomains = domains }
        fun blockedDomains(domains: Set<String>) = apply { this.blockedDomains = domains }
        fun enableDebugLogging(enable: Boolean) = apply { this.enableDebugLogging = enable }

        fun build(): UrlAdsConfig {
            val mergedItems = buildList {
                adSources.forEach { item ->
                    add(item.copy(weight = item.effectiveWeight))
                }
                urls.forEach { rawUrl ->
                    add(UrlAdItem.fromUrl(rawUrl))
                }
            }
            return UrlAdsConfig(
                adSources = mergedItems.toList(),
                rotationStrategy = rotationStrategy,
                defaultCloseDelaySeconds = defaultCloseDelaySeconds.coerceIn(
                    MIN_CLOSE_DELAY_SECONDS,
                    MAX_CLOSE_DELAY_SECONDS
                ),
                loadTimeoutMillis = loadTimeoutMillis.coerceIn(
                    MIN_LOAD_TIMEOUT_MILLIS,
                    MAX_LOAD_TIMEOUT_MILLIS
                ),
                maxFallbackAttempts = maxFallbackAttempts.coerceIn(
                    MIN_FALLBACK_ATTEMPTS,
                    MAX_FALLBACK_ATTEMPTS
                ),
                cooldownSeconds = cooldownSeconds.coerceAtLeast(0),
                maxImpressionsPerSession = maxImpressionsPerSession?.takeIf { it > 0 },
                allowHttp = allowHttp,
                clickBehavior = clickBehavior,
                allowedDomains = normalizeDomains(allowedDomains),
                blockedDomains = normalizeDomains(blockedDomains),
                enableDebugLogging = enableDebugLogging
            )
        }
    }

    companion object {
        const val MIN_CLOSE_DELAY_SECONDS: Int = 0
        const val MAX_CLOSE_DELAY_SECONDS: Int = 5
        const val DEFAULT_CLOSE_DELAY_SECONDS: Int = 3

        const val MIN_LOAD_TIMEOUT_MILLIS: Long = 3_000L
        const val MAX_LOAD_TIMEOUT_MILLIS: Long = 30_000L
        const val DEFAULT_LOAD_TIMEOUT_MILLIS: Long = 10_000L

        const val MIN_FALLBACK_ATTEMPTS: Int = 0
        const val MAX_FALLBACK_ATTEMPTS: Int = 5
        const val DEFAULT_MAX_FALLBACK_ATTEMPTS: Int = 2

        internal fun normalizeDomains(domains: Set<String>): Set<String> =
            Collections.unmodifiableSet(
                domains.mapNotNullTo(LinkedHashSet()) { raw ->
                    raw.trim()
                        .lowercase(Locale.ROOT)
                        .removePrefix("*.")
                        .trimStart('.')
                        .trimEnd('.')
                        .takeIf { it.isNotEmpty() }
                }
            )
    }
}
