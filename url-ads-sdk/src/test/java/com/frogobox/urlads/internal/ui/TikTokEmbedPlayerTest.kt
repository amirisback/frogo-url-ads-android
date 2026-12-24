package com.frogobox.urlads.internal.ui

import com.frogobox.urlads.model.AffiliateMetadata
import com.frogobox.urlads.model.AffiliatePlatform
import com.frogobox.urlads.model.UrlAdsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TikTokEmbedPlayerTest {

    private val videoUrl = "https://www.tiktok.com/@scout2015/video/6718335390845095173"
    private val videoId = "6718335390845095173"
    private val config = UrlAdsConfig.Builder().build()

    @Test
    fun extractsVideoIdOnlyFromFullTikTokVideoLinks() {
        assertEquals(videoId, AffiliatePlatform.extractTikTokVideoId("$videoUrl?is_from_webapp=1"))
        assertEquals(videoId, AffiliatePlatform.extractTikTokVideoId("https://m.tiktok.com/@scout2015/video/$videoId/"))
        listOf(
            null,
            "https://vt.tiktok.com/ZSabc/",
            "https://www.tiktok.com/@scout2015",
            "https://www.tiktok.com/@scout2015/video/abc",
            "https://www.tiktok.com/@scout2015/video/123%22onload",
            "https://evil-tiktok.com/@scout2015/video/$videoId"
        ).forEach { assertNull(it, AffiliatePlatform.extractTikTokVideoId(it)) }
    }

    @Test
    fun usesVideoFromProductAdOrFromAdUrl() {
        val product = AffiliateMetadata(platform = AffiliatePlatform.TOKOPEDIA, videoUrl = videoUrl)
        assertEquals(videoId, TikTokEmbedPlayer.resolveVideoId(product, "https://www.tokopedia.com/toko/kaos", config))
        assertEquals(videoId, TikTokEmbedPlayer.resolveVideoId(null, videoUrl, config))
    }

    @Test
    fun keepsExplicitVideoFileOverTikTokAdUrl() {
        val metadata = AffiliateMetadata(
            platform = AffiliatePlatform.TIKTOK,
            videoUrl = "https://cdn.example.com/promo.mp4"
        )
        assertNull(TikTokEmbedPlayer.resolveVideoId(metadata, videoUrl, config))
    }

    @Test
    fun respectsAllowedDomains() {
        val restricted = UrlAdsConfig.Builder().allowedDomains(setOf("tokopedia.com")).build()
        val product = AffiliateMetadata(platform = AffiliatePlatform.TOKOPEDIA, videoUrl = videoUrl)
        assertNull(TikTokEmbedPlayer.resolveVideoId(product, "https://www.tokopedia.com/toko/kaos", restricted))
    }

    @Test
    fun hostPageLoadsMutedOfficialPlayer() {
        val html = TikTokEmbedPlayer.buildHostHtml(videoId)
        assertTrue(html.contains("src=\"https://www.tiktok.com/player/v1/$videoId?autoplay=1&amp;"))
        assertTrue(html.contains("force_muted=1"))
    }
}
