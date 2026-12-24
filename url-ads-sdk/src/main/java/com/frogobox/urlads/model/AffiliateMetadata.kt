package com.frogobox.urlads.model

import java.util.Collections

/**
 * End-user-safe display metadata for a native affiliate product card.
 * Private publisher metrics (such as commission rates or amounts) are intentionally excluded.
 */
class AffiliateMetadata @JvmOverloads constructor(
    val platform: AffiliatePlatform,
    val productId: String? = null,
    val price: String? = null,
    val soldCount: String? = null,
    val shopName: String? = null,
    val imageUrl: String? = null,
    val videoUrl: String? = null,
    val productPageUrl: String? = null,
    galleryUrls: List<String> = emptyList()
) {
    val galleryUrls: List<String> = if (galleryUrls.isEmpty()) {
        emptyList()
    } else {
        Collections.unmodifiableList(galleryUrls.toList())
    }
    /** Returns a copy with updated fields while preserving immutability. */
    fun copy(
        platform: AffiliatePlatform = this.platform,
        productId: String? = this.productId,
        price: String? = this.price,
        soldCount: String? = this.soldCount,
        shopName: String? = this.shopName,
        imageUrl: String? = this.imageUrl,
        videoUrl: String? = this.videoUrl,
        productPageUrl: String? = this.productPageUrl,
        galleryUrls: List<String> = this.galleryUrls
    ): AffiliateMetadata = AffiliateMetadata(
        platform = platform,
        productId = productId,
        price = price,
        soldCount = soldCount,
        shopName = shopName,
        imageUrl = imageUrl,
        videoUrl = videoUrl,
        productPageUrl = productPageUrl,
        galleryUrls = galleryUrls.toList()
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AffiliateMetadata) return false
        return platform == other.platform &&
            productId == other.productId &&
            price == other.price &&
            soldCount == other.soldCount &&
            shopName == other.shopName &&
            imageUrl == other.imageUrl &&
            videoUrl == other.videoUrl &&
            productPageUrl == other.productPageUrl &&
            galleryUrls == other.galleryUrls
    }

    override fun hashCode(): Int {
        var result = platform.hashCode()
        result = 31 * result + (productId?.hashCode() ?: 0)
        result = 31 * result + (price?.hashCode() ?: 0)
        result = 31 * result + (soldCount?.hashCode() ?: 0)
        result = 31 * result + (shopName?.hashCode() ?: 0)
        result = 31 * result + (imageUrl?.hashCode() ?: 0)
        result = 31 * result + (videoUrl?.hashCode() ?: 0)
        result = 31 * result + (productPageUrl?.hashCode() ?: 0)
        result = 31 * result + galleryUrls.hashCode()
        return result
    }

    override fun toString(): String =
        "AffiliateMetadata(platform=$platform, productId=$productId, price=$price, " +
            "soldCount=$soldCount, shopName=$shopName, hasImage=${!imageUrl.isNullOrBlank()}, " +
            "hasVideo=${!videoUrl.isNullOrBlank()}, hasProductPageUrl=${!productPageUrl.isNullOrBlank()}, " +
            "galleryCount=${galleryUrls.size})"

    /**
     * Java-friendly Builder for [AffiliateMetadata].
     */
    class Builder(private val platform: AffiliatePlatform) {
        private var productId: String? = null
        private var price: String? = null
        private var soldCount: String? = null
        private var shopName: String? = null
        private var imageUrl: String? = null
        private var videoUrl: String? = null
        private var productPageUrl: String? = null
        private var galleryUrls: List<String> = emptyList()

        fun productId(productId: String?): Builder = apply { this.productId = productId }
        fun price(price: String?): Builder = apply { this.price = price }
        fun soldCount(soldCount: String?): Builder = apply { this.soldCount = soldCount }
        fun shopName(shopName: String?): Builder = apply { this.shopName = shopName }
        fun imageUrl(imageUrl: String?): Builder = apply { this.imageUrl = imageUrl }
        fun videoUrl(videoUrl: String?): Builder = apply { this.videoUrl = videoUrl }
        fun productPageUrl(productPageUrl: String?): Builder = apply { this.productPageUrl = productPageUrl }
        fun galleryUrls(urls: List<String>?): Builder = apply {
            this.galleryUrls = urls?.mapNotNull { it.trim().takeIf { s -> s.isNotEmpty() } }.orEmpty()
        }

        fun build(): AffiliateMetadata = AffiliateMetadata(
            platform = platform,
            productId = productId?.takeIf { it.isNotBlank() },
            price = price?.takeIf { it.isNotBlank() },
            soldCount = soldCount?.takeIf { it.isNotBlank() },
            shopName = shopName?.takeIf { it.isNotBlank() },
            imageUrl = imageUrl?.takeIf { it.isNotBlank() },
            videoUrl = videoUrl?.takeIf { it.isNotBlank() },
            productPageUrl = productPageUrl?.takeIf { it.isNotBlank() },
            galleryUrls = galleryUrls
        )
    }
}
