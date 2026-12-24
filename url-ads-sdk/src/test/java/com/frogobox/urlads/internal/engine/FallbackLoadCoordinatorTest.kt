package com.frogobox.urlads.internal.engine

import com.frogobox.urlads.model.AdContentType
import com.frogobox.urlads.model.AffiliateMetadata
import com.frogobox.urlads.model.AffiliatePlatform
import com.frogobox.urlads.model.RotationStrategy
import com.frogobox.urlads.model.UrlAdErrorCode
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FallbackLoadCoordinatorTest {

    private val ad1 = UrlAdItem(id = "ad-1", url = "https://example.com/1")
    private val ad2 = UrlAdItem(id = "ad-2", url = "https://example.com/2")
    private val ad3 = UrlAdItem(id = "ad-3", url = "https://example.com/3")
    private val ad4 = UrlAdItem(id = "ad-4", url = "https://example.com/4")

    @Test
    fun fallsBackAutomaticallyWhenPrimaryFailsAndLoadsSecondCandidate() {
        val tried = mutableListOf<String>()
        val coordinator = FallbackLoadCoordinator(
            rotationEngine = AdRotationEngine(),
            hostResolver = { true },
            prober = UrlPreflightProber { url, _ ->
                tried.add(url)
                if (url == ad1.url) {
                    ProbeResult.Failure(UrlAdErrorCode.WEB_RENDER_ERROR, "HTTP 500")
                } else {
                    ProbeResult.Success(url, 200, "text/html")
                }
            }
        )
        val config = UrlAdsConfig.Builder()
            .rotationStrategy(RotationStrategy.SEQUENTIAL)
            .maxFallbackAttempts(2)
            .build()

        val outcome = coordinator.executeLoad(listOf(ad1, ad2), config)
        assertTrue(outcome is LoadOutcome.Loaded)
        val loaded = outcome as LoadOutcome.Loaded
        assertEquals("ad-2", loaded.preparedAd.adItem.id)
        assertEquals(AdContentType.WEB_PAGE, loaded.preparedAd.resolvedContentType)
        assertEquals(listOf(ad1.url, ad2.url), tried)
    }

    @Test
    fun stopsAfterMaxFallbackAttemptsAndReturnsAllFallbacksFailed() {
        val tried = mutableListOf<String>()
        val coordinator = FallbackLoadCoordinator(
            rotationEngine = AdRotationEngine(),
            hostResolver = { true },
            prober = UrlPreflightProber { url, _ ->
                tried.add(url)
                if (url == ad4.url) {
                    ProbeResult.Success(url, 200, "text/html")
                } else {
                    ProbeResult.Failure(UrlAdErrorCode.WEB_RENDER_ERROR, "HTTP 503")
                }
            }
        )
        // 1 initial + 2 fallbacks = 3 attempts max; ad4 is 4th so it is not reached
        val config = UrlAdsConfig.Builder()
            .rotationStrategy(RotationStrategy.SEQUENTIAL)
            .maxFallbackAttempts(2)
            .build()

        val outcome = coordinator.executeLoad(listOf(ad1, ad2, ad3, ad4), config)
        assertTrue(outcome is LoadOutcome.Failed)
        assertEquals(UrlAdErrorCode.ALL_FALLBACKS_FAILED, (outcome as LoadOutcome.Failed).error.code)
        assertEquals(3, tried.size)
        assertEquals(listOf(ad1.url, ad2.url, ad3.url), tried)
    }

    @Test
    fun doesNotRepeatCandidatesWhenPoolSmallerThanMaxFallbackAttempts() {
        val tried = mutableListOf<String>()
        val coordinator = FallbackLoadCoordinator(
            rotationEngine = AdRotationEngine(),
            hostResolver = { true },
            prober = UrlPreflightProber { url, _ ->
                tried.add(url)
                ProbeResult.Failure(UrlAdErrorCode.WEB_RENDER_ERROR, "HTTP 404")
            }
        )
        val config = UrlAdsConfig.Builder()
            .rotationStrategy(RotationStrategy.SEQUENTIAL)
            .maxFallbackAttempts(5)
            .build()

        val outcome = coordinator.executeLoad(listOf(ad1, ad2), config)
        assertTrue(outcome is LoadOutcome.Failed)
        assertEquals(UrlAdErrorCode.ALL_FALLBACKS_FAILED, (outcome as LoadOutcome.Failed).error.code)
        assertEquals(2, tried.size)
        assertEquals(setOf(ad1.url, ad2.url), tried.toSet())
    }

    @Test
    fun singleCandidateTimeoutSurfacesLoadTimeoutErrorCode() {
        val coordinator = FallbackLoadCoordinator(
            rotationEngine = AdRotationEngine(),
            hostResolver = { true },
            prober = UrlPreflightProber { _, _ ->
                ProbeResult.Failure(UrlAdErrorCode.LOAD_TIMEOUT, "Timed out")
            }
        )
        val config = UrlAdsConfig.Builder()
            .maxFallbackAttempts(2)
            .build()

        val outcome = coordinator.executeLoad(listOf(ad1), config)
        assertTrue(outcome is LoadOutcome.Failed)
        assertEquals(UrlAdErrorCode.LOAD_TIMEOUT, (outcome as LoadOutcome.Failed).error.code)
    }

    @Test
    fun autoDetectsImageContentTypeFromHttpHeaderOrUrlExtension() {
        val coordinator = FallbackLoadCoordinator(
            rotationEngine = AdRotationEngine(),
            hostResolver = { true },
            prober = UrlPreflightProber { url, _ ->
                if (url.endsWith("/dynamic-banner")) {
                    ProbeResult.Success(url, 200, "image/png")
                } else {
                    ProbeResult.Success(url, 200, "application/octet-stream")
                }
            }
        )
        val config = UrlAdsConfig.Builder().build()

        val headerImg = UrlAdItem(id = "img-hdr", url = "https://cdn.example.com/dynamic-banner")
        val res1 = coordinator.executeLoad(listOf(headerImg), config) as LoadOutcome.Loaded
        assertEquals(AdContentType.IMAGE, res1.preparedAd.resolvedContentType)

        val extImg = UrlAdItem(id = "img-ext", url = "https://cdn.example.com/hero.webp")
        val res2 = coordinator.executeLoad(listOf(extImg), config) as LoadOutcome.Loaded
        assertEquals(AdContentType.IMAGE, res2.preparedAd.resolvedContentType)
    }

    @Test
    fun respectsCancellationAndStopsProbing() {
        var cancelled = false
        val tried = mutableListOf<String>()
        val coordinator = FallbackLoadCoordinator(
            rotationEngine = AdRotationEngine(),
            hostResolver = { true },
            prober = UrlPreflightProber { url, _ ->
                tried.add(url)
                cancelled = true
                ProbeResult.Failure(UrlAdErrorCode.WEB_RENDER_ERROR, "HTTP 500")
            }
        )
        val config = UrlAdsConfig.Builder().maxFallbackAttempts(3).build()

        val outcome = coordinator.executeLoad(listOf(ad1, ad2, ad3), config, isCancelled = { cancelled })
        assertEquals(LoadOutcome.Cancelled, outcome)
        assertEquals(1, tried.size)
    }

    @Test
    fun affiliateCardSkipsHttpPreflightAndResolvesImmediately() {
        var proberCalls = 0
        val coordinator = FallbackLoadCoordinator(
            rotationEngine = AdRotationEngine(),
            hostResolver = { true },
            prober = UrlPreflightProber { _, _ ->
                proberCalls++
                ProbeResult.Failure(UrlAdErrorCode.WEB_RENDER_ERROR, "Should not probe affiliate card")
            }
        )
        val config = UrlAdsConfig.Builder()
            .allowedDomains(AffiliatePlatform.ALL_DOMAINS)
            .build()

        val shopeeAuto = UrlAdItem(
            id = "shopee_1",
            url = "https://s.shopee.co.id/2BHPtm46t8",
            title = "Hijab Instan",
            affiliate = AffiliateMetadata(platform = AffiliatePlatform.SHOPEE, price = "21,8RB")
        )
        val outcome = coordinator.executeLoad(listOf(shopeeAuto), config)
        assertTrue(outcome is LoadOutcome.Loaded)
        val loaded = outcome as LoadOutcome.Loaded
        assertEquals(AdContentType.AFFILIATE_CARD, loaded.preparedAd.resolvedContentType)
        assertEquals("https://s.shopee.co.id/2BHPtm46t8", loaded.preparedAd.resolvedUrl)
        assertEquals(0, proberCalls)
    }

    @Test
    fun affiliateCardStillRejectsDisallowedDomainOrScheme() {
        val coordinator = FallbackLoadCoordinator(
            rotationEngine = AdRotationEngine(),
            hostResolver = { true },
            prober = UrlPreflightProber { url, _ -> ProbeResult.Success(url, 200, "text/html") }
        )
        val config = UrlAdsConfig.Builder()
            .allowedDomains(AffiliatePlatform.SHOPEE.defaultDomains)
            .build()

        val disallowed = UrlAdItem(
            id = "bad_aff",
            url = "https://evil-shopee.co.id/phish",
            contentType = AdContentType.AFFILIATE_CARD
        )
        val outcome = coordinator.executeLoad(listOf(disallowed), config)
        assertTrue(outcome is LoadOutcome.Failed)
    }

    @Test
    fun playStorePromoCardResolvesImmediatelyWithinAllDomains() {
        var proberCalls = 0
        val coordinator = FallbackLoadCoordinator(
            rotationEngine = AdRotationEngine(),
            hostResolver = { true },
            prober = UrlPreflightProber { _, _ ->
                proberCalls++
                ProbeResult.Failure(UrlAdErrorCode.WEB_RENDER_ERROR, "Should not probe Play Store card")
            }
        )
        val config = UrlAdsConfig.Builder()
            .allowedDomains(AffiliatePlatform.ALL_DOMAINS)
            .build()

        val playUrl = "https://play.google.com/store/apps/details?id=com.cocopocinki.piano.tiles.game.beatpulsetilepianorhythm"
        val playItem = UrlAdItem(
            id = "playstore_1",
            url = playUrl,
            title = "Beat Pulse Tile: Piano Rhythm",
            affiliate = AffiliateMetadata(platform = AffiliatePlatform.PLAY_STORE, price = "Gratis")
        )
        val outcome = coordinator.executeLoad(listOf(playItem), config)
        assertTrue(outcome is LoadOutcome.Loaded)
        val loaded = outcome as LoadOutcome.Loaded
        assertEquals(AdContentType.AFFILIATE_CARD, loaded.preparedAd.resolvedContentType)
        assertEquals(playUrl, loaded.preparedAd.resolvedUrl)
        assertEquals(0, proberCalls)
    }

    @Test
    fun autoDetectsSocialAndCreatorUrlsWithoutManualAffiliateMetadata() {
        var proberCalls = 0
        val coordinator = FallbackLoadCoordinator(
            rotationEngine = AdRotationEngine(),
            hostResolver = { true },
            prober = UrlPreflightProber { _, _ ->
                proberCalls++
                ProbeResult.Failure(UrlAdErrorCode.WEB_RENDER_ERROR, "Should not preflight social card")
            }
        )
        val config = UrlAdsConfig.Builder()
            .allowedDomains(AffiliatePlatform.ALL_DOMAINS)
            .build()

        val urls = listOf(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://www.tiktok.com/@tiktok",
            "https://www.instagram.com/instagram/",
            "https://x.com/android",
            "https://lynk.id/frogobox"
        )
        urls.forEach { rawUrl ->
            val outcome = coordinator.executeLoad(listOf(UrlAdItem.fromUrl(rawUrl)), config)
            assertTrue("Expected Loaded for $rawUrl", outcome is LoadOutcome.Loaded)
            assertEquals(
                AdContentType.AFFILIATE_CARD,
                (outcome as LoadOutcome.Loaded).preparedAd.resolvedContentType
            )
        }
        assertEquals(0, proberCalls)
    }

    @Test
    fun affiliateCardsFailWithNetworkUnavailableWhenHostsDoNotResolve() {
        val outcome = coordinatorResolving { false }.executeLoad(
            listOf(shopeeCard("a", "s.shopee.co.id"), shopeeCard("b", "shopee.co.id")),
            UrlAdsConfig.Builder().build()
        )

        assertEquals(UrlAdErrorCode.NETWORK_UNAVAILABLE, (outcome as LoadOutcome.Failed).error.code)
    }

    @Test
    fun affiliateCardFallsBackToNextItemWhenItsHostDoesNotResolve() {
        val outcome = coordinatorResolving { it == "shopee.co.id" }.executeLoad(
            listOf(shopeeCard("a", "s.shopee.co.id"), shopeeCard("b", "shopee.co.id")),
            UrlAdsConfig.Builder().build()
        )

        assertEquals("b", (outcome as LoadOutcome.Loaded).preparedAd.adItem.id)
    }

    private fun shopeeCard(id: String, host: String) =
        UrlAdItem(id = id, url = "https://$host/item", contentType = AdContentType.AFFILIATE_CARD)

    private fun coordinatorResolving(hostResolver: HostResolver) = FallbackLoadCoordinator(
        rotationEngine = AdRotationEngine(),
        prober = { _, _ -> error("Affiliate cards must not be probed") },
        hostResolver = hostResolver
    )
}
