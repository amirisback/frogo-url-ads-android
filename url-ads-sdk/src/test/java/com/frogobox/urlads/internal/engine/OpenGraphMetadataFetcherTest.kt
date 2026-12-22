package com.frogobox.urlads.internal.engine

import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.model.UrlAdsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class OpenGraphMetadataFetcherTest {

    @Test
    fun parsesPlayStoreOpenGraphImageTitleAndDescription() {
        val html = """
            <!doctype html>
            <html><head>
              <meta property="og:title" content="Beat Pulse Tile: Piano Rhythm - Apps on Google Play">
              <meta property="og:description" content="Tap, slice &amp; shoot to the beat! Battle the bot">
              <meta property="og:image" content="https://play-lh.googleusercontent.com/abc123=s0-br30">
              <meta name="twitter:image" content="https://play-lh.googleusercontent.com/fallback=w600">
            </head><body></body></html>
        """.trimIndent()
        val config = UrlAdsConfig.Builder().build()

        val meta = OpenGraphMetadataFetcher.parseHeadHtml(
            html = html,
            baseUrl = "https://play.google.com/store/apps/details?id=com.example",
            config = config
        )

        assertEquals("Beat Pulse Tile: Piano Rhythm", meta.title)
        assertEquals("Tap, slice & shoot to the beat! Battle the bot", meta.description)
        assertEquals("https://play-lh.googleusercontent.com/abc123=s0-br30", meta.imageUrl)
        assertNull(meta.videoUrl)
        assertTrue(meta.hasMedia)
    }

    @Test
    fun readsLargePlayStoreStyleHeadBeyond256KbAndStopsAtHeadClose() {
        val padding = "a".repeat(350 * 1024)
        val html = "<html><head><style>$padding</style>" +
            "<meta property=\"og:image\" content=\"https://play-lh.googleusercontent.com/real_icon=s0-br30\">" +
            "</head><body>should-not-be-read</body></html>"
        val stream = ByteArrayInputStream(html.toByteArray(Charsets.UTF_8))

        val head = OpenGraphMetadataFetcher.readHeadBounded(stream, 2 * 1024 * 1024)

        assertTrue(head.endsWith("</head>"))
        assertFalse(head.contains("should-not-be-read"))

        val meta = OpenGraphMetadataFetcher.parseHeadHtml(
            html = head,
            baseUrl = "https://play.google.com/store/apps/details?id=com.example",
            config = UrlAdsConfig.Builder().build()
        )
        assertEquals("https://play-lh.googleusercontent.com/real_icon=s0-br30", meta.imageUrl)
    }

    @Test
    fun handlesChunkBoundaryHeadCloseTag() {
        val prefixLen = (16 * 1024) - 3
        val html = "x".repeat(prefixLen) + "</HEAD><body>body-ignored</body>"
        val stream = ByteArrayInputStream(html.toByteArray(Charsets.UTF_8))

        val head = OpenGraphMetadataFetcher.readHeadBounded(stream, 64 * 1024)

        assertTrue(head.endsWith("</HEAD>"))
        assertFalse(head.contains("body-ignored"))
    }

    @Test
    fun ignoresGenericShopeeHomepagePlaceholderImage() {
        val html = """
            <html><head>
              <meta property="og:title" content="Shopee Indonesia">
              <meta property="og:image" content="https://deo.shopeemobile.com/shopee/shopee-mobilemall-live-sg/homepagefe/26c9324913c021677768c36975d635ef.png">
            </head></html>
        """.trimIndent()
        val meta = OpenGraphMetadataFetcher.parseHeadHtml(
            html = html,
            baseUrl = "https://s.shopee.co.id/2BHPtm46t8",
            config = UrlAdsConfig.Builder().build()
        )

        assertNull(meta.imageUrl)
        assertFalse(meta.hasMedia)
    }

    @Test
    fun handlesReversedAttributeOrderAndDirectVideoMeta() {
        val html = """
            <html><head>
              <meta content="https://cdn.example.com/promo.mp4?v=1" property="og:video:secure_url" />
              <meta content="https://cdn.example.com/poster.webp" name="twitter:image" />
            </head></html>
        """.trimIndent()
        val config = UrlAdsConfig.Builder().build()

        val meta = OpenGraphMetadataFetcher.parseHeadHtml(
            html = html,
            baseUrl = "https://example.com/deal",
            config = config
        )

        assertEquals("https://cdn.example.com/poster.webp", meta.imageUrl)
        assertEquals("https://cdn.example.com/promo.mp4?v=1", meta.videoUrl)
    }

    @Test
    fun dropsUnsafeSchemesAndNonDirectVideoUrls() {
        val html = """
            <html><head>
              <meta property="og:image" content="javascript:alert(1)">
              <meta property="og:video" content="https://www.youtube.com/watch?v=dQw4w9WgXcQ">
            </head></html>
        """.trimIndent()
        val config = UrlAdsConfig.Builder().build()

        val meta = OpenGraphMetadataFetcher.parseHeadHtml(
            html = html,
            baseUrl = "https://example.com/page",
            config = config
        )

        assertNull(meta.imageUrl)
        assertNull(meta.videoUrl)
        assertFalse(meta.hasMedia)

        assertTrue(UrlSanitizer.isLikelyDirectVideoUrl("https://cdn.example.com/clip.MP4?token=1"))
        assertTrue(UrlSanitizer.isLikelyDirectVideoUrl("https://cdn.example.com/clip.webm"))
        assertTrue(UrlSanitizer.isLikelyDirectVideoUrl("https://cdn.example.com/stream.m3u8"))
        assertFalse(UrlSanitizer.isLikelyDirectVideoUrl("https://www.youtube.com/watch?v=123"))
    }
}
