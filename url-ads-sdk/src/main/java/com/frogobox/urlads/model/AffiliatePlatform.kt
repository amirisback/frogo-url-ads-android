package com.frogobox.urlads.model

import com.frogobox.urlads.internal.security.UrlSanitizer
import java.net.URI
import java.util.Collections
import java.util.Locale

/**
 * Supported marketplace, app store, and social/creator platforms for native promo card
 * styling, default CTA labels, and domain allowlist presets.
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
    YOUTUBE(
        displayName = "YouTube",
        badgeLabel = "YOUTUBE",
        defaultCtaText = "Tonton di YouTube",
        defaultDomains = setOf(
            "youtube.com",
            "youtu.be",
            "m.youtube.com",
            "i.ytimg.com",
            "yt3.googleusercontent.com",
            "yt3.ggpht.com"
        )
    ),
    TIKTOK_ACCOUNT(
        displayName = "TikTok",
        badgeLabel = "TIKTOK",
        defaultCtaText = "Ikuti di TikTok",
        defaultDomains = setOf(
            "tiktok.com",
            "www.tiktok.com",
            "m.tiktok.com",
            "tiktokcdn.com"
        )
    ),
    INSTAGRAM(
        displayName = "Instagram",
        badgeLabel = "INSTAGRAM",
        defaultCtaText = "Ikuti di Instagram",
        defaultDomains = setOf(
            "instagram.com",
            "instagr.am",
            "cdninstagram.com",
            "fbcdn.net"
        )
    ),
    X(
        displayName = "X",
        badgeLabel = "X",
        defaultCtaText = "Ikuti di X",
        defaultDomains = setOf(
            "x.com",
            "twitter.com",
            "t.co",
            "pbs.twimg.com"
        )
    ),
    LYNK_ID(
        displayName = "Lynk.id",
        badgeLabel = "LYNK.ID",
        defaultCtaText = "Buka di Lynk.id",
        defaultDomains = setOf(
            "lynk.id",
            "cdn.lynk.id",
            "assets.lynk.id",
            "cdn.lynkid.my.id"
        )
    ),
    /** Plain (non-affiliate) Tokopedia product link. */
    TOKOPEDIA(
        displayName = "Tokopedia",
        badgeLabel = "TOKOPEDIA",
        defaultCtaText = "Beli di Tokopedia",
        defaultDomains = setOf(
            "tokopedia.com",
            "tokopedia.link",
            "images.tokopedia.net"
        )
    ),
    /** Tokopedia store page, e.g. `https://www.tokopedia.com/{store}`. */
    TOKOPEDIA_STORE(
        displayName = "Toko Tokopedia",
        badgeLabel = "TOKO TOKOPEDIA",
        defaultCtaText = "Kunjungi Toko",
        defaultDomains = setOf(
            "tokopedia.com",
            "tokopedia.link",
            "images.tokopedia.net"
        )
    ),
    /** Plain (non-affiliate) TikTok Shop product link. Use [TIKTOK] for TikTok affiliate links. */
    TIKTOK_PRODUCT(
        displayName = "TikTok Shop",
        badgeLabel = "TIKTOK SHOP",
        defaultCtaText = "Lihat di TikTok Shop",
        defaultDomains = setOf(
            "tiktok.com",
            "shop-id.tokopedia.com",
            "vt.tokopedia.com",
            "ibyteimg.com"
        )
    ),
    OTHER(
        displayName = "Partner",
        badgeLabel = "PRODUK PILIHAN",
        defaultCtaText = "Lihat Produk",
        defaultDomains = emptySet()
    );

    /** True for platforms promoting an account, channel, or store profile instead of a single product. */
    val isSocialOrCreator: Boolean
        get() = this == YOUTUBE ||
            this == TIKTOK_ACCOUNT ||
            this == INSTAGRAM ||
            this == X ||
            this == LYNK_ID ||
            this == TOKOPEDIA_STORE

    companion object {
        private val RESERVED_INSTAGRAM_SEGMENTS = setOf(
            "p", "reel", "reels", "stories", "explore", "tv", "accounts", "direct", "about"
        )
        private val RESERVED_X_SEGMENTS = setOf(
            "i", "home", "explore", "search", "intent", "hashtag", "share", "settings", "messages", "compose"
        )
        private val RESERVED_LYNK_SEGMENTS = setOf(
            "login", "register", "signup", "pricing", "blog", "about", "privacy", "terms", "help", "faq"
        )
        /** First path segments on tokopedia.com that are site sections rather than store names. */
        private val RESERVED_TOKOPEDIA_SEGMENTS = setOf(
            "about", "affiliate", "blog", "cart", "careers", "categories", "deals", "discovery", "feed",
            "find", "help", "login", "now", "official-store", "order-list", "p", "play", "privacy", "promo",
            "register", "rekomendasi", "s", "search", "terms", "top-up", "wishlist"
        )
        /** Second path segments that are tabs of a store page rather than product names. */
        private val TOKOPEDIA_STORE_TABS = setOf("product", "review", "etalase", "info", "feed")
        private val TIKTOK_VIDEO_ID_REGEX = Regex("^[0-9]{8,24}$")
        private val YOUTUBE_VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")

        /** Combined allowlist containing all supported marketplace, Play Store, and social/creator domains. */
        @JvmField
        val ALL_DOMAINS: Set<String> = Collections.unmodifiableSet(
            LinkedHashSet<String>().apply {
                addAll(SHOPEE.defaultDomains)
                addAll(TIKTOK.defaultDomains)
                addAll(PLAY_STORE.defaultDomains)
                addAll(YOUTUBE.defaultDomains)
                addAll(TIKTOK_ACCOUNT.defaultDomains)
                addAll(INSTAGRAM.defaultDomains)
                addAll(X.defaultDomains)
                addAll(LYNK_ID.defaultDomains)
                addAll(TOKOPEDIA.defaultDomains)
                addAll(TOKOPEDIA_STORE.defaultDomains)
                addAll(TIKTOK_PRODUCT.defaultDomains)
            }
        )

        /**
         * Detects the platform from [url] using strict dot-boundary host matching.
         * Lookalike domains such as `evil-shopee.co.id`, `evil-youtube.com`, or `not-lynk.id` return [OTHER].
         *
         * `vt.tokopedia.com` links are TikTok Shop product share links and resolve to [TIKTOK_PRODUCT].
         * Other short links (`vt.tiktok.com`, `tokopedia.link`) hide their destination, so they resolve to
         * [TIKTOK] or [TOKOPEDIA]. Set [AffiliateMetadata.platform] explicitly when a short link
         * points to a store, a profile, or a non-affiliate TikTok product.
         */
        @JvmStatic
        fun detect(url: String?): AffiliatePlatform {
            val host = url?.let { UrlSanitizer.extractHost(it) } ?: return OTHER
            return when {
                SHOPEE.defaultDomains.any { domain -> UrlSanitizer.matchesDomain(host, domain) } -> SHOPEE
                PLAY_STORE.defaultDomains.any { domain -> UrlSanitizer.matchesDomain(host, domain) } -> PLAY_STORE
                YOUTUBE.defaultDomains.any { domain -> UrlSanitizer.matchesDomain(host, domain) } -> YOUTUBE
                INSTAGRAM.defaultDomains.any { domain -> UrlSanitizer.matchesDomain(host, domain) } -> INSTAGRAM
                X.defaultDomains.any { domain -> UrlSanitizer.matchesDomain(host, domain) } -> X
                LYNK_ID.defaultDomains.any { domain -> UrlSanitizer.matchesDomain(host, domain) } -> LYNK_ID
                isTikTokProfileUrl(url, host) -> TIKTOK_ACCOUNT
                isTikTokProductUrl(url, host) -> TIKTOK_PRODUCT
                isTokopediaHost(host) -> if (extractTokopediaStoreSlug(url) != null) TOKOPEDIA_STORE else TOKOPEDIA
                TIKTOK.defaultDomains.any { domain -> UrlSanitizer.matchesDomain(host, domain) } -> TIKTOK
                else -> OTHER
            }
        }

        /**
         * Extracts a displayable `@handle` from social/creator URLs when present.
         * Tokopedia store URLs return the store name from the URL without an `@` prefix.
         */
        @JvmStatic
        fun extractHandle(url: String?, platform: AffiliatePlatform = detect(url)): String? {
            if (url.isNullOrBlank()) return null
            val segments = extractPathSegments(url)
            if (segments.isEmpty()) return null
            val first = segments[0]
            return when (platform) {
                YOUTUBE -> if (first.startsWith("@") && first.length > 1) first else null
                TIKTOK_ACCOUNT, TIKTOK -> if (first.startsWith("@") && first.length > 1) first else null
                INSTAGRAM -> {
                    val clean = first.removePrefix("@")
                    if (clean.isNotEmpty() && clean.lowercase(Locale.ROOT) !in RESERVED_INSTAGRAM_SEGMENTS) {
                        "@$clean"
                    } else {
                        null
                    }
                }
                X -> {
                    val clean = first.removePrefix("@")
                    if (clean.isNotEmpty() && clean.lowercase(Locale.ROOT) !in RESERVED_X_SEGMENTS) {
                        "@$clean"
                    } else {
                        null
                    }
                }
                LYNK_ID -> {
                    val clean = first.removePrefix("@")
                    if (clean.isNotEmpty() && clean.lowercase(Locale.ROOT) !in RESERVED_LYNK_SEGMENTS) {
                        "@$clean"
                    } else {
                        null
                    }
                }
                TOKOPEDIA_STORE -> extractTokopediaStoreSlug(url)
                else -> null
            }
        }

        /**
         * Extracts an 11-character YouTube video ID from standard watch, shorts, embed, or youtu.be URLs.
         */
        @JvmStatic
        fun extractYouTubeVideoId(url: String?): String? {
            if (url.isNullOrBlank()) return null
            val uri = try {
                URI(url.trim())
            } catch (_: Exception) {
                return null
            }
            val host = uri.host?.lowercase(Locale.ROOT) ?: return null
            val segments = extractPathSegments(url)
            val candidate = when {
                UrlSanitizer.matchesDomain(host, "youtu.be") -> segments.firstOrNull()
                UrlSanitizer.matchesDomain(host, "youtube.com") -> {
                    val first = segments.firstOrNull()?.lowercase(Locale.ROOT)
                    when (first) {
                        "watch" -> parseQueryParam(uri.rawQuery, "v")
                        "shorts", "embed", "live" -> segments.getOrNull(1)
                        else -> parseQueryParam(uri.rawQuery, "v")
                    }
                }
                else -> null
            }
            return candidate?.takeIf { YOUTUBE_VIDEO_ID_REGEX.matches(it) }
        }

        /**
         * Extracts the video ID from full `tiktok.com/@user/video/{id}` URLs. Short links such as
         * `vt.tiktok.com` do not contain the ID and return null.
         */
        internal fun extractTikTokVideoId(url: String?): String? {
            val host = url?.let { UrlSanitizer.extractHost(it) } ?: return null
            if (!UrlSanitizer.matchesDomain(host, "tiktok.com")) return null
            val segments = extractPathSegments(url)
            if (segments.size < 3 || !segments[0].startsWith("@") || segments[1] != "video") return null
            return segments[2].takeIf { TIKTOK_VIDEO_ID_REGEX.matches(it) }
        }

        /**
         * Returns true when [url] points to a YouTube channel/profile rather than a single video.
         */
        @JvmStatic
        fun isYouTubeChannelUrl(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            if (extractYouTubeVideoId(url) != null) return false
            val host = UrlSanitizer.extractHost(url) ?: return false
            if (!UrlSanitizer.matchesDomain(host, "youtube.com")) return false
            val first = extractPathSegments(url).firstOrNull() ?: return false
            val lower = first.lowercase(Locale.ROOT)
            return first.startsWith("@") || lower == "channel" || lower == "c" || lower == "user"
        }

        private fun isTikTokProfileUrl(url: String?, host: String): Boolean {
            if (url.isNullOrBlank()) return false
            if (!UrlSanitizer.matchesDomain(host, "tiktok.com")) return false
            if (host.startsWith("vt.") || host.startsWith("vm.") || host.startsWith("shop.")) return false
            val segments = extractPathSegments(url)
            return segments.size == 1 && segments[0].startsWith("@") && segments[0].length > 1
        }

        /**
         * Matches `vt.tokopedia.com` share links, plus `/view/product/{id}` and `/pdp/{slug}/{id}` paths with or
         * without a leading region segment.
         */
        private fun isTikTokProductUrl(url: String, host: String): Boolean {
            if (UrlSanitizer.matchesDomain(host, "vt.tokopedia.com")) return true
            if (!UrlSanitizer.matchesDomain(host, "tiktok.com") &&
                !UrlSanitizer.matchesDomain(host, "shop-id.tokopedia.com")
            ) {
                return false
            }
            val segments = extractPathSegments(url).map { it.lowercase(Locale.ROOT) }
            if (segments.firstOrNull()?.startsWith("@") == true) return false
            val pdpIndex = segments.indexOf("pdp")
            val viewIndex = segments.indexOf("view")
            return (pdpIndex in 0..1 && segments.size > pdpIndex + 1) ||
                (viewIndex in 0..1 && segments.getOrNull(viewIndex + 1) == "product" && segments.size > viewIndex + 2)
        }

        /** Tokopedia marketplace hosts, excluding the TikTok Shop hosts served under tokopedia.com. */
        private fun isTokopediaHost(host: String): Boolean {
            if (UrlSanitizer.matchesDomain(host, "shop-id.tokopedia.com") ||
                UrlSanitizer.matchesDomain(host, "vt.tokopedia.com")
            ) {
                return false
            }
            return UrlSanitizer.matchesDomain(host, "tokopedia.com") ||
                UrlSanitizer.matchesDomain(host, "tokopedia.link")
        }

        private fun extractTokopediaStoreSlug(url: String): String? {
            val host = UrlSanitizer.extractHost(url) ?: return null
            if (host != "tokopedia.com" && host != "www.tokopedia.com" && host != "m.tokopedia.com") return null
            val segments = extractPathSegments(url)
            val slug = segments.firstOrNull() ?: return null
            if (slug.lowercase(Locale.ROOT) in RESERVED_TOKOPEDIA_SEGMENTS) return null
            val isStorePage = segments.size == 1 || segments[1].lowercase(Locale.ROOT) in TOKOPEDIA_STORE_TABS
            return slug.takeIf { isStorePage }
        }

        private fun extractPathSegments(url: String): List<String> = try {
            URI(url.trim()).path
                ?.split('/')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
        } catch (_: Exception) {
            emptyList()
        }

        private fun parseQueryParam(rawQuery: String?, key: String): String? {
            if (rawQuery.isNullOrBlank()) return null
            return rawQuery.split('&')
                .mapNotNull { part ->
                    val eq = part.indexOf('=')
                    if (eq <= 0) null else part.substring(0, eq) to part.substring(eq + 1)
                }
                .firstOrNull { (k, _) -> k.equals(key, ignoreCase = true) }
                ?.second
                ?.takeIf { it.isNotBlank() }
        }
    }
}
