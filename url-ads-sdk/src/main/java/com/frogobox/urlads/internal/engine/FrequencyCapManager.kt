package com.frogobox.urlads.internal.engine

import com.frogobox.urlads.model.UrlAdsConfig

/**
 * Pure-Kotlin in-memory frequency cap and cooldown manager backed by a monotonic [UrlAdsClock].
 */
internal class FrequencyCapManager(
    private val clock: UrlAdsClock = SystemElapsedClock
) {
    private val lock = Any()
    private var impressionsInSession: Int = 0
    private var lastDismissedAtMs: Long? = null

    sealed class CheckResult {
        data object Allowed : CheckResult()
        data class Capped(
            val reason: String,
            val remainingCooldownMillis: Long
        ) : CheckResult()
    }

    fun checkEligibility(config: UrlAdsConfig): CheckResult = synchronized(lock) {
        val maxImpressions = config.maxImpressionsPerSession
        if (maxImpressions != null && impressionsInSession >= maxImpressions) {
            return CheckResult.Capped(
                reason = "Session impression limit reached ($impressionsInSession/$maxImpressions)",
                remainingCooldownMillis = 0L
            )
        }

        val cooldownSeconds = config.cooldownSeconds
        val dismissedAt = lastDismissedAtMs
        if (cooldownSeconds > 0 && dismissedAt != null) {
            val cooldownMillis = cooldownSeconds * 1_000L
            val elapsed = (clock.elapsedRealtimeMillis() - dismissedAt).coerceAtLeast(0L)
            if (elapsed < cooldownMillis) {
                val remaining = cooldownMillis - elapsed
                return CheckResult.Capped(
                    reason = "Cooldown active (${remaining}ms remaining)",
                    remainingCooldownMillis = remaining
                )
            }
        }

        CheckResult.Allowed
    }

    fun recordImpression() = synchronized(lock) {
        impressionsInSession += 1
    }

    fun recordDismissal() = synchronized(lock) {
        lastDismissedAtMs = clock.elapsedRealtimeMillis()
    }

    fun getImpressionsInSession(): Int = synchronized(lock) {
        impressionsInSession
    }

    fun getRemainingCooldownMillis(config: UrlAdsConfig): Long = synchronized(lock) {
        val cooldownSeconds = config.cooldownSeconds
        val dismissedAt = lastDismissedAtMs ?: return 0L
        if (cooldownSeconds <= 0) return 0L
        val cooldownMillis = cooldownSeconds * 1_000L
        val elapsed = (clock.elapsedRealtimeMillis() - dismissedAt).coerceAtLeast(0L)
        (cooldownMillis - elapsed).coerceAtLeast(0L)
    }

    fun reset() = synchronized(lock) {
        impressionsInSession = 0
        lastDismissedAtMs = null
    }
}
