package com.frogobox.urlads.internal.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.frogobox.urlads.internal.security.UrlAdsLogger
import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.internal.security.UrlValidationResult
import com.frogobox.urlads.internal.security.WebViewSecurityConfig
import com.frogobox.urlads.model.AffiliateMetadata
import com.frogobox.urlads.model.AffiliatePlatform
import com.frogobox.urlads.model.UrlAdsConfig

/**
 * Plays a TikTok video through TikTok's official Embed Player
 * (https://developers.tiktok.com/doc/embed-player/). The SDK never reads the video page or the video file.
 */
internal object TikTokEmbedPlayer {

    private const val PLAYER_BASE_URL = "https://www.tiktok.com/player/v1/"
    private const val PLAYER_PATH_PREFIX = "/player/"
    private const val PLAYER_PARAMS =
        "autoplay=1&loop=1&force_muted=1&volume_control=0&fullscreen_button=0&rel=0&native_context_menu=0"

    /**
     * Returns the TikTok video to play for an ad, or null when the ad should use the regular cards.
     * An explicit [AffiliateMetadata.videoUrl] decides on its own, so a direct video file is never replaced.
     */
    fun resolveVideoId(affiliate: AffiliateMetadata?, resolvedUrl: String, config: UrlAdsConfig): String? {
        val explicitVideo = affiliate?.videoUrl?.takeIf { it.isNotBlank() }
        val candidates = if (explicitVideo != null) {
            listOf(explicitVideo)
        } else {
            listOfNotNull(resolvedUrl, affiliate?.productPageUrl)
        }
        val videoId = candidates.firstNotNullOfOrNull { AffiliatePlatform.extractTikTokVideoId(it) } ?: return null
        return videoId.takeIf { UrlSanitizer.validate(buildPlayerUrl(it), config) is UrlValidationResult.Valid }
    }

    fun buildPlayerUrl(videoId: String): String = "$PLAYER_BASE_URL$videoId?$PLAYER_PARAMS"

    /** Hosts the player in an iframe and hides it when TikTok reports that the video cannot be played. */
    fun buildHostHtml(videoId: String): String = """
        <!DOCTYPE html>
        <html><head><meta name="viewport" content="width=device-width,initial-scale=1">
        <style>html,body{margin:0;height:100%;overflow:hidden;background:transparent}
        iframe{display:block;border:0;width:100%;height:100%}</style></head>
        <body><iframe id="player" allow="autoplay" src="${buildPlayerUrl(videoId).replace("&", "&amp;")}"></iframe>
        <script>
        var player = document.getElementById('player');
        window.addEventListener('message', function (event) {
          var data = event.data;
          if (event.source !== player.contentWindow || !data || !data['x-tiktok-player']) return;
          var autoplayBlocked = data.value && data.value.errorCode === 3002;
          if (data.type === 'onPlayerError' && !autoplayBlocked) player.style.display = 'none';
        });
        </script></body></html>
    """.trimIndent()

    /** Returns null when the device has no usable WebView. */
    @SuppressLint("SetJavaScriptEnabled")
    fun createView(
        context: Context,
        videoId: String,
        config: UrlAdsConfig,
        onLinkTapped: (url: String) -> Unit
    ): WebView? = try {
        WebView(context).apply {
            setBackgroundColor(Color.TRANSPARENT)
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            WebViewSecurityConfig.apply(this, enableJavaScript = true)
            // The player is always muted, so it may start without a tap
            settings.mediaPlaybackRequiresUserGesture = false
            webViewClient = PlayerWebViewClient(config, onLinkTapped)
            setDownloadListener { _, _, _, _, _ -> UrlAdsLogger.w("Blocked TikTok player download attempt") }
            loadDataWithBaseURL(
                "https://${context.packageName}",
                buildHostHtml(videoId),
                "text/html",
                Charsets.UTF_8.name(),
                null
            )
        }
    } catch (e: Exception) {
        UrlAdsLogger.w("TikTok player unavailable", e)
        null
    }

    fun release(webView: WebView) {
        webView.stopLoading()
        webView.webViewClient = WebViewClient()
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
    }

    private class PlayerWebViewClient(
        private val config: UrlAdsConfig,
        private val onLinkTapped: (url: String) -> Unit
    ) : WebViewClient() {

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val target = request.url.toString()
            if (!request.isForMainFrame) return !isPlayerRequest(request)
            if (request.hasGesture() && UrlSanitizer.validate(target, config) is UrlValidationResult.Valid) {
                // Posted because the tap may close the card and destroy this WebView
                view.post { onLinkTapped(target) }
            }
            return true
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (isPlayerRequest(request)) view.visibility = View.GONE
        }

        override fun onReceivedHttpError(
            view: WebView,
            request: WebResourceRequest,
            errorResponse: WebResourceResponse
        ) {
            if (isPlayerRequest(request)) view.visibility = View.GONE
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            view.visibility = View.GONE
            return true
        }

        private fun isPlayerRequest(request: WebResourceRequest): Boolean {
            val host = request.url.host ?: return false
            return UrlSanitizer.matchesDomain(host, "tiktok.com") &&
                request.url.path.orEmpty().startsWith(PLAYER_PATH_PREFIX)
        }
    }
}
