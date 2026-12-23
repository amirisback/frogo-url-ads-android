package com.frogobox.urlads.internal.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import java.util.Random

class AffiliateVariantRandomizerTest {

    @Before
    fun setUp() {
        AffiliateVariantRandomizer.resetForTesting()
    }

    @Test
    fun definesFiveShopeeFivePlayStoreAndFiveSocialVariantsIncludingTwoPlayablesEach() {
        assertEquals(5, ShopeeCardVariant.entries.size)
        assertEquals(5, PlayStoreCardVariant.entries.size)
        assertEquals(5, SocialCardVariant.entries.size)
        assertEquals(2, ShopeeCardVariant.entries.count { it.name.startsWith("PLAYABLE_") })
        assertEquals(2, PlayStoreCardVariant.entries.count { it.name.startsWith("PLAYABLE_") })
        assertEquals(2, SocialCardVariant.entries.count { it.name.startsWith("PLAYABLE_") })
    }

    @Test
    fun randomizerCoversAllFiveShopeeVariantsWithoutImmediateRepeat() {
        val rng = Random(42L)
        val seen = LinkedHashSet<ShopeeCardVariant>()
        var previous: ShopeeCardVariant? = null

        repeat(60) {
            val next = AffiliateVariantRandomizer.nextShopeeVariant(rng)
            if (previous != null) {
                assertNotEquals("Shopee variant should not repeat immediately", previous, next)
            }
            seen.add(next)
            previous = next
        }

        assertEquals(5, seen.size)
    }

    @Test
    fun randomizerCoversAllFivePlayStoreVariantsWithoutImmediateRepeat() {
        val rng = Random(99L)
        val seen = LinkedHashSet<PlayStoreCardVariant>()
        var previous: PlayStoreCardVariant? = null

        repeat(60) {
            val next = AffiliateVariantRandomizer.nextPlayStoreVariant(rng)
            if (previous != null) {
                assertNotEquals("Play Store variant should not repeat immediately", previous, next)
            }
            seen.add(next)
            previous = next
        }

        assertEquals(5, seen.size)
    }

    @Test
    fun randomizerCoversAllFiveSocialVariantsWithoutImmediateRepeat() {
        val rng = Random(77L)
        val seen = LinkedHashSet<SocialCardVariant>()
        var previous: SocialCardVariant? = null

        repeat(60) {
            val next = AffiliateVariantRandomizer.nextSocialVariant(rng)
            if (previous != null) {
                assertNotEquals("Social variant should not repeat immediately", previous, next)
            }
            seen.add(next)
            previous = next
        }

        assertEquals(5, seen.size)
    }
}
