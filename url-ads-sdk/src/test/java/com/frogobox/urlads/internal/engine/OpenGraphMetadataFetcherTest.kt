package com.frogobox.urlads.internal.engine

import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.model.UrlAdsConfig
import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.net.InetSocketAddress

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
    fun parsesPlayStoreScreenshotsPreferringHighResSrcsetAndExcludingAppIcon() {
        val html = """
            <!doctype html>
            <html><head>
              <meta property="og:title" content="Beat Pulse Tile: Piano Rhythm - Apps on Google Play">
              <meta property="og:image" content="https://play-lh.googleusercontent.com/pcsb/ICON_ASSET=s0-br30">
            </head><body>
              <img src="https://play-lh.googleusercontent.com/pcsb/ICON_ASSET=w240-h480" alt="Icon image" itemprop="image" />
              <img src="https://play-lh.googleusercontent.com/pcsb/SHOT_ONE=w526-h296" srcset="https://play-lh.googleusercontent.com/pcsb/SHOT_ONE=w1052-h592 2x" alt="Screenshot 1 dari 24" itemprop="image" />
              <img src="https://play-lh.googleusercontent.com/pcsb/SHOT_TWO=w526-h296" srcset="https://play-lh.googleusercontent.com/pcsb/SHOT_TWO=w1052-h592 2x" alt="Screenshot 2 dari 24" itemprop="image" />
              <img src="https://play-lh.googleusercontent.com/pcsb/SHOT_ONE=w526-h296" alt="Screenshot 1 duplicate" itemprop="image" />
            </body></html>
        """.trimIndent()
        val stream = ByteArrayInputStream(html.toByteArray(Charsets.UTF_8))
        val sliced = OpenGraphMetadataFetcher.readHeadBounded(
            stream = stream,
            maxBytes = 256 * 1024,
            extraBytesAfterHead = 32 * 1024
        )
        val config = UrlAdsConfig.Builder().build()

        val meta = OpenGraphMetadataFetcher.parseHeadHtml(
            html = sliced,
            baseUrl = "https://play.google.com/store/apps/details?id=com.example.game",
            config = config
        )

        assertEquals("https://play-lh.googleusercontent.com/pcsb/ICON_ASSET=s0-br30", meta.imageUrl)
        assertEquals(
            listOf(
                "https://play-lh.googleusercontent.com/pcsb/SHOT_ONE=w1052-h592",
                "https://play-lh.googleusercontent.com/pcsb/SHOT_TWO=w1052-h592"
            ),
            meta.screenshotUrls
        )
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

    @Test
    fun cleansYouTubeTitleSuffixAndProvidesDeterministicVideoThumbnailFallback() {
        val html = """
            <html><head>
              <meta property="og:title" content="Belajar Jetpack Compose - YouTube">
            </head></html>
        """.trimIndent()
        val config = UrlAdsConfig.Builder()
            .allowedDomains(com.frogobox.urlads.model.AffiliatePlatform.ALL_DOMAINS)
            .build()

        val meta = OpenGraphMetadataFetcher.parseHeadHtml(
            html = html,
            baseUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            config = config
        )

        assertEquals("Belajar Jetpack Compose", meta.title)
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", meta.imageUrl)
    }

    @Test
    fun parsesYouTubeChannelPostHeadMetaAndOfficialRssVideoThumbnails() {
        val html = """
            <html><head><title>YouTube</title></head><body>
              <link rel="canonical" href="https://www.youtube.com/channel/UC_x5XG1OV2P6uZZ5FSM9Ttw">
              <meta property="og:title" content="Google for Developers">
              <meta property="og:image" content="https://yt3.googleusercontent.com/avatar123=s900-c-k-c0x00ffffff-no-rj">
              <meta property="og:description" content="Official channel for developers">
            </body></html>
        """.trimIndent()
        val config = UrlAdsConfig.Builder()
            .allowedDomains(com.frogobox.urlads.model.AffiliatePlatform.ALL_DOMAINS)
            .build()

        val meta = OpenGraphMetadataFetcher.parseHeadHtml(
            html = html,
            baseUrl = "https://www.youtube.com/@GoogleDevelopers",
            config = config
        )
        assertEquals("Google for Developers", meta.title)
        assertEquals("https://yt3.googleusercontent.com/avatar123=s900-c-k-c0x00ffffff-no-rj", meta.avatarUrl)
        assertEquals("UC_x5XG1OV2P6uZZ5FSM9Ttw", OpenGraphMetadataFetcher.extractYouTubeChannelId(html))

        val rss = """
            <feed>
              <entry><yt:videoId>tEteIRs6ma8</yt:videoId></entry>
              <entry><yt:videoId>OPCnNlEWd3o</yt:videoId></entry>
              <entry><yt:videoId>wNLnak_6GvQ</yt:videoId></entry>
            </feed>
        """.trimIndent()
        val thumbs = OpenGraphMetadataFetcher.parseYouTubeRssVideoThumbnails(rss, config)
        assertEquals(
            listOf(
                "https://i.ytimg.com/vi/tEteIRs6ma8/hqdefault.jpg",
                "https://i.ytimg.com/vi/OPCnNlEWd3o/hqdefault.jpg",
                "https://i.ytimg.com/vi/wNLnak_6GvQ/hqdefault.jpg"
            ),
            thumbs
        )
    }

    @Test
    fun rejectsLookalikePlayStoreAndScreenshotHosts() {
        val html = """
            <!doctype html>
            <html><head>
              <meta property="og:title" content="Fake App - Apps on Google Play">
              <meta property="og:image" content="https://play-lh.googleusercontent.com/icon=s0">
            </head><body>
              <img src="https://play-lh.googleusercontent.com/legit_shot=w526" alt="Screenshot 1" itemprop="image" />
              <img src="https://evil-play-lh.googleusercontent.com/spoof_shot=w526" alt="Screenshot 2" itemprop="image" />
              <img src="https://attacker.com/play-lh.googleusercontent.com/fake.png" alt="Screenshot 3" itemprop="image" />
            </body></html>
        """.trimIndent()
        val config = UrlAdsConfig.Builder().build()

        val spoofedBaseMeta = OpenGraphMetadataFetcher.parseHeadHtml(
            html = html,
            baseUrl = "https://evil-play.google.com.attacker.com/store/apps/details?id=com.evil",
            config = config
        )
        assertEquals("Fake App - Apps on Google Play", spoofedBaseMeta.title)
        assertTrue(
            "Lookalike Play Store host must not extract Play Store screenshots",
            spoofedBaseMeta.screenshotUrls.isEmpty()
        )

        val realPlayMeta = OpenGraphMetadataFetcher.parseHeadHtml(
            html = html,
            baseUrl = "https://play.google.com/store/apps/details?id=com.example",
            config = config
        )
        assertEquals("Fake App", realPlayMeta.title)
        assertEquals(
            listOf("https://play-lh.googleusercontent.com/legit_shot=w526"),
            realPlayMeta.screenshotUrls
        )
    }

    @Test
    fun isolatesOpenGraphCacheAcrossAllowedDomainPolicyChanges() {
        OpenGraphMetadataFetcher.clearCacheForTesting()
        val html = """
            <!doctype html>
            <html><head>
              <meta property="og:title" content="Policy Isolation Test">
              <meta property="og:image" content="https://cdn.external.example/banner.png">
            </head><body></body></html>
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        try {
            server.createContext("/card") { exchange ->
                exchange.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
                exchange.sendResponseHeaders(200, html.size.toLong())
                exchange.responseBody.use { it.write(html) }
            }
            server.start()

            val url = "http://127.0.0.1:${server.address.port}/card"
            val openConfig = UrlAdsConfig.Builder()
                .allowHttp(true)
                .build()
            val restrictedConfig = UrlAdsConfig.Builder()
                .allowHttp(true)
                .allowedDomains(setOf("127.0.0.1"))
                .build()

            val unrestricted = OpenGraphMetadataFetcher.fetch(url, openConfig)
            assertEquals("https://cdn.external.example/banner.png", unrestricted?.imageUrl)

            val restricted = OpenGraphMetadataFetcher.fetch(url, restrictedConfig)
            assertEquals("Policy Isolation Test", restricted?.title)
            assertNull(
                "Cached image from unrestricted policy must not leak under restricted allowedDomains",
                restricted?.imageUrl
            )
        } finally {
            server.stop(0)
            OpenGraphMetadataFetcher.clearCacheForTesting()
        }
    }

    @Test
    fun neverFetchesTokopediaOrTikTokPages() {
        listOf(
            "https://www.tokopedia.com/toko/kaos",
            "https://vt.tokopedia.com/t/ZSabc/",
            "https://tokopedia.link/abc",
            "https://vt.tiktok.com/ZSabc/",
            "https://www.tiktok.com/@user"
        ).forEach { url -> assertTrue(url, OpenGraphMetadataFetcher.isFetchProhibited(url)) }

        listOf("https://not-tiktok.com/a", "https://tokopedia.com.evil.example/a", "https://shopee.co.id/a")
            .forEach { url -> assertFalse(url, OpenGraphMetadataFetcher.isFetchProhibited(url)) }
    }
}
