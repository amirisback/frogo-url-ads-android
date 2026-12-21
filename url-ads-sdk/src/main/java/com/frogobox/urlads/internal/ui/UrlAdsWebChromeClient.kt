package com.frogobox.urlads.internal.ui

import android.os.Message
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import com.frogobox.urlads.internal.security.UrlAdsLogger

/**
 * Hardened [WebChromeClient] that blocks all JS phishing dialogs, popups,
 * geolocation prompts, and WebRTC/hardware permission requests.
 */
internal class UrlAdsWebChromeClient(
    private val onProgressChangedCallback: (progress: Int) -> Unit
) : WebChromeClient() {

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        onProgressChangedCallback(newProgress.coerceIn(0, 100))
    }

    override fun onJsAlert(
        view: WebView?,
        url: String?,
        message: String?,
        result: JsResult?
    ): Boolean {
        UrlAdsLogger.w("Blocked JS alert dialog from ad content")
        result?.cancel()
        return true
    }

    override fun onJsConfirm(
        view: WebView?,
        url: String?,
        message: String?,
        result: JsResult?
    ): Boolean {
        UrlAdsLogger.w("Blocked JS confirm dialog from ad content")
        result?.cancel()
        return true
    }

    override fun onJsPrompt(
        view: WebView?,
        url: String?,
        message: String?,
        defaultValue: String?,
        result: JsPromptResult?
    ): Boolean {
        UrlAdsLogger.w("Blocked JS prompt dialog from ad content")
        result?.cancel()
        return true
    }

    override fun onJsBeforeUnload(
        view: WebView?,
        url: String?,
        message: String?,
        result: JsResult?
    ): Boolean {
        result?.cancel()
        return true
    }

    override fun onGeolocationPermissionsShowPrompt(
        origin: String?,
        callback: GeolocationPermissions.Callback?
    ) {
        UrlAdsLogger.w("Denied geolocation permission request from ad content")
        callback?.invoke(origin, false, false)
    }

    override fun onPermissionRequest(request: PermissionRequest?) {
        UrlAdsLogger.w("Denied hardware permission request from ad content")
        request?.deny()
    }

    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message?
    ): Boolean = false
}
