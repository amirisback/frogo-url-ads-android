package com.frogobox.urlads.model

import com.frogobox.urlads.internal.security.UrlSanitizer

/**
 * Supported affiliate marketplace platforms for native promo card styling,
 * default CTA labels, and domain allowlist presets.
 */
enum class AffiliatePlatform(
    val displayName: String,
    val badgeLabel: String,
    val defaultCtaText: String,
    val defaultDomains: Set<String>
) {
    SHOPEE(
        displayName = "Shopee",
        badgeLabel = "SHOPEE AFFILIATE",
        defaultCtaText = "Beli di Shopee",
        defaultDomains = setOf(
            "s.shopee.co.id",
            "shopee.co.id",
            "shp.ee",
            "shopee.com",
            "img.susercontent.com"
        )
    ),
    TIKTOK(
        displayName = "TikTok Shop",
        badgeLabel = "TIKTOK AFFILIATE",
        defaultCtaText = "Beli di TikTok Shop",
        defaultDomains = setOf(
            "vt.tiktok.com",
            "vm.tiktok.com",
            "tiktok.com",
            "shop.tiktok.com",
            "shop-id.tokopedia.com",
            "vt.tokopedia.com",
            "tokopedia.com"
        )
    ),
    PLAY_STORE(
        displayName = "Google Play",
        badgeLabel = "GOOGLE PLAY",
        defaultCtaText = "Install di Play Store",
        defaultDomains = setOf(
            "play.google.com",
            "play-lh.googleusercontent.com"
        )
    ),
    OTHER(
        displayName = "Partner",
        badgeLabel = "PRODUK PILIHAN",
        defaultCtaText = "Lihat Produk",
        defaultDomains = emptySet()
    );

    companion object {
        /** Combined allowlist containing standard Shopee, TikTok Shop, and Google Play domains. */
        @JvmField
        val ALL_DOMAINS: Set<String> = LinkedHashSet<String>().apply {
            addAll(SHOPEE.defaultDomains)
            addAll(TIKTOK.defaultDomains)
            addAll(PLAY_STORE.defaultDomains)
        }

        /**
         * Detects the affiliate/store platform from [url] using strict dot-boundary host matching.
         * Lookalike domains such as `evil-shopee.co.id` or `evil-play.google.com` return [OTHER].
         */
        @JvmStatic
        fun detect(url: String?): AffiliatePlatform {
            val host = url?.let { UrlSanitizer.extractHost(it) } ?: return OTHER
            return when {
                SHOPEE.defaultDomains.any { domain -> UrlSanitizer.matchesDomain(host, domain) } -> SHOPEE
                TIKTOK.defaultDomains.any { domain -> UrlSanitizer.matchesDomain(host, domain) } -> TIKTOK
                PLAY_STORE.defaultDomains.any { domain -> UrlSanitizer.matchesDomain(host, domain) } -> PLAY_STORE
                else -> OTHER
            }
        }
    }
}
