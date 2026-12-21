package com.frogobox.urlads.model

/**
 * Controls how user-initiated ad clicks (link tap with gesture or native CTA tap) are handled.
 */
enum class ClickBehavior {
    /** Opens the validated destination URL in an external browser via a safe ACTION_VIEW intent. */
    EXTERNAL_BROWSER,

    /** Navigates to the validated destination URL inside the interstitial WebView. */
    IN_APP_WEBVIEW,

    /** Notifies [com.frogobox.urlads.api.UrlInterstitialShowCallback.onAdClicked] without navigating. */
    CALLBACK_ONLY
}
