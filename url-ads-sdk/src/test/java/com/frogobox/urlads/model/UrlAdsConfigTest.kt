package com.frogobox.urlads.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class UrlAdsConfigTest {

    @Test
    fun defaultsAdhereToPlayStoreBetterAdsAndHttpsOnly() {
        val config = UrlAdsConfig.Builder().build()

        assertEquals(RotationStrategy.SEQUENTIAL, config.rotationStrategy)
        assertEquals(3, config.defaultCloseDelaySeconds)
        assertEquals(10_000L, config.loadTimeoutMillis)
        assertEquals(2, config.maxFallbackAttempts)
        assertEquals(0, config.cooldownSeconds)
        assertNull(config.maxImpressionsPerSession)
        assertFalse(config.allowHttp)
        assertEquals(ClickBehavior.EXTERNAL_BROWSER, config.clickBehavior)
        assertEquals(emptySet<String>(), config.allowedDomains)
        assertEquals(emptySet<String>(), config.blockedDomains)
        assertFalse(config.enableDebugLogging)
    }

    @Test
    fun clampsOutOfRangeValuesSafely() {
        val highConfig = UrlAdsConfig.Builder()
            .defaultCloseDelaySeconds(25)
            .loadTimeoutMillis(99_000L)
            .maxFallbackAttempts(99)
            .cooldownSeconds(-10)
            .maxImpressionsPerSession(0)
            .build()

        // Play Store Better Ads: max 5 seconds
        assertEquals(5, highConfig.defaultCloseDelaySeconds)
        assertEquals(30_000L, highConfig.loadTimeoutMillis)
        assertEquals(5, highConfig.maxFallbackAttempts)
        assertEquals(0, highConfig.cooldownSeconds)
        assertNull(highConfig.maxImpressionsPerSession)

        val lowConfig = UrlAdsConfig.Builder()
            .defaultCloseDelaySeconds(-3)
            .loadTimeoutMillis(500L)
            .maxFallbackAttempts(-2)
            .maxImpressionsPerSession(-5)
            .build()

        assertEquals(0, lowConfig.defaultCloseDelaySeconds)
        assertEquals(3_000L, lowConfig.loadTimeoutMillis)
        assertEquals(0, lowConfig.maxFallbackAttempts)
        assertNull(lowConfig.maxImpressionsPerSession)
    }

    @Test
    fun clampsPerItemDurationSecondsAndWeight() {
        val itemOver = UrlAdItem(
            url = "https://example.com/a",
            durationSeconds = 15,
            weight = 0
        )
        assertEquals(5, itemOver.durationSeconds)
        assertEquals(1, itemOver.weight)

        val itemUnder = UrlAdItem(
            url = "https://example.com/b",
            durationSeconds = -2,
            weight = -7
        )
        assertEquals(0, itemUnder.durationSeconds)
        assertEquals(1, itemUnder.weight)

        val config = UrlAdsConfig.Builder().defaultCloseDelaySeconds(3).build()
        assertEquals(5, config.resolveCloseDelaySeconds(itemOver))
        assertEquals(0, config.resolveCloseDelaySeconds(itemUnder))
        assertEquals(3, config.resolveCloseDelaySeconds(UrlAdItem.fromUrl("https://example.com/c")))
    }

    @Test
    fun normalizesDomainsAndMergesStructuredSourcesWithSimpleUrls() {
        val config = UrlAdsConfig.Builder()
            .adSources(listOf(UrlAdItem(id = "s1", url = "https://a.example.com")))
            .urls(listOf("https://b.example.com"))
            .allowedDomains(setOf("  *.Example.COM. ", "", "   "))
            .blockedDomains(setOf(".Bad.Example.com "))
            .build()

        assertEquals(2, config.adSources.size)
        assertEquals("s1", config.adSources[0].id)
        assertEquals("https://b.example.com", config.adSources[1].url)
        assertEquals(setOf("example.com"), config.allowedDomains)
        assertEquals(setOf("bad.example.com"), config.blockedDomains)
    }

    @Test
    fun enforcesDefensiveImmutabilityOnExposedCollections() {
        val mutableGallery = mutableListOf("https://cdn.example.com/1.jpg")
        val metadata = AffiliateMetadata(
            platform = AffiliatePlatform.SHOPEE,
            galleryUrls = mutableGallery
        )
        mutableGallery.add("https://cdn.example.com/injected.jpg")
        assertEquals(listOf("https://cdn.example.com/1.jpg"), metadata.galleryUrls)

        val galleryAsMutable = metadata.galleryUrls as? MutableList<String>
        if (galleryAsMutable != null) {
            var threw = false
            try {
                galleryAsMutable.add("https://cdn.example.com/2.jpg")
            } catch (_: UnsupportedOperationException) {
                threw = true
            }
            assertEquals("AffiliateMetadata.galleryUrls must be unmodifiable", true, threw)
        }

        val allDomainsAsMutable = AffiliatePlatform.ALL_DOMAINS as? MutableSet<String>
        if (allDomainsAsMutable != null) {
            var threw = false
            try {
                allDomainsAsMutable.add("evil.example.com")
            } catch (_: UnsupportedOperationException) {
                threw = true
            }
            assertEquals("AffiliatePlatform.ALL_DOMAINS must be unmodifiable", true, threw)
        }

        val config = UrlAdsConfig.Builder()
            .allowedDomains(setOf("example.com"))
            .blockedDomains(setOf("bad.example.com"))
            .build()
        val allowedAsMutable = config.allowedDomains as? MutableSet<String>
        if (allowedAsMutable != null) {
            var threw = false
            try {
                allowedAsMutable.add("evil.example.com")
            } catch (_: UnsupportedOperationException) {
                threw = true
            }
            assertEquals("UrlAdsConfig.allowedDomains must be unmodifiable", true, threw)
        }
        val blockedAsMutable = config.blockedDomains as? MutableSet<String>
        if (blockedAsMutable != null) {
            var threw = false
            try {
                blockedAsMutable.add("other.example.com")
            } catch (_: UnsupportedOperationException) {
                threw = true
            }
            assertEquals("UrlAdsConfig.blockedDomains must be unmodifiable", true, threw)
        }
    }
}
