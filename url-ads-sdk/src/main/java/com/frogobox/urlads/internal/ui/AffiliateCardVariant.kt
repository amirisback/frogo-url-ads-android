package com.frogobox.urlads.internal.ui

import java.util.Random

/**
 * 5 full-screen UI variations for Shopee / marketplace affiliate interstitial ads:
 * 3 curated editorial layouts + 2 interactive playable mini-games.
 */
internal enum class ShopeeCardVariant {
    FULLBLEED_SCRIM,
    FLOATING_GLASS_CARD,
    SPLIT_DOCK_COMPACT,
    PLAYABLE_SCRATCH_REVEAL,
    PLAYABLE_GIFT_PICKER
}

/**
 * 5 full-screen UI variations for Google Play Store interstitial ads:
 * 3 curated editorial layouts + 2 interactive playable mini-games.
 */
internal enum class PlayStoreCardVariant {
    AMBIENT_CENTER_ICON,
    PLAY_STORE_LISTING,
    EMERALD_ACCENT_CARD,
    PLAYABLE_TAP_RHYTHM,
    PLAYABLE_TRY_SLIDER
}

/**
 * 5 full-screen UI variations for YouTube (video & channel), TikTok account,
 * Instagram account, X account, and Lynk.id promo ads:
 * 3 editorial layouts + 2 interactive playable mini-games.
 */
internal enum class SocialCardVariant {
    SPOTLIGHT_CREATOR_HERO,
    FLOATING_CREATOR_CARD,
    CREATOR_SHOWCASE_SHEET,
    PLAYABLE_LIKE_BURST,
    PLAYABLE_QUIZ_POLL
}

/**
 * Thread-safe random variant picker that prevents showing the same UI variation twice in a row.
 */
internal object AffiliateVariantRandomizer {

    private val lock = Any()
    private val defaultRandom = Random()
    private var lastShopeeIndex: Int = -1
    private var lastPlayStoreIndex: Int = -1
    private var lastSocialIndex: Int = -1

    @Volatile
    internal var forcedShopeeVariantForTesting: ShopeeCardVariant? = null

    @Volatile
    internal var forcedPlayStoreVariantForTesting: PlayStoreCardVariant? = null

    @Volatile
    internal var forcedSocialVariantForTesting: SocialCardVariant? = null

    fun nextShopeeVariant(random: Random = defaultRandom): ShopeeCardVariant {
        forcedShopeeVariantForTesting?.let { return it }
        val values = ShopeeCardVariant.entries
        synchronized(lock) {
            val nextIndex = pickNonRepeatingIndex(values.size, lastShopeeIndex, random)
            lastShopeeIndex = nextIndex
            return values[nextIndex]
        }
    }

    fun nextPlayStoreVariant(random: Random = defaultRandom): PlayStoreCardVariant {
        forcedPlayStoreVariantForTesting?.let { return it }
        val values = PlayStoreCardVariant.entries
        synchronized(lock) {
            val nextIndex = pickNonRepeatingIndex(values.size, lastPlayStoreIndex, random)
            lastPlayStoreIndex = nextIndex
            return values[nextIndex]
        }
    }

    fun nextSocialVariant(random: Random = defaultRandom): SocialCardVariant {
        forcedSocialVariantForTesting?.let { return it }
        val values = SocialCardVariant.entries
        synchronized(lock) {
            val nextIndex = pickNonRepeatingIndex(values.size, lastSocialIndex, random)
            lastSocialIndex = nextIndex
            return values[nextIndex]
        }
    }

    internal fun resetForTesting() {
        forcedShopeeVariantForTesting = null
        forcedPlayStoreVariantForTesting = null
        forcedSocialVariantForTesting = null
        synchronized(lock) {
            lastShopeeIndex = -1
            lastPlayStoreIndex = -1
            lastSocialIndex = -1
        }
    }

    private fun pickNonRepeatingIndex(size: Int, lastIndex: Int, random: Random): Int {
        if (size <= 1) return 0
        if (lastIndex !in 0 until size) {
            return random.nextInt(size)
        }
        val offset = 1 + random.nextInt(size - 1)
        return (lastIndex + offset) % size
    }
}
