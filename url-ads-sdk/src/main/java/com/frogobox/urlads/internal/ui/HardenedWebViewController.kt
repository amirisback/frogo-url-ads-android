package com.frogobox.urlads.internal.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import com.frogobox.urlads.internal.security.UrlAdsLogger
import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.internal.security.UrlValidationResult
import com.frogobox.urlads.internal.security.WebViewSecurityConfig
import com.frogobox.urlads.model.AdContentType
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig

/**
 * Owns the lifecycle, security configuration, timeout cancellation, and anti-leak teardown
 * of the interstitial [WebView].
 */
internal class HardenedWebViewController(
    context: Context,
    private val adItem: UrlAdItem,
    private val config: UrlAdsConfig,
    private val onProgressChanged: (Int) -> Unit,
    private val onPageReady: () -> Unit,
    private val onUserClick: (String) -> Unit,
    private val onOpenExternal: (String) -> Unit,
    private val onRenderError: (String) -> Unit,
    private val onRenderProcessCrashed: () -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var webView: WebView? = null
    private var timeoutRunnable: Runnable? = null
    private var tornDown: Boolean = false

    val view: WebView?
        get() = webView

    init {
        val created = WebView(context).apply {
            setBackgroundColor(0xFF0B0D12.toInt())
            isVerticalScrollBarEnabled = true
            isHorizontalScrollBarEnabled = false
        }
        WebViewSecurityConfig.apply(created, enableJavaScript = false)

        created.webChromeClient = UrlAdsWebChromeClient(onProgressChanged)
        created.webViewClient = UrlAdsWebViewClient(
            adItem = adItem,
            config = config,
            onPageReady = {
                cancelTimeout()
                onPageReady()
            },
            onUserClick = onUserClick,
            onOpenExternal = onOpenExternal,
            onRenderError = { reason ->
                cancelTimeout()
                onRenderError(reason)
            },
            onRenderProcessCrashed = {
                cancelTimeout()
                teardown()
                onRenderProcessCrashed()
            }
        )

        // Security invariant: block all automatic file / APK downloads.
        created.setDownloadListener { url, _, _, mimetype, _ ->
            UrlAdsLogger.w(
                "Blocked WebView download attempt: mime=${mimetype.orEmpty()} " +
                    "url=${UrlSanitizer.redactForLogging(url)}"
            )
        }

        webView = created
    }

    fun loadContent(resolvedUrl: String, resolvedContentType: AdContentType) {
        val targetView = webView ?: return
        val validation = UrlSanitizer.validate(resolvedUrl, config)
        if (validation !is UrlValidationResult.Valid) {
            onRenderError("Blocked unsafe URL before WebView load: ${(validation as UrlValidationResult.Invalid).reason}")
            return
        }
        if (UrlSanitizer.isBlockedDownload(validation.normalizedUrl, null)) {
            onRenderError("Blocked prohibited download URL before WebView load")
            return
        }

        scheduleTimeout()

        val shouldRenderAsImage = resolvedContentType == AdContentType.IMAGE ||
            (resolvedContentType == AdContentType.AUTO && UrlSanitizer.isLikelyImageUrl(validation.normalizedUrl))

        WebViewSecurityConfig.configureJavaScript(targetView, enableJavaScript = !shouldRenderAsImage)

        if (shouldRenderAsImage) {
            val safeClickUrl = adItem.clickUrl?.let { rawClick ->
                (UrlSanitizer.validate(rawClick, config) as? UrlValidationResult.Valid)?.normalizedUrl
            }
            val html = ImageHtmlWrapper.buildHtml(
                imageUrl = validation.normalizedUrl,
                clickUrl = safeClickUrl,
                altText = adItem.title
            )
            targetView.loadDataWithBaseURL(
                validation.normalizedUrl,
                html,
                "text/html",
                "UTF-8",
                null
            )
        } else {
            targetView.loadUrl(validation.normalizedUrl)
        }
    }

    fun navigateInWebView(url: String) {
        val targetView = webView ?: return
        val validation = UrlSanitizer.validate(url, config)
        if (validation is UrlValidationResult.Valid &&
            !UrlSanitizer.isBlockedDownload(validation.normalizedUrl, null)
        ) {
            val isImage = UrlSanitizer.isLikelyImageUrl(validation.normalizedUrl)
            WebViewSecurityConfig.configureJavaScript(targetView, enableJavaScript = !isImage)
            targetView.loadUrl(validation.normalizedUrl)
        }
    }

    fun onResume() {
        webView?.onResume()
    }

    fun onPause() {
        webView?.onPause()
    }

    fun teardown() {
        if (tornDown) return
        tornDown = true
        cancelTimeout()

        val target = webView ?: return
        webView = null

        target.stopLoading()
        target.loadUrl("about:blank")
        target.onPause()
        target.setDownloadListener(null)
        target.webChromeClient = null
        target.webViewClient = TeardownWebViewClient
        (target.parent as? ViewGroup)?.removeView(target)
        target.removeAllViews()
        target.destroy()
    }

    private fun scheduleTimeout() {
        cancelTimeout()
        val runnable = Runnable {
            if (!tornDown) {
                webView?.stopLoading()
                onRenderError("Ad page load timed out after ${config.loadTimeoutMillis}ms")
            }
        }
        timeoutRunnable = runnable
        mainHandler.postDelayed(runnable, config.loadTimeoutMillis)
    }

    private fun cancelTimeout() {
        timeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        timeoutRunnable = null
    }

    private object TeardownWebViewClient : WebViewClient() {
        override fun onRenderProcessGone(
            view: WebView,
            detail: RenderProcessGoneDetail
        ): Boolean = true
    }
}
