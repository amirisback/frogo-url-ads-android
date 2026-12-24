package com.frogobox.urlads.internal.security

import com.frogobox.urlads.internal.ui.ImageHtmlWrapper
import com.frogobox.urlads.model.AffiliateMetadata
import com.frogobox.urlads.model.AffiliatePlatform
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlSanitizerTest {

    private fun assertAccepted(
        url: String?,
        allowHttp: Boolean = false,
        allowedDomains: Set<String> = emptySet(),
        blockedDomains: Set<String> = emptySet()
    ) {
        val result = UrlSanitizer.validate(url, allowHttp, allowedDomains, blockedDomains)
        assertTrue("Expected ACCEPT for '$url', got $result", result is UrlValidationResult.Valid)
    }

    private fun assertRejected(
        url: String?,
        allowHttp: Boolean = true,
        allowedDomains: Set<String> = emptySet(),
        blockedDomains: Set<String> = emptySet()
    ) {
        val result = UrlSanitizer.validate(url, allowHttp, allowedDomains, blockedDomains)
        assertTrue("Expected REJECT for '$url', got $result", result is UrlValidationResult.Invalid)
    }

    @Test
    fun acceptsValidHttpsUrlsWithQueryPortAndFragment() {
        assertAccepted("https://promo.example.com/landing?utm=1", allowHttp = false)
        assertAccepted("https://promo.example.com:8443/path#sec", allowHttp = false)
    }

    @Test
    fun normalizesUppercaseSchemeToLowercaseWhilePreservingPathCase() {
        val httpsResult = UrlSanitizer.validate("HTTPS://promo.example.com/OfferPath?Token=AbC", allowHttp = false)
        assertTrue(httpsResult is UrlValidationResult.Valid)
        assertEquals(
            "https://promo.example.com/OfferPath?Token=AbC",
            (httpsResult as UrlValidationResult.Valid).normalizedUrl
        )
        assertEquals("https", httpsResult.scheme)

        val httpResult = UrlSanitizer.validate("HTTP://staging.example.com/AdPage", allowHttp = true)
        assertTrue(httpResult is UrlValidationResult.Valid)
        assertEquals(
            "http://staging.example.com/AdPage",
            (httpResult as UrlValidationResult.Valid).normalizedUrl
        )
        assertEquals("http", httpResult.scheme)
    }

    @Test
    fun enforcesHttpsOnlyByDefaultAndAllowsHttpOnlyWhenOptedIn() {
        assertRejected("http://insecure.example.com", allowHttp = false)
        assertAccepted("http://staging.example.com/ad", allowHttp = true)
    }

    @Test
    fun rejectsDangerousSchemesAndObfuscation() {
        assertRejected("javascript:alert(1)")
        assertRejected("JaVaScRiPt:alert(document.cookie)")
        assertRejected("   javascript:void(0)")
        assertRejected("\u0000https://evil.com")
        assertRejected("https://good.com\r\nSet-Cookie:a=b")
        assertRejected("file:///etc/hosts")
        assertRejected("file:///android_asset/index.html")
        assertRejected("content://com.host.app.provider/secret")
        assertRejected("data:text/html,<script>alert(1)</script>")
        assertRejected("blob:https://example.com/uuid")
        assertRejected("intent://scan/#Intent;scheme=zxing;end")
        assertRejected("market://details?id=com.evil.app")
        assertRejected("tel:+628123456789")
        assertRejected("sms:123")
        assertRejected("mailto:a@b.com")
        assertRejected("about:blank")
        assertRejected("vbscript:msgbox(1)")
    }

    @Test
    fun rejectsMalformedEmptyUserinfoOversizedAndWhitespaceUrls() {
        assertRejected(null)
        assertRejected("")
        assertRejected("   ")
        assertRejected("//evil.com/phish")
        assertRejected("https://")
        assertRejected("https:///path")
        assertRejected("https://trusted.com@evil.com/login")
        assertRejected("https://user:pass@example.com/ad")
        assertRejected("https://example.com/" + "a".repeat(3000))
        assertRejected("https://example.com/ad with spaces")
    }

    @Test
    fun enforcesAllowedDomainsWithStrictSubdomainBoundary() {
        val allowed = setOf("example.com", "studio.org")

        assertAccepted("https://example.com/promo", allowedDomains = allowed)
        assertAccepted("https://ads.example.com/promo", allowedDomains = allowed)
        assertAccepted("https://deep.cdn.example.com/img.png", allowedDomains = allowed)
        assertAccepted("https://studio.org/app", allowedDomains = allowed)

        // Must NOT match deceptive suffix/prefix lookalike domains
        assertRejected("https://evil-example.com/promo", allowedDomains = allowed)
        assertRejected("https://notexample.com/promo", allowedDomains = allowed)
        assertRejected("https://example.com.evil.net/promo", allowedDomains = allowed)
        assertRejected("https://other.com/promo", allowedDomains = allowed)
    }

    @Test
    fun enforcesBlockedDomainsWithPrecedenceOverAllowedDomains() {
        val allowed = setOf("example.com")
        val blocked = setOf("tracker.example.com", "malware.org")

        assertAccepted("https://ads.example.com/banner", allowedDomains = allowed, blockedDomains = blocked)
        assertRejected("https://tracker.example.com/pixel", allowedDomains = allowed, blockedDomains = blocked)
        assertRejected("https://sub.tracker.example.com/pixel", allowedDomains = allowed, blockedDomains = blocked)
        assertRejected("https://malware.org/bad", allowedDomains = emptySet(), blockedDomains = blocked)
        assertAccepted("https://notmalware.org/ok", allowedDomains = emptySet(), blockedDomains = blocked)
    }

    @Test
    fun sanitizeItemDropsInvalidMainUrlAndStripsDangerousClickUrl() {
        val config = UrlAdsConfig.Builder()
            .allowHttp(false)
            .allowedDomains(setOf("example.com"))
            .build()

        val dangerousMain = UrlAdItem(url = "javascript:alert(1)")
        assertNull(UrlSanitizer.sanitizeItem(dangerousMain, config))

        val validWithBadClick = UrlAdItem(
            id = "promo-1",
            url = "https://ads.example.com/page",
            clickUrl = "javascript:alert(1)"
        )
        val sanitized = UrlSanitizer.sanitizeItem(validWithBadClick, config)
        assertNotNull(sanitized)
        assertEquals("https://ads.example.com/page", sanitized?.url)
        assertNull(sanitized?.clickUrl)

        val validWithCrossDomainClick = UrlAdItem(
            id = "promo-2",
            url = "https://ads.example.com/page",
            clickUrl = "https://evil-example.com/steal"
        )
        val sanitized2 = UrlSanitizer.sanitizeItem(validWithCrossDomainClick, config)
        assertNotNull(sanitized2)
        assertNull(sanitized2?.clickUrl)

        val affiliateWithBadImage = UrlAdItem(
            id = "aff-1",
            url = "https://ads.example.com/product",
            affiliate = AffiliateMetadata(
                platform = AffiliatePlatform.SHOPEE,
                price = "21,8RB",
                imageUrl = "javascript:alert(1)"
            )
        )
        val sanitizedAff = UrlSanitizer.sanitizeItem(affiliateWithBadImage, config)
        assertNotNull(sanitizedAff)
        assertNull(sanitizedAff?.affiliate?.imageUrl)

        val affiliateWithValidImage = UrlAdItem(
            id = "aff-2",
            url = "https://ads.example.com/product",
            affiliate = AffiliateMetadata(
                platform = AffiliatePlatform.TIKTOK,
                price = "39.000",
                imageUrl = "https://cdn.example.com/cover.webp",
                productPageUrl = "https://evil-example.com/phish",
                galleryUrls = listOf("https://cdn.example.com/p1.jpg", "javascript:alert(1)")
            )
        )
        val sanitizedAff2 = UrlSanitizer.sanitizeItem(affiliateWithValidImage, config)
        assertEquals("https://cdn.example.com/cover.webp", sanitizedAff2?.affiliate?.imageUrl)
        assertNull(sanitizedAff2?.affiliate?.productPageUrl)
        assertEquals(listOf("https://cdn.example.com/p1.jpg"), sanitizedAff2?.affiliate?.galleryUrls)
    }

    @Test
    fun detectsImageUrlsContentTypesAndBlockedDownloads() {
        assertTrue(UrlSanitizer.isLikelyImageUrl("https://cdn.example.com/banner.PNG?v=2"))
        assertTrue(UrlSanitizer.isLikelyImageUrl("https://cdn.example.com/creative.webp"))
        assertFalse(UrlSanitizer.isLikelyImageUrl("https://promo.example.com/landing.html"))

        assertTrue(UrlSanitizer.isImageContentType("image/png; charset=utf-8"))
        assertTrue(UrlSanitizer.isImageContentType("IMAGE/WEBP"))
        assertFalse(UrlSanitizer.isImageContentType("text/html; charset=utf-8"))

        assertTrue(UrlSanitizer.isBlockedDownload("https://evil.com/app.apk", null))
        assertTrue(UrlSanitizer.isBlockedDownload("https://evil.com/file", "application/vnd.android.package-archive"))
        assertTrue(
            UrlSanitizer.isBlockedDownload(
                "https://evil.com/file",
                "application/vnd.android.package-archive; charset=utf-8"
            )
        )
        assertFalse(UrlSanitizer.isBlockedDownload("https://example.com/page", "text/html"))
    }

    @Test
    fun enforcesDefensiveCopyAndUnmodifiableCollectionsOnPublicModels() {
        val mutableGallery = mutableListOf("https://cdn.example.com/1.jpg")
        val metadata = AffiliateMetadata(
            platform = AffiliatePlatform.SHOPEE,
            galleryUrls = mutableGallery
        )
        mutableGallery.add("https://cdn.example.com/injected.jpg")
        assertEquals(listOf("https://cdn.example.com/1.jpg"), metadata.galleryUrls)

        var galleryMutationThrew = false
        try {
            (metadata.galleryUrls as MutableList<*>).clear()
        } catch (_: UnsupportedOperationException) {
            galleryMutationThrew = true
        }
        assertTrue("AffiliateMetadata.galleryUrls must be unmodifiable", galleryMutationThrew)

        val config = UrlAdsConfig.Builder()
            .allowedDomains(setOf("example.com"))
            .blockedDomains(setOf("bad.example.com"))
            .build()

        var allowedMutationThrew = false
        try {
            (config.allowedDomains as MutableSet<*>).clear()
        } catch (_: UnsupportedOperationException) {
            allowedMutationThrew = true
        }
        assertTrue("UrlAdsConfig.allowedDomains must be unmodifiable", allowedMutationThrew)

        var blockedMutationThrew = false
        try {
            (config.blockedDomains as MutableSet<*>).clear()
        } catch (_: UnsupportedOperationException) {
            blockedMutationThrew = true
        }
        assertTrue("UrlAdsConfig.blockedDomains must be unmodifiable", blockedMutationThrew)

        var allDomainsMutationThrew = false
        try {
            (AffiliatePlatform.ALL_DOMAINS as MutableSet<*>).clear()
        } catch (_: UnsupportedOperationException) {
            allDomainsMutationThrew = true
        }
        assertTrue("AffiliatePlatform.ALL_DOMAINS must be unmodifiable", allDomainsMutationThrew)
    }

    @Test
    fun redactsQueryStringsAndEscapesImageWrapperHtml() {
        assertEquals(
            "https://promo.example.com/ad",
            UrlSanitizer.redactForLogging("https://promo.example.com/ad?token=secret&user=123#frag")
        )

        val html = ImageHtmlWrapper.buildHtml(
            imageUrl = "https://cdn.example.com/ad.png?a=1&b=\"x\"",
            clickUrl = "https://example.com/click?q=<script>",
            altText = "Promo \"Best\""
        )
        assertFalse(html.contains("<script>"))
        assertTrue(html.contains("&amp;"))
        assertTrue(html.contains("&quot;"))
        assertTrue(html.contains("#0B0D12"))
        assertTrue(html.contains("object-fit: contain"))
    }
}
