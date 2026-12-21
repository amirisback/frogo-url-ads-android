package com.frogobox.urlads.internal.engine

import com.frogobox.urlads.internal.security.UrlAdsLogger
import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.model.AdContentType
import com.frogobox.urlads.model.UrlAdError
import com.frogobox.urlads.model.UrlAdErrorCode
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig

internal data class PreparedAd(
    val adItem: UrlAdItem,
    val resolvedUrl: String,
    val resolvedContentType: AdContentType
)

internal sealed class LoadOutcome {
    data class Loaded(val preparedAd: PreparedAd) : LoadOutcome()
    data class Failed(val error: UrlAdError) : LoadOutcome()
    data object Cancelled : LoadOutcome()
}

/**
 * Pure-Kotlin coordinator pairing [AdRotationEngine] with [UrlPreflightProber]
 * to perform non-repeating fallback retries up to [UrlAdsConfig.maxFallbackAttempts].
 */
internal class FallbackLoadCoordinator(
    private val rotationEngine: AdRotationEngine,
    private val prober: UrlPreflightProber
) {

    fun executeLoad(
        pool: List<UrlAdItem>,
        config: UrlAdsConfig,
        isCancelled: () -> Boolean = { false }
    ): LoadOutcome {
        if (pool.isEmpty()) {
            return LoadOutcome.Failed(
                UrlAdError(
                    code = UrlAdErrorCode.EMPTY_OR_INVALID_SOURCES,
                    message = "No valid ad URLs available in the source pool"
                )
            )
        }

        val maxAttempts = 1 + config.maxFallbackAttempts
        val triedIds = LinkedHashSet<String>()
        val failures = mutableListOf<ProbeResult.Failure>()

        for (attempt in 1..maxAttempts) {
            if (isCancelled()) return LoadOutcome.Cancelled

            val candidate = rotationEngine.selectNext(
                items = pool,
                strategy = config.rotationStrategy,
                excludeIds = triedIds
            ) ?: break

            triedIds.add(candidate.id)
            UrlAdsLogger.d(
                "Attempt $attempt/$maxAttempts probing id=${candidate.id} " +
                    "url=${UrlSanitizer.redactForLogging(candidate.url)}"
            )

            when (val result = prober.probe(candidate.url, config)) {
                is ProbeResult.Success -> {
                    if (isCancelled()) return LoadOutcome.Cancelled
                    val resolvedType = resolveContentType(
                        declaredType = candidate.contentType,
                        resolvedUrl = result.resolvedUrl,
                        httpContentType = result.contentType
                    )
                    return LoadOutcome.Loaded(
                        PreparedAd(
                            adItem = candidate,
                            resolvedUrl = result.resolvedUrl,
                            resolvedContentType = resolvedType
                        )
                    )
                }

                is ProbeResult.Failure -> {
                    if (isCancelled()) return LoadOutcome.Cancelled
                    UrlAdsLogger.w(
                        "Attempt $attempt failed for id=${candidate.id}: " +
                            "[${result.errorCode}] ${result.message}",
                        result.cause
                    )
                    failures.add(result)
                }
            }
        }

        if (isCancelled()) return LoadOutcome.Cancelled

        if (failures.isEmpty()) {
            return LoadOutcome.Failed(
                UrlAdError(
                    code = UrlAdErrorCode.EMPTY_OR_INVALID_SOURCES,
                    message = "No eligible ad candidates available"
                )
            )
        }

        val lastFailure = failures.last()
        val finalCode = when {
            failures.size == 1 && lastFailure.errorCode == UrlAdErrorCode.LOAD_TIMEOUT ->
                UrlAdErrorCode.LOAD_TIMEOUT

            failures.all { it.errorCode == UrlAdErrorCode.NETWORK_UNAVAILABLE } ->
                UrlAdErrorCode.NETWORK_UNAVAILABLE

            failures.size > 1 || config.maxFallbackAttempts > 0 ->
                UrlAdErrorCode.ALL_FALLBACKS_FAILED

            else -> lastFailure.errorCode
        }

        return LoadOutcome.Failed(
            UrlAdError(
                code = finalCode,
                message = "Failed to load ad after ${failures.size} attempt(s): ${lastFailure.message}",
                cause = lastFailure.cause
            )
        )
    }

    internal fun resolveContentType(
        declaredType: AdContentType,
        resolvedUrl: String,
        httpContentType: String?
    ): AdContentType = when (declaredType) {
        AdContentType.IMAGE -> AdContentType.IMAGE
        AdContentType.WEB_PAGE -> AdContentType.WEB_PAGE
        AdContentType.VIDEO -> AdContentType.VIDEO
        AdContentType.AUTO -> {
            if (UrlSanitizer.isImageContentType(httpContentType) ||
                UrlSanitizer.isLikelyImageUrl(resolvedUrl)
            ) {
                AdContentType.IMAGE
            } else {
                AdContentType.WEB_PAGE
            }
        }
    }
}
