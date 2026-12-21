package com.frogobox.urlads.internal.ui

import android.net.http.SslError
import android.os.Build
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.webkit.WebResourceErrorCompat
import androidx.webkit.WebViewClientCompat
import androidx.webkit.WebViewFeature
import com.frogobox.urlads.internal.security.UrlAdsLogger
import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.internal.security.UrlValidationResult
import com.frogobox.urlads.model.ClickBehavior
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig

/**
 * Hardened [WebViewClientCompat] enforcing:
 * - Strict URL scheme and domain validation on every navigation and redirect hop.
 * - Mandatory `request.hasGesture()` verification prior to external browser launches.
 * - Automatic cancellation on SSL/TLS errors (`handler.cancel()`, never `proceed()`).
 * - Safe renderer crash isolation (`onRenderProcessGone`).
 */
internal class UrlAdsWebViewClient(
    private val adItem: UrlAdItem,
    private val config: UrlAdsConfig,
    private val onPageReady: () -> Unit,
    private val onUserClick: (targetUrl: String) -> Unit,
    private val onOpenExternal: (targetUrl: String) -> Unit,
    private val onRenderError: (reason: String) -> Unit,
    private val onRenderProcessCrashed: () -> Unit
) : WebViewClientCompat() {

    private var nonGestureRedirects = 0
    private var hasReportedPageReady = false
    private var hasFailed = false

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val rawUrl = request.url?.toString()
        val validation = UrlSanitizer.validate(rawUrl, config)
        if (validation !is UrlValidationResult.Valid) {
            val reason = (validation as UrlValidationResult.Invalid).reason
            UrlAdsLogger.w("Blocked WebView navigation: $reason")
            return true
        }

        val targetUrl = validation.normalizedUrl
        if (UrlSanitizer.isBlockedDownload(targetUrl, null)) {
            UrlAdsLogger.w(
                "Blocked WebView navigation to prohibited download URL: ${UrlSanitizer.redactForLogging(targetUrl)}"
            )
            return true
        }

        val hasUserGesture = request.hasGesture()

        if (hasUserGesture) {
            nonGestureRedirects = 0
            onUserClick(targetUrl)
            return when (config.resolveClickBehavior(adItem)) {
                ClickBehavior.EXTERNAL_BROWSER -> {
                    onOpenExternal(targetUrl)
                    true
                }

                ClickBehavior.IN_APP_WEBVIEW -> false

                ClickBehavior.CALLBACK_ONLY -> true
            }
        }

        // Only apply main-frame drive-by redirect guard & hop counting to main-frame navigations
        if (!request.isForMainFrame) {
            return false
        }

        // Block drive-by auto-redirects targeting Google Play Store without user gesture
        if (isPlayStoreHost(validation.host)) {
            UrlAdsLogger.w("Blocked drive-by redirect to Play Store without user gesture")
            return true
        }

        nonGestureRedirects++
        if (nonGestureRedirects > UrlSanitizer.MAX_REDIRECT_HOPS) {
            UrlAdsLogger.w("Blocked WebView redirect chain exceeding ${UrlSanitizer.MAX_REDIRECT_HOPS} hops")
            view.stopLoading()
            reportFailure("Redirect limit (${UrlSanitizer.MAX_REDIRECT_HOPS}) exceeded")
            return true
        }

        return false
    }

    override fun onPageFinished(view: WebView, url: String?) {
        super.onPageFinished(view, url)
        nonGestureRedirects = 0
        if (hasFailed || url == "about:blank") return
        if (!hasReportedPageReady) {
            hasReportedPageReady = true
            onPageReady()
        }
    }

    override fun onReceivedError(
        view: WebView,
        request: WebResourceRequest,
        error: WebResourceErrorCompat
    ) {
        if (!request.isForMainFrame) return
        val code = if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_RESOURCE_ERROR_GET_CODE)) {
            error.errorCode
        } else {
            -1
        }
        val description = if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_RESOURCE_ERROR_GET_DESCRIPTION)) {
            error.description.toString()
        } else {
            "Web resource error"
        }
        reportFailure("WebView error ($code): $description")
    }

    override fun onReceivedHttpError(
        view: WebView,
        request: WebResourceRequest,
        errorResponse: WebResourceResponse
    ) {
        if (!request.isForMainFrame) return
        if (errorResponse.statusCode >= 400) {
            reportFailure("HTTP ${errorResponse.statusCode} while rendering ad")
        }
    }

    override fun onReceivedSslError(
        view: WebView,
        handler: SslErrorHandler,
        error: SslError
    ) {
        // Security invariant: NEVER call handler.proceed() in any build variant.
        handler.cancel()
        view.stopLoading()
        reportFailure("SSL certificate validation failed (code=${error.primaryError})")
    }

    override fun onRenderProcessGone(
        view: WebView,
        detail: RenderProcessGoneDetail
    ): Boolean {
        val crashed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            detail.didCrash()
        } else {
            true
        }
        UrlAdsLogger.w("WebView render process gone (didCrash=$crashed)")
        hasFailed = true
        onRenderProcessCrashed()
        return true
    }

    private fun reportFailure(reason: String) {
        if (hasFailed) return
        hasFailed = true
        onRenderError(reason)
    }

    private fun isPlayStoreHost(host: String): Boolean =
        host == "play.google.com" || host.endsWith(".play.google.com")
}
