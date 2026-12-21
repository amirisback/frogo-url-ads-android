package com.frogobox.urlads.api

/**
 * Combined listener interface for developers who prefer a single callback object
 * for both [UrlInterstitialLoadCallback] and [UrlInterstitialShowCallback].
 */
interface UrlInterstitialListener : UrlInterstitialLoadCallback, UrlInterstitialShowCallback
