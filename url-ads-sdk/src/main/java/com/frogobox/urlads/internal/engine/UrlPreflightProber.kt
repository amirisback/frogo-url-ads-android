package com.frogobox.urlads.internal.engine

import com.frogobox.urlads.model.UrlAdErrorCode
import com.frogobox.urlads.model.UrlAdsConfig

internal sealed class ProbeResult {
    data class Success(
        val resolvedUrl: String,
        val statusCode: Int,
        val contentType: String?
    ) : ProbeResult()

    data class Failure(
        val errorCode: UrlAdErrorCode,
        val message: String,
        val cause: Throwable? = null
    ) : ProbeResult()
}

/**
 * Abstraction for preflight URL verification prior to interstitial presentation.
 */
internal fun interface UrlPreflightProber {
    fun probe(url: String, config: UrlAdsConfig): ProbeResult
}
