package com.frogobox.urlads.internal.engine

import com.frogobox.urlads.internal.security.UrlAdsLogger
import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.internal.security.UrlValidationResult
import com.frogobox.urlads.model.UrlAdErrorCode
import com.frogobox.urlads.model.UrlAdsConfig
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URISyntaxException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Zero-dependency HTTP preflight prober backed by [HttpURLConnection].
 *
 * Security guarantees:
 * - Disables automatic redirects (`instanceFollowRedirects = false`) and manually validates
 *   every redirect hop (up to [UrlSanitizer.MAX_REDIRECT_HOPS]) against [UrlSanitizer]
 *   (scheme, HTTPS policy, `allowedDomains`, `blockedDomains`).
 * - Uses lightweight `HEAD` requests with a single `GET Range: bytes=0-0` fallback for servers
 *   that reject `HEAD` with HTTP 403, 405, or 501.
 */
internal class HttpPreflightProber(
    private val clock: UrlAdsClock = SystemElapsedClock
) : UrlPreflightProber {

    override fun probe(url: String, config: UrlAdsConfig): ProbeResult {
        val initialCheck = UrlSanitizer.validate(url, config)
        if (initialCheck !is UrlValidationResult.Valid) {
            return ProbeResult.Failure(
                errorCode = UrlAdErrorCode.EMPTY_OR_INVALID_SOURCES,
                message = (initialCheck as UrlValidationResult.Invalid).reason
            )
        }
        if (UrlSanitizer.isBlockedDownload(initialCheck.normalizedUrl, null)) {
            UrlAdsLogger.w(
                "Blocked preflight download URL: ${UrlSanitizer.redactForLogging(initialCheck.normalizedUrl)}"
            )
            return ProbeResult.Failure(
                errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                message = "Blocked prohibited executable/archive download URL"
            )
        }

        val deadlineMs = clock.elapsedRealtimeMillis() + config.loadTimeoutMillis
        var currentUrl = initialCheck.normalizedUrl

        for (hop in 0..UrlSanitizer.MAX_REDIRECT_HOPS) {
            val remainingMs = (deadlineMs - clock.elapsedRealtimeMillis()).toInt()
            if (remainingMs <= 0) {
                return ProbeResult.Failure(
                    errorCode = UrlAdErrorCode.LOAD_TIMEOUT,
                    message = "Preflight probe timed out after ${config.loadTimeoutMillis}ms"
                )
            }

            val headResult = executeSingleRequest(currentUrl, remainingMs, useGetRange = false)
            val resolvedStep = if (headResult is HopOutcome.RetryWithGet) {
                val retryRemainingMs = (deadlineMs - clock.elapsedRealtimeMillis()).toInt()
                if (retryRemainingMs <= 0) {
                    return ProbeResult.Failure(
                        errorCode = UrlAdErrorCode.LOAD_TIMEOUT,
                        message = "Preflight fallback GET timed out"
                    )
                }
                executeSingleRequest(currentUrl, retryRemainingMs, useGetRange = true)
            } else {
                headResult
            }

            when (resolvedStep) {
                is HopOutcome.Success -> {
                    if (UrlSanitizer.isBlockedDownload(currentUrl, resolvedStep.contentTypeHeader)) {
                        UrlAdsLogger.w(
                            "Blocked preflight download response (mime=${resolvedStep.contentTypeHeader.orEmpty()}): " +
                                UrlSanitizer.redactForLogging(currentUrl)
                        )
                        return ProbeResult.Failure(
                            errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                            message = "Blocked prohibited download Content-Type: ${resolvedStep.contentTypeHeader.orEmpty()}"
                        )
                    }
                    return ProbeResult.Success(
                        resolvedUrl = currentUrl,
                        statusCode = resolvedStep.statusCode,
                        contentType = resolvedStep.contentTypeHeader
                    )
                }

                is HopOutcome.Redirect -> {
                    if (hop >= UrlSanitizer.MAX_REDIRECT_HOPS) {
                        return ProbeResult.Failure(
                            errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                            message = "Redirect limit (${UrlSanitizer.MAX_REDIRECT_HOPS}) exceeded"
                        )
                    }
                    when (val next = resolveAndValidateRedirect(currentUrl, resolvedStep.location, config)) {
                        is RedirectStep.Valid -> currentUrl = next.url
                        is RedirectStep.Invalid -> return next.failure
                    }
                }

                is HopOutcome.RetryWithGet -> {
                    return ProbeResult.Failure(
                        errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                        message = "HTTP 405/501 returned on GET probe"
                    )
                }

                is HopOutcome.Error -> return resolvedStep.failure
            }
        }

        return ProbeResult.Failure(
            errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
            message = "Redirect limit (${UrlSanitizer.MAX_REDIRECT_HOPS}) exceeded"
        )
    }

    private fun resolveAndValidateRedirect(
        currentUrl: String,
        locationHeader: String?,
        config: UrlAdsConfig
    ): RedirectStep {
        if (locationHeader.isNullOrBlank()) {
            return RedirectStep.Invalid(
                ProbeResult.Failure(
                    errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                    message = "Redirect response missing Location header"
                )
            )
        }

        val resolved = try {
            URI(currentUrl).resolve(locationHeader.trim()).toString()
        } catch (e: URISyntaxException) {
            return RedirectStep.Invalid(
                ProbeResult.Failure(
                    errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                    message = "Malformed redirect Location header",
                    cause = e
                )
            )
        } catch (e: IllegalArgumentException) {
            return RedirectStep.Invalid(
                ProbeResult.Failure(
                    errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                    message = "Invalid redirect Location header",
                    cause = e
                )
            )
        }

        return when (val check = UrlSanitizer.validate(resolved, config)) {
            is UrlValidationResult.Valid -> {
                if (UrlSanitizer.isBlockedDownload(check.normalizedUrl, null)) {
                    UrlAdsLogger.w(
                        "Blocked preflight redirect to executable/archive URL: " +
                            UrlSanitizer.redactForLogging(check.normalizedUrl)
                    )
                    RedirectStep.Invalid(
                        ProbeResult.Failure(
                            errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                            message = "Redirect rejected: prohibited executable/archive download URL"
                        )
                    )
                } else {
                    RedirectStep.Valid(check.normalizedUrl)
                }
            }
            is UrlValidationResult.Invalid -> {
                UrlAdsLogger.w(
                    "Blocked preflight redirect to ${UrlSanitizer.redactForLogging(resolved)}: ${check.reason}"
                )
                RedirectStep.Invalid(
                    ProbeResult.Failure(
                        errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                        message = "Redirect rejected by security policy: ${check.reason}"
                    )
                )
            }
        }
    }

    private fun executeSingleRequest(
        urlString: String,
        timeoutMs: Int,
        useGetRange: Boolean
    ): HopOutcome {
        var connection: HttpURLConnection? = null
        var hasResponse = false
        return try {
            val targetUrl = URI(urlString).toURL()
            val candidate = targetUrl.openConnection() as? HttpURLConnection
                ?: return HopOutcome.Error(
                    ProbeResult.Failure(
                        errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                        message = "Unsupported URL connection type"
                    )
                )
            connection = candidate
            connection.instanceFollowRedirects = false
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.useCaches = false
            connection.requestMethod = if (useGetRange) "GET" else "HEAD"
            if (useGetRange) {
                connection.setRequestProperty("Range", "bytes=0-0")
            }
            connection.setRequestProperty("Accept", "text/html,image/*;q=0.9,*/*;q=0.8")

            val statusCode = connection.responseCode
            hasResponse = true
            val contentType = connection.contentType
            val location = connection.getHeaderField("Location")

            closeResponseStreamQuietly(connection, statusCode)

            when {
                statusCode in 200..299 -> HopOutcome.Success(statusCode, contentType)
                statusCode in REDIRECT_STATUS_CODES -> HopOutcome.Redirect(location)
                !useGetRange && (statusCode == 405 || statusCode == 501 || statusCode == 403) ->
                    HopOutcome.RetryWithGet

                else -> HopOutcome.Error(
                    ProbeResult.Failure(
                        errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                        message = "HTTP $statusCode while probing ${UrlSanitizer.redactForLogging(urlString)}"
                    )
                )
            }
        } catch (e: SocketTimeoutException) {
            HopOutcome.Error(
                ProbeResult.Failure(
                    errorCode = UrlAdErrorCode.LOAD_TIMEOUT,
                    message = "Preflight timed out after ${timeoutMs}ms",
                    cause = e
                )
            )
        } catch (e: SSLException) {
            HopOutcome.Error(
                ProbeResult.Failure(
                    errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                    message = "TLS/SSL verification failed during preflight",
                    cause = e
                )
            )
        } catch (e: UnknownHostException) {
            HopOutcome.Error(
                ProbeResult.Failure(
                    errorCode = UrlAdErrorCode.NETWORK_UNAVAILABLE,
                    message = "Unable to resolve ad host",
                    cause = e
                )
            )
        } catch (e: ConnectException) {
            HopOutcome.Error(
                ProbeResult.Failure(
                    errorCode = UrlAdErrorCode.NETWORK_UNAVAILABLE,
                    message = "Unable to connect to ad server",
                    cause = e
                )
            )
        } catch (e: NoRouteToHostException) {
            HopOutcome.Error(
                ProbeResult.Failure(
                    errorCode = UrlAdErrorCode.NETWORK_UNAVAILABLE,
                    message = "No route to ad server",
                    cause = e
                )
            )
        } catch (e: IOException) {
            HopOutcome.Error(
                ProbeResult.Failure(
                    errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                    message = "I/O error during preflight: ${e.message.orEmpty()}",
                    cause = e
                )
            )
        } catch (e: URISyntaxException) {
            HopOutcome.Error(
                ProbeResult.Failure(
                    errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                    message = "Malformed URL during preflight: ${e.message.orEmpty()}",
                    cause = e
                )
            )
        } catch (e: URISyntaxException) {
            HopOutcome.Error(
                ProbeResult.Failure(
                    errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                    message = "Malformed URL during preflight: ${e.message.orEmpty()}",
                    cause = e
                )
            )
        } catch (e: IllegalArgumentException) {
            HopOutcome.Error(
                ProbeResult.Failure(
                    errorCode = UrlAdErrorCode.WEB_RENDER_ERROR,
                    message = "Invalid URL during preflight: ${e.message.orEmpty()}",
                    cause = e
                )
            )
        } finally {
            connection?.let { conn ->
                if (hasResponse) {
                    try {
                        conn.inputStream?.close()
                    } catch (_: Exception) {
                        // Ignore stream close errors on HEAD or non-2xx responses
                    }
                }
                try {
                    conn.errorStream?.close()
                } catch (_: Exception) {
                    // Ignore error stream close errors
                }
                conn.disconnect()
            }
        }
    }

    private fun closeResponseStreamQuietly(connection: HttpURLConnection, statusCode: Int) {
        val stream = try {
            if (statusCode >= 400) connection.errorStream else connection.inputStream
        } catch (_: IOException) {
            null
        }
        try {
            stream?.close()
        } catch (_: IOException) {
            // Ignore stream close errors during preflight teardown
        }
    }

    private sealed class RedirectStep {
        data class Valid(val url: String) : RedirectStep()
        data class Invalid(val failure: ProbeResult.Failure) : RedirectStep()
    }

    private sealed class HopOutcome {
        data class Success(val statusCode: Int, val contentTypeHeader: String?) : HopOutcome()
        data class Redirect(val location: String?) : HopOutcome()
        data object RetryWithGet : HopOutcome()
        data class Error(val failure: ProbeResult.Failure) : HopOutcome()
    }

    companion object {
        private val REDIRECT_STATUS_CODES = setOf(301, 302, 303, 307, 308)
    }
}
