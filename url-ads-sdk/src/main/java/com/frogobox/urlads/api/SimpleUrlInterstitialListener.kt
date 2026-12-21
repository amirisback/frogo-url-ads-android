package com.frogobox.urlads.api

import com.frogobox.urlads.model.UrlAdError
import com.frogobox.urlads.model.UrlAdItem

/**
 * Convenience adapter class for Java and Kotlin callers who only want to override
 * a subset of [UrlInterstitialListener] callbacks.
 */
abstract class SimpleUrlInterstitialListener : UrlInterstitialListener {
    override fun onAdLoaded(adItem: UrlAdItem) {}
    override fun onAdFailedToLoad(error: UrlAdError) {}
    override fun onAdShowed(adItem: UrlAdItem) {}
    override fun onAdClicked(adItem: UrlAdItem, targetUrl: String) {}
    override fun onAdDismissed(adItem: UrlAdItem) {}
    override fun onAdError(adItem: UrlAdItem?, error: UrlAdError) {}
}
