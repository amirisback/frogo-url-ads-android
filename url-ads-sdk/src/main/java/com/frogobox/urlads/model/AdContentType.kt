package com.frogobox.urlads.model

/**
 * Hints how a [UrlAdItem.url] should be presented inside the interstitial surface.
 */
enum class AdContentType {
    /** Automatically detects image URLs/Content-Types vs standard web landing pages. */
    AUTO,

    /** Renders the URL directly as an interactive web page in the hardened WebView. */
    WEB_PAGE,

    /** Wraps a direct image URL in a lightweight dark-backdrop aspect-fit HTML stage. */
    IMAGE,

    /** Renders a lightweight native promo card optimized for Shopee and TikTok Affiliate links. */
    AFFILIATE_CARD,

    /** Reserved for future native video support; rendered via WebView fallback in v1.0.0. */
    VIDEO
}
