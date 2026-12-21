package com.frogobox.urlads.api

import com.frogobox.urlads.model.UrlAdError
import com.frogobox.urlads.model.UrlAdItem

/**
 * Callback interface for asynchronous interstitial ad preloading.
 * All methods are guaranteed to be invoked on the Android Main Thread.
 */
interface UrlInterstitialLoadCallback {
    fun onAdLoaded(adItem: UrlAdItem)
    fun onAdFailedToLoad(error: UrlAdError)
}
