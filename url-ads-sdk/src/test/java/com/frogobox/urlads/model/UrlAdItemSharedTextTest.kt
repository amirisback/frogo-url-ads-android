package com.frogobox.urlads.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlAdItemSharedTextTest {

    @Test
    fun splitsProductTitleAndLinkFromTikTokShopShareText() {
        val item = UrlAdItem.fromSharedText(
            "[PAYDAY SALE] BUY 1 GET 2 - ASI Booster 60 Kapsul - Halal BPOM https://vt.tokopedia.com/t/ZSabc12-AbCdE/"
        )

        assertEquals("https://vt.tokopedia.com/t/ZSabc12-AbCdE/", item?.url)
        assertEquals("[PAYDAY SALE] BUY 1 GET 2 - ASI Booster 60 Kapsul - Halal BPOM", item?.title)
        assertEquals(AffiliatePlatform.TIKTOK_PRODUCT, AffiliatePlatform.detect(item?.url))
    }

    @Test
    fun handlesBareLinksTextAfterLinkAndMissingLinks() {
        val bare = UrlAdItem.fromSharedText(" https://vt.tokopedia.com/t/ZSabc/ ")
        assertEquals("https://vt.tokopedia.com/t/ZSabc/", bare?.url)
        assertNull(bare?.title)

        val surrounded = UrlAdItem.fromSharedText("Cek ini:\nhttps://www.tokopedia.com/tokosaya, promo hari ini")
        assertEquals("https://www.tokopedia.com/tokosaya", surrounded?.url)
        assertEquals("Cek ini: promo hari ini", surrounded?.title)

        assertNull(UrlAdItem.fromSharedText("Tanpa link"))
        assertNull(UrlAdItem.fromSharedText(""))
    }
}
