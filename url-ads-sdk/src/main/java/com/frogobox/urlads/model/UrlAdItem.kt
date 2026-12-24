package com.frogobox.urlads.model

/**
 * Represents a single URL-backed interstitial ad source.
 *
 * Immutable and Java-interoperable via `@JvmOverloads`, [Builder], and [fromUrl].
 * Enforces Play Store Better Ads clamping (`0..5` seconds) on [durationSeconds]
 * and positive weight clamping (`>= 1`) on [weight].
 */
class UrlAdItem @JvmOverloads constructor(
    val url: String,
    val id: String = generateStableId(url),
    val title: String? = null,
    val ctaText: String? = null,
    val clickUrl: String? = null,
    durationSeconds: Int? = null,
    weight: Int = 1,
    val contentType: AdContentType = AdContentType.AUTO,
    val clickBehavior: ClickBehavior? = null,
    val affiliate: AffiliateMetadata? = null
) {
    /** Per-item close delay override, safely clamped to `0..5` seconds per Play Better Ads policy. */
    val durationSeconds: Int? = durationSeconds?.coerceIn(
        UrlAdsConfig.MIN_CLOSE_DELAY_SECONDS,
        UrlAdsConfig.MAX_CLOSE_DELAY_SECONDS
    )

    /** Relative weight for [RotationStrategy.WEIGHTED], safely clamped to `>= 1`. */
    val weight: Int = weight.coerceAtLeast(1)

    /** Effective non-zero rotation weight (always `>= 1`). */
    val effectiveWeight: Int
        get() = weight

    fun copy(
        url: String = this.url,
        id: String = this.id,
        title: String? = this.title,
        ctaText: String? = this.ctaText,
        clickUrl: String? = this.clickUrl,
        durationSeconds: Int? = this.durationSeconds,
        weight: Int = this.weight,
        contentType: AdContentType = this.contentType,
        clickBehavior: ClickBehavior? = this.clickBehavior,
        affiliate: AffiliateMetadata? = this.affiliate
    ): UrlAdItem = UrlAdItem(
        url = url,
        id = id,
        title = title,
        ctaText = ctaText,
        clickUrl = clickUrl,
        durationSeconds = durationSeconds,
        weight = weight,
        contentType = contentType,
        clickBehavior = clickBehavior,
        affiliate = affiliate
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is UrlAdItem) return false
        return url == other.url &&
            id == other.id &&
            title == other.title &&
            ctaText == other.ctaText &&
            clickUrl == other.clickUrl &&
            durationSeconds == other.durationSeconds &&
            weight == other.weight &&
            contentType == other.contentType &&
            clickBehavior == other.clickBehavior &&
            affiliate == other.affiliate
    }

    override fun hashCode(): Int {
        var result = url.hashCode()
        result = 31 * result + id.hashCode()
        result = 31 * result + (title?.hashCode() ?: 0)
        result = 31 * result + (ctaText?.hashCode() ?: 0)
        result = 31 * result + (clickUrl?.hashCode() ?: 0)
        result = 31 * result + (durationSeconds ?: 0)
        result = 31 * result + weight
        result = 31 * result + contentType.hashCode()
        result = 31 * result + (clickBehavior?.hashCode() ?: 0)
        result = 31 * result + (affiliate?.hashCode() ?: 0)
        return result
    }

    override fun toString(): String =
        "UrlAdItem(id='$id', url='$url', title=$title, ctaText=$ctaText, " +
            "durationSeconds=$durationSeconds, weight=$weight, contentType=$contentType, " +
            "clickBehavior=$clickBehavior, affiliate=$affiliate)"

    /**
     * Java-friendly Builder for constructing [UrlAdItem] with optional metadata.
     */
    class Builder(private val url: String) {
        private var id: String? = null
        private var title: String? = null
        private var ctaText: String? = null
        private var clickUrl: String? = null
        private var durationSeconds: Int? = null
        private var weight: Int = 1
        private var contentType: AdContentType = AdContentType.AUTO
        private var clickBehavior: ClickBehavior? = null
        private var affiliate: AffiliateMetadata? = null

        fun id(id: String): Builder = apply { this.id = id }
        fun title(title: String?): Builder = apply { this.title = title }
        fun ctaText(ctaText: String?): Builder = apply { this.ctaText = ctaText }
        fun clickUrl(clickUrl: String?): Builder = apply { this.clickUrl = clickUrl }
        fun durationSeconds(seconds: Int?): Builder = apply { this.durationSeconds = seconds }
        fun weight(weight: Int): Builder = apply { this.weight = weight.coerceAtLeast(1) }
        fun contentType(type: AdContentType): Builder = apply { this.contentType = type }
        fun clickBehavior(behavior: ClickBehavior?): Builder = apply { this.clickBehavior = behavior }
        fun affiliate(metadata: AffiliateMetadata?): Builder = apply { this.affiliate = metadata }

        fun build(): UrlAdItem = UrlAdItem(
            url = url,
            id = id?.takeIf { it.isNotBlank() } ?: generateStableId(url),
            title = title,
            ctaText = ctaText,
            clickUrl = clickUrl,
            durationSeconds = durationSeconds,
            weight = weight,
            contentType = contentType,
            clickBehavior = clickBehavior,
            affiliate = affiliate
        )
    }

    companion object {
        @JvmStatic
        fun fromUrl(url: String): UrlAdItem = UrlAdItem(url = url)

        /**
         * Creates an item from text copied with a marketplace or social app's share button, such as
         * `Product name https://vt.tokopedia.com/t/...`. The first link becomes [url] and the remaining text
         * becomes [title]. Returns null when [text] contains no http(s) link.
         */
        @JvmStatic
        fun fromSharedText(text: String): UrlAdItem? {
            val match = SHARED_URL_REGEX.find(text) ?: return null
            val url = match.value.trimEnd('.', ',', ';', '!', ')', ']', '"', '\'')
            val title = text.replaceRange(match.range, " ")
                .replace(WHITESPACE_REGEX, " ")
                .trim()
                .takeIf { it.any(Char::isLetterOrDigit) }
            return UrlAdItem(url = url, title = title)
        }

        private val SHARED_URL_REGEX = Regex("https?://\\S+", RegexOption.IGNORE_CASE)
        private val WHITESPACE_REGEX = Regex("\\s+")

        internal fun generateStableId(url: String): String =
            "ad_${url.trim().hashCode().toUInt().toString(16)}"
    }
}
