package com.frogobox.urlads.api

import com.frogobox.urlads.internal.ui.AffiliateCardView
import com.frogobox.urlads.model.AdContentType
import com.frogobox.urlads.model.AffiliatePlatform
import com.frogobox.urlads.model.ClickBehavior
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class AffiliateCsvParserTest {

    @Test
    fun parsesShopeeAffiliateCsvWithQuotedCommasBomAndNbsp() {
        val csv = "\uFEFFID Produk,Nama Produk,Harga,Penjualan,Nama Toko,Komisi hingga,Komisi,Link Produk,Link Komisi Ekstra\r\n" +
            "50471598414,hijab instan khiban two tone,\"21,8RB\",4RB+,Lia_rismawanti,10%,Rp2.178,https://shopee.co.id/product/39832328/50471598414,https://s.shopee.co.id/2BHPtm46t8\r\n" +
            "57969166533,\"Telur Ayam Fresh 1kg - Segar, Tinggi Protein, Kemasan Standar\",\"10,0RB\",1,Ekyolshopp0877,50%,Rp5.000,https://shopee.co.id/product/146945979/57969166533,https://s.shopee.co.id/1gL9Ir60u5\r\n" +
            "55850049767,tas wanita elegant,\"16,5RB\",10RB+,GALERY\u00A0AUDREY,12%,Rp1.980,https://shopee.co.id/product/1043528632/55850049767,\r\n"

        val items = AffiliateCsvParser.parse(csv)
        assertEquals(3, items.size)

        val first = items[0]
        assertEquals("shopee_50471598414", first.id)
        assertEquals("https://s.shopee.co.id/2BHPtm46t8", first.url)
        assertEquals("https://s.shopee.co.id/2BHPtm46t8", first.clickUrl)
        assertEquals(AdContentType.AFFILIATE_CARD, first.contentType)
        assertEquals(ClickBehavior.EXTERNAL_BROWSER, first.clickBehavior)
        assertEquals("Beli di Shopee", first.ctaText)
        assertEquals(AffiliatePlatform.SHOPEE, first.affiliate?.platform)
        assertEquals("50471598414", first.affiliate?.productId)
        assertEquals("21,8RB", first.affiliate?.price)
        assertEquals("4RB+", first.affiliate?.soldCount)
        assertEquals("Lia_rismawanti", first.affiliate?.shopName)
        assertEquals("https://shopee.co.id/product/39832328/50471598414", first.affiliate?.productPageUrl)

        // Quoted field with embedded commas
        assertEquals("Telur Ayam Fresh 1kg - Segar, Tinggi Protein, Kemasan Standar", items[1].title)

        // Falls back to Link Produk when Link Komisi Ekstra is empty; normalizes NBSP in shop name
        assertEquals("https://shopee.co.id/product/1043528632/55850049767", items[2].url)
        assertNull(items[2].affiliate?.productPageUrl)
        assertEquals("GALERY AUDREY", items[2].affiliate?.shopName)

        // Commission values must never leak into toString/metadata
        assertTrue(!first.toString().contains("Rp2.178"))
        assertTrue(!first.toString().contains("10%"))
    }

    @Test
    fun parsesTikTokAffiliateCsvWithEnglishHeadersAndImage() {
        val csv = """
            Product ID,Product Name,Price,Sold,Shop Name,Commission,Affiliate Link,Image URL
            99112233,"Lip Tint ""Glossy"" Promo",39.000,12RB+,Beauty ID,15%,https://vt.tiktok.com/ZSY123abc/,https://p16-oec-va.ibyteimg.com/cover.jpg
            44556677,Mini Tripod,Rp85.000,500+,Gadget Store,8%,https://shop-id.tokopedia.com/view/product/44556677,
        """.trimIndent()

        val items = AffiliateCsvParser.parse(ByteArrayInputStream(csv.toByteArray(Charsets.UTF_8)))
        assertEquals(2, items.size)

        val first = items[0]
        assertEquals("tiktok_99112233", first.id)
        assertEquals("Lip Tint \"Glossy\" Promo", first.title)
        assertEquals("Beli di TikTok Shop", first.ctaText)
        assertEquals(AffiliatePlatform.TIKTOK, first.affiliate?.platform)
        assertEquals("https://vt.tiktok.com/ZSY123abc/", first.url)
        assertEquals("https://p16-oec-va.ibyteimg.com/cover.jpg", first.affiliate?.imageUrl)

        val second = items[1]
        assertEquals(AffiliatePlatform.TIKTOK, second.affiliate?.platform)
        assertNull(second.affiliate?.imageUrl)
    }

    @Test
    fun detectsAffiliatePlatformWithStrictDomainBoundaries() {
        assertEquals(AffiliatePlatform.SHOPEE, AffiliatePlatform.detect("https://s.shopee.co.id/2BHPtm46t8"))
        assertEquals(AffiliatePlatform.SHOPEE, AffiliatePlatform.detect("https://shopee.co.id/product/1/2"))
        assertEquals(AffiliatePlatform.SHOPEE, AffiliatePlatform.detect("https://shp.ee/abc123"))

        assertEquals(AffiliatePlatform.TIKTOK, AffiliatePlatform.detect("https://vt.tiktok.com/ZSabc/"))
        assertEquals(AffiliatePlatform.TIKTOK, AffiliatePlatform.detect("https://shop-id.tokopedia.com/item/1"))
        assertEquals(AffiliatePlatform.TIKTOK, AffiliatePlatform.detect("https://www.tiktok.com/@shop/video/1"))

        assertEquals(
            AffiliatePlatform.PLAY_STORE,
            AffiliatePlatform.detect(
                "https://play.google.com/store/apps/details?id=com.cocopocinki.piano.tiles.game.beatpulsetilepianorhythm"
            )
        )

        assertEquals(AffiliatePlatform.OTHER, AffiliatePlatform.detect("https://evil-shopee.co.id/phish"))
        assertEquals(AffiliatePlatform.OTHER, AffiliatePlatform.detect("https://not-tiktok.com/fake"))
        assertEquals(AffiliatePlatform.OTHER, AffiliatePlatform.detect("https://evil-play.google.com/store/apps/details?id=x"))
        assertEquals(AffiliatePlatform.OTHER, AffiliatePlatform.detect("https://evil-youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals(AffiliatePlatform.OTHER, AffiliatePlatform.detect("https://fake-instagram.com/user"))
        assertEquals(AffiliatePlatform.OTHER, AffiliatePlatform.detect("https://evil-x.com/user"))
        assertEquals(AffiliatePlatform.OTHER, AffiliatePlatform.detect("https://not-lynk.id/user"))
        assertEquals(AffiliatePlatform.OTHER, AffiliatePlatform.detect("https://example.com"))
    }

    @Test
    fun detectsSocialAndCreatorPlatformsAndExtractsHandlesAndYouTubeIds() {
        assertEquals(AffiliatePlatform.YOUTUBE, AffiliatePlatform.detect("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals(AffiliatePlatform.YOUTUBE, AffiliatePlatform.detect("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals(AffiliatePlatform.YOUTUBE, AffiliatePlatform.detect("https://www.youtube.com/@GoogleDevelopers"))
        assertEquals(AffiliatePlatform.TIKTOK_ACCOUNT, AffiliatePlatform.detect("https://www.tiktok.com/@frogobox"))
        assertEquals(AffiliatePlatform.INSTAGRAM, AffiliatePlatform.detect("https://www.instagram.com/frogobox/"))
        assertEquals(AffiliatePlatform.X, AffiliatePlatform.detect("https://x.com/android"))
        assertEquals(AffiliatePlatform.X, AffiliatePlatform.detect("https://twitter.com/android"))
        assertEquals(AffiliatePlatform.LYNK_ID, AffiliatePlatform.detect("https://lynk.id/frogobox"))

        assertEquals("dQw4w9WgXcQ", AffiliatePlatform.extractYouTubeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", AffiliatePlatform.extractYouTubeVideoId("https://youtu.be/dQw4w9WgXcQ?si=abc"))
        assertEquals("dQw4w9WgXcQ", AffiliatePlatform.extractYouTubeVideoId("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertNull(AffiliatePlatform.extractYouTubeVideoId("https://www.youtube.com/@GoogleDevelopers"))
        assertTrue(AffiliatePlatform.isYouTubeChannelUrl("https://www.youtube.com/@GoogleDevelopers"))

        assertEquals("@GoogleDevelopers", AffiliatePlatform.extractHandle("https://www.youtube.com/@GoogleDevelopers"))
        assertEquals("@frogobox", AffiliatePlatform.extractHandle("https://www.tiktok.com/@frogobox"))
        assertEquals("@frogobox", AffiliatePlatform.extractHandle("https://www.instagram.com/frogobox/"))
        assertNull(AffiliatePlatform.extractHandle("https://www.instagram.com/reel/abc123/"))
        assertEquals("@android", AffiliatePlatform.extractHandle("https://x.com/android"))
        assertEquals("@frogobox", AffiliatePlatform.extractHandle("https://lynk.id/frogobox/ebook"))
    }

    @Test
    fun parsesCsvRowsForYouTubeTikTokAccountInstagramXAndLynkId() {
        val csv = """
            ID Produk,Nama Produk,Platform,Link Produk
            yt1,Tutorial Kotlin,YouTube,https://www.youtube.com/watch?v=dQw4w9WgXcQ
            tt1,Akun Resmi,Akun TikTok,https://www.tiktok.com/@frogobox
            ig1,IG Resmi,Instagram,https://www.instagram.com/frogobox/
            x1,Akun X Resmi,X,https://x.com/android
            ln1,Ebook Kotlin,Lynk.id,https://lynk.id/frogobox
        """.trimIndent()

        val items = AffiliateCsvParser.parse(csv)
        assertEquals(5, items.size)
        assertEquals(AffiliatePlatform.YOUTUBE, items[0].affiliate?.platform)
        assertEquals("Tonton di YouTube", items[0].ctaText)
        assertEquals(AffiliatePlatform.TIKTOK_ACCOUNT, items[1].affiliate?.platform)
        assertEquals("Ikuti di TikTok", items[1].ctaText)
        assertEquals(AffiliatePlatform.INSTAGRAM, items[2].affiliate?.platform)
        assertEquals("Ikuti di Instagram", items[2].ctaText)
        assertEquals(AffiliatePlatform.X, items[3].affiliate?.platform)
        assertEquals("Ikuti di X", items[3].ctaText)
        assertEquals(AffiliatePlatform.LYNK_ID, items[4].affiliate?.platform)
        assertEquals("Buka di Lynk.id", items[4].ctaText)
    }

    @Test
    fun detectsTokopediaAndTikTokLinkTypes() {
        val expected = mapOf(
            "https://www.tokopedia.com/tokosaya/kaos-polos-hitam?extParam=x" to AffiliatePlatform.TOKOPEDIA,
            "https://www.tokopedia.com" to AffiliatePlatform.TOKOPEDIA,
            "https://www.tokopedia.com/find/kaos-polos" to AffiliatePlatform.TOKOPEDIA,
            "https://www.tokopedia.com/promo" to AffiliatePlatform.TOKOPEDIA,
            "https://tokopedia.link/abc123" to AffiliatePlatform.TOKOPEDIA,
            "https://tk.tokopedia.com/ZSabc/" to AffiliatePlatform.TOKOPEDIA,
            "https://www.tokopedia.com/tokosaya" to AffiliatePlatform.TOKOPEDIA_STORE,
            "https://tokopedia.com/tokosaya/" to AffiliatePlatform.TOKOPEDIA_STORE,
            "https://www.tokopedia.com/tokosaya/product" to AffiliatePlatform.TOKOPEDIA_STORE,
            "https://www.tiktok.com/@tokosaya" to AffiliatePlatform.TIKTOK_ACCOUNT,
            "https://shop-id.tokopedia.com/pdp/kaos-polos/1729590987281763136" to AffiliatePlatform.TIKTOK_PRODUCT,
            "https://shop.tiktok.com/view/product/1729590987281763136" to AffiliatePlatform.TIKTOK_PRODUCT,
            "https://shop.tiktok.com/us/pdp/t-shirt/1729590987281763136" to AffiliatePlatform.TIKTOK_PRODUCT,
            "https://www.tiktok.com/view/product/1729590987281763136" to AffiliatePlatform.TIKTOK_PRODUCT,
            "https://www.tiktok.com/@pdp/video/1" to AffiliatePlatform.TIKTOK,
            "https://vt.tiktok.com/ZSabc/" to AffiliatePlatform.TIKTOK,
            "https://vt.tokopedia.com/t/ZSabc-def/" to AffiliatePlatform.TIKTOK_PRODUCT,
            "https://evil-tokopedia.com/tokosaya" to AffiliatePlatform.OTHER,
            "https://tokopedia.com.evil.com/tokosaya" to AffiliatePlatform.OTHER
        )
        expected.forEach { (url, platform) ->
            assertEquals(url, platform, AffiliatePlatform.detect(url))
        }

        assertEquals("tokosaya", AffiliatePlatform.extractHandle("https://www.tokopedia.com/tokosaya"))
        assertNull(AffiliatePlatform.extractHandle("https://www.tokopedia.com/tokosaya/kaos-polos-hitam"))
        assertTrue(AffiliatePlatform.ALL_DOMAINS.containsAll(AffiliatePlatform.TOKOPEDIA.defaultDomains))
        assertTrue(AffiliatePlatform.ALL_DOMAINS.containsAll(AffiliatePlatform.TIKTOK_PRODUCT.defaultDomains))
    }

    @Test
    fun parsesCsvRowsForTokopediaAndTikTokLinkTypes() {
        val csv = """
            ID Produk,Nama Produk,Platform,Link Produk,Link Affiliate
            1,Kaos,,https://www.tokopedia.com/tokosaya/kaos-polos,
            2,Toko Saya,,https://www.tokopedia.com/tokosaya,
            3,Toko Shortlink,Toko Tokopedia,https://tokopedia.link/abc123,
            4,Kaos TikTok,,https://shop-id.tokopedia.com/pdp/kaos/123,
            5,Kaos Shortlink,Produk TikTok,https://vt.tiktok.com/ZSabc/,
            6,Kaos Affiliate,,,https://shop-id.tokopedia.com/pdp/kaos/123
            7,Kaos Tokopedia,Tokopedia,https://tokopedia.link/abc123,
        """.trimIndent()

        val items = AffiliateCsvParser.parse(csv)
        assertEquals(
            listOf(
                AffiliatePlatform.TOKOPEDIA,
                AffiliatePlatform.TOKOPEDIA_STORE,
                AffiliatePlatform.TOKOPEDIA_STORE,
                AffiliatePlatform.TIKTOK_PRODUCT,
                AffiliatePlatform.TIKTOK_PRODUCT,
                AffiliatePlatform.TIKTOK,
                AffiliatePlatform.TOKOPEDIA
            ),
            items.map { it.affiliate?.platform }
        )
        assertEquals("Beli di Tokopedia", items[0].ctaText)
        assertEquals("Kunjungi Toko", items[1].ctaText)
        assertEquals("Lihat di TikTok Shop", items[3].ctaText)
        assertEquals("Beli di TikTok Shop", items[5].ctaText)
    }

    @Test
    fun keepsVtTokopediaLinkInAffiliateColumnAsAffiliate() {
        val csv = """
            Nama Produk,Link Produk,Link Affiliate
            Produk,https://vt.tokopedia.com/t/ZSabc/,
            Affiliate,,https://vt.tokopedia.com/t/ZSabc/
        """.trimIndent()

        assertEquals(
            listOf(AffiliatePlatform.TIKTOK_PRODUCT, AffiliatePlatform.TIKTOK),
            AffiliateCsvParser.parse(csv).map { it.affiliate?.platform }
        )
    }

    @Test
    fun parsesPlayStoreCsvRowAndFormatsFreePrice() {
        val csv = """
            ID Produk,Nama Produk,Harga,Platform,Link Produk
            com.cocopocinki.piano.tiles.game.beatpulsetilepianorhythm,Beat Pulse Tile: Piano Rhythm,Gratis,Google Play,https://play.google.com/store/apps/details?id=com.cocopocinki.piano.tiles.game.beatpulsetilepianorhythm
        """.trimIndent()

        val items = AffiliateCsvParser.parse(csv)
        assertEquals(1, items.size)
        val item = items[0]
        assertEquals(AffiliatePlatform.PLAY_STORE, item.affiliate?.platform)
        assertEquals("Install di Play Store", item.ctaText)
        assertEquals("Gratis", AffiliateCardView.formatPrice(item.affiliate?.price))
        assertEquals("Free", AffiliateCardView.formatPrice("Free"))
    }

    @Test
    fun skipsBlankRowsAndFormatsPrice() {
        val csv = """
            ID Produk,Nama Produk,Link Produk

            1,Tanpa URL,
            2,Ada URL,https://s.shopee.co.id/valid
        """.trimIndent()

        val items = AffiliateCsvParser.parse(csv)
        assertEquals(1, items.size)
        assertEquals("https://s.shopee.co.id/valid", items[0].url)

        assertEquals("Rp21,8RB", AffiliateCardView.formatPrice("21,8RB"))
        assertEquals("Rp25.000", AffiliateCardView.formatPrice("Rp25.000"))
        assertEquals("$9.99", AffiliateCardView.formatPrice("$9.99"))
        assertNull(AffiliateCardView.formatPrice("  "))
    }

    @Test
    fun doesNotMisclassifyWordsContainingIgAsInstagramAndParsesUnquotedQuotes() {
        val csv = """
            ID Produk,Nama Produk,Platform,Link Produk
            p1,Monitor 27" IPS Gaming,Digital Store,https://partner.example.com/monitor
            p2,Speaker 12" Subwoofer,Big Sale,https://partner.example.com/speaker
            p3,Headset Original Pro,Original,https://partner.example.com/headset
            p4,Creator Post,IG,https://partner.example.com/ig-post
            p5,Creator Reel,Akun IG,https://partner.example.com/ig-reel
        """.trimIndent()

        val items = AffiliateCsvParser.parse(csv)
        assertEquals(5, items.size)

        assertEquals("Monitor 27\" IPS Gaming", items[0].title)
        assertEquals(AffiliatePlatform.OTHER, items[0].affiliate?.platform)

        assertEquals("Speaker 12\" Subwoofer", items[1].title)
        assertEquals(AffiliatePlatform.OTHER, items[1].affiliate?.platform)

        assertEquals("Headset Original Pro", items[2].title)
        assertEquals(AffiliatePlatform.OTHER, items[2].affiliate?.platform)

        assertEquals(AffiliatePlatform.INSTAGRAM, items[3].affiliate?.platform)
        assertEquals(AffiliatePlatform.INSTAGRAM, items[4].affiliate?.platform)
    }
}
