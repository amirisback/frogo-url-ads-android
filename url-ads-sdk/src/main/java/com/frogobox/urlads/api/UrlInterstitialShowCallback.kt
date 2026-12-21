package com.frogobox.urlads.api

import com.frogobox.urlads.model.UrlAdError
import com.frogobox.urlads.model.UrlAdItem

/**
 * Callback interface for interstitial presentation, click, dismissal, and runtime errors.
 * All methods are guaranteed to be invoked on the Android Main Thread.
 */
interface UrlInterstitialShowCallback {
    fun onAdShowed(adItem: UrlAdItem)
    fun onAdClicked(adItem: UrlAdItem, targetUrl: String)
    fun onAdDismissed(adItem: UrlAdItem)
    fun onAdError(adItem: UrlAdItem?, error: UrlAdError)
}
