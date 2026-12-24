package com.frogobox.sample

import com.frogobox.urlads.model.AdContentType
import com.frogobox.urlads.model.AffiliatePlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun presets_haveNonEmptyPoolsWithUniqueIdsAndValidUrls() {
        val presets = listOf(
            presetWebValid(),
            presetHybridImage(),
            presetFallback404(),
            presetSecurityMix(),
            presetPlayStore(),
            presetSocialCreator(),
            presetTokopediaTikTok()
        )
        for (pool in presets) {
            assertTrue("Preset pool must not be empty", pool.isNotEmpty())
            val ids = pool.map { it.id }
            assertEquals("Preset IDs must be unique", ids.size, ids.toSet().size)
            assertTrue("All preset URLs must be non-blank", pool.all { it.url.isNotBlank() })
        }
    }

    @Test
    fun presetHybridImage_containsDirectImageAndHttpsFallback() {
        val pool = presetHybridImage()
        assertTrue(pool.any { it.contentType == AdContentType.IMAGE && it.url.startsWith("https://") })
        assertTrue(pool.all { it.url.startsWith("https://") })
    }

    @Test
    fun presetPlayStore_usesPlayStorePlatformMetadata() {
        val pool = presetPlayStore()
        assertEquals(1, pool.size)
        val item = pool.first()
        assertEquals(AdContentType.AFFILIATE_CARD, item.contentType)
        assertEquals(AffiliatePlatform.PLAY_STORE, item.affiliate?.platform)
        assertTrue(item.url.startsWith("https://play.google.com/"))
    }

    @Test
    fun presetSecurityMix_includesHttpsHttpAndBlockedSchemes() {
        val urls = presetSecurityMix().map { it.url }
        assertTrue(urls.any { it.startsWith("https://") })
        assertTrue(urls.any { it.startsWith("http://") })
        assertTrue(urls.any { it.startsWith("javascript:") })
        assertTrue(urls.any { it.startsWith("file://") })
    }

    @Test
    fun formatPreviewPrice_handlesPrefixesFreeLabelsAndRawValues() {
        assertEquals(" Rp21,8RB", formatPreviewPrice("21,8RB"))
        assertEquals(" Rp50.000", formatPreviewPrice("Rp50.000"))
        assertEquals(" rp15k", formatPreviewPrice("rp15k"))
        assertEquals(" $9.99", formatPreviewPrice("$9.99"))
        assertEquals(" Gratis", formatPreviewPrice("Gratis"))
        assertEquals(" Free", formatPreviewPrice("Free"))
        assertEquals("", formatPreviewPrice("   "))
    }
}
