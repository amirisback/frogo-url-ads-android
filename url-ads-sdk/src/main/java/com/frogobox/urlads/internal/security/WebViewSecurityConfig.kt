package com.frogobox.urlads.internal.security

import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature

/**
 * Applies mandatory WebView security hardening with zero `@JavascriptInterface`
 * and zero deprecated WebSettings APIs.
 */
internal object WebViewSecurityConfig {

    fun apply(webView: WebView, enableJavaScript: Boolean = false) {
        val settings = webView.settings
        settings.javaScriptEnabled = enableJavaScript
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(false)
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = true
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.builtInZoomControls = false
        settings.displayZoomControls = false
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.cacheMode = WebSettings.LOAD_DEFAULT

        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
            WebSettingsCompat.setSafeBrowsingEnabled(settings, true)
        }

        try {
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)
        } catch (_: Throwable) {
            // Some stripped environments without WebView provider may throw
        }
    }

    fun configureJavaScript(webView: WebView, enableJavaScript: Boolean) {
        webView.settings.javaScriptEnabled = enableJavaScript
    }
}
