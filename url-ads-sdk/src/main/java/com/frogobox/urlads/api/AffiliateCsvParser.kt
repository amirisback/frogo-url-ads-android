package com.frogobox.urlads.api

import com.frogobox.urlads.model.AdContentType
import com.frogobox.urlads.model.AffiliateMetadata
import com.frogobox.urlads.model.AffiliatePlatform
import com.frogobox.urlads.model.ClickBehavior
import com.frogobox.urlads.model.UrlAdItem
import java.io.InputStream
import java.util.Locale

/**
 * Zero-dependency RFC-4180 CSV parser converting Shopee Affiliate and TikTok Shop Affiliate
 * product exports into [UrlAdItem] entries configured for native [AdContentType.AFFILIATE_CARD]
 * display and external App Link / browser launching.
 *
 * Commission columns (`Komisi`, `Komisi hingga`, `Commission`) are intentionally ignored so
 * private publisher earnings are never included in end-user ad metadata.
 */
object AffiliateCsvParser {

    private val PRODUCT_ID_HEADERS = setOf(
        "id produk", "product id", "item id", "id"
    )
    private val PRODUCT_NAME_HEADERS = setOf(
        "nama produk", "product name", "title", "nama", "name"
    )
    private val PRICE_HEADERS = setOf(
        "harga", "price"
    )
    private val SOLD_HEADERS = setOf(
        "penjualan", "sold", "sales", "terjual"
    )
    private val SHOP_HEADERS = setOf(
        "nama toko", "shop name", "store name", "store", "shop", "toko", "seller"
    )
    private val AFFILIATE_LINK_HEADERS = setOf(
        "link komisi ekstra", "extra commission link", "affiliate link",
        "link affiliate", "short link", "shortlink", "tracking link"
    )
    private val PRODUCT_LINK_HEADERS = setOf(
        "link produk", "product link", "url", "link"
    )
    private val IMAGE_URL_HEADERS = setOf(
        "image url", "gambar", "foto", "thumbnail", "image", "cover", "avatar", "avatar url", "foto profil"
    )
    private val GALLERY_URL_HEADERS = setOf(
        "gallery urls", "gallery", "post images", "posts", "media urls", "foto post"
    )
    private val VIDEO_URL_HEADERS = setOf(
        "video url", "video", "url video", "link video"
    )
    private val PLATFORM_HEADERS = setOf(
        "platform", "marketplace"
    )
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val IG_TOKEN_REGEX = Regex("\\big\\b")

    /**
     * Parses raw CSV text into a list of [UrlAdItem]s.
     * Rows missing a valid destination URL are skipped silently.
     */
    @JvmStatic
    @JvmOverloads
    fun parse(csv: String, defaultPlatform: AffiliatePlatform? = null): List<UrlAdItem> {
        val cleaned = csv.removePrefix("\uFEFF")
        val rows = parseRfc4180Rows(cleaned)
        if (rows.size < 2) return emptyList()

        val headerRow = rows.first().map { normalizeHeader(it) }
        val columns = ColumnMap.fromHeaders(headerRow)
        if (columns.affiliateLink < 0 && columns.productLink < 0) return emptyList()

        val items = ArrayList<UrlAdItem>(rows.size - 1)
        for (rowIndex in 1 until rows.size) {
            val row = rows[rowIndex]
            if (row.all { it.isBlank() }) continue

            val affiliateUrl = row.getNormalized(columns.affiliateLink)
            val productUrl = row.getNormalized(columns.productLink)
            val chosenUrl = affiliateUrl ?: productUrl ?: continue

            val explicitPlatform = row.getNormalized(columns.platform)?.let(::parsePlatform)
            val detectedPlatform = AffiliatePlatform.detect(chosenUrl).let { detected ->
                // A TikTok product URL supplied in an affiliate-link column is an affiliate link
                if (affiliateUrl != null && detected == AffiliatePlatform.TIKTOK_PRODUCT) AffiliatePlatform.TIKTOK else detected
            }
            val platform = when {
                explicitPlatform != null -> explicitPlatform
                detectedPlatform != AffiliatePlatform.OTHER -> detectedPlatform
                defaultPlatform != null -> defaultPlatform
                else -> AffiliatePlatform.OTHER
            }

            val productId = row.getNormalized(columns.productId)
            val title = row.getNormalized(columns.productName)
            val price = row.getNormalized(columns.price)
            val soldCount = row.getNormalized(columns.sold)
            val shopName = row.getNormalized(columns.shop)
            val imageUrl = row.getNormalized(columns.imageUrl)
            val videoUrl = row.getNormalized(columns.videoUrl)
            val galleryUrls = row.getNormalized(columns.galleryUrls)
                ?.split('|', ';')
                ?.mapNotNull { it.trim().takeIf { s -> s.isNotEmpty() } }
                .orEmpty()

            val stableId = if (productId != null) {
                "${platform.name.lowercase(Locale.ROOT)}_$productId"
            } else {
                UrlAdItem.generateStableId(chosenUrl)
            }

            items.add(
                UrlAdItem(
                    url = chosenUrl,
                    id = stableId,
                    title = title,
                    ctaText = platform.defaultCtaText,
                    clickUrl = chosenUrl,
                    contentType = AdContentType.AFFILIATE_CARD,
                    clickBehavior = ClickBehavior.EXTERNAL_BROWSER,
                    affiliate = AffiliateMetadata(
                        platform = platform,
                        productId = productId,
                        price = price,
                        soldCount = soldCount,
                        shopName = shopName,
                        imageUrl = imageUrl,
                        videoUrl = videoUrl,
                        productPageUrl = productUrl?.takeIf { it != chosenUrl },
                        galleryUrls = galleryUrls
                    )
                )
            )
        }
        return items
    }

    /**
     * Reads UTF-8 CSV content from [inputStream] and parses it into [UrlAdItem]s.
     * Caller owns closing [inputStream].
     */
    @JvmStatic
    @JvmOverloads
    fun parse(inputStream: InputStream, defaultPlatform: AffiliatePlatform? = null): List<UrlAdItem> {
        val text = inputStream.bufferedReader(Charsets.UTF_8).readText()
        return parse(text, defaultPlatform)
    }

    private fun parsePlatform(raw: String): AffiliatePlatform? {
        val value = raw.lowercase(Locale.ROOT)
        return when {
            value.contains("shopee") -> AffiliatePlatform.SHOPEE
            value.contains("akun tiktok") || value.contains("tiktok account") || value.contains("tiktok profile") ->
                AffiliatePlatform.TIKTOK_ACCOUNT
            value.contains("produk tiktok") || value.contains("tiktok product") -> AffiliatePlatform.TIKTOK_PRODUCT
            value.contains("tiktok") -> AffiliatePlatform.TIKTOK
            value.contains("toko tokopedia") || value.contains("tokopedia store") || value.contains("tokopedia shop") ->
                AffiliatePlatform.TOKOPEDIA_STORE
            value.contains("tokopedia") -> AffiliatePlatform.TOKOPEDIA
            value.contains("play store") || value.contains("playstore") || value.contains("google play") ->
                AffiliatePlatform.PLAY_STORE
            value.contains("youtube") || value.contains("youtu.be") -> AffiliatePlatform.YOUTUBE
            value.contains("instagram") || IG_TOKEN_REGEX.containsMatchIn(value) -> AffiliatePlatform.INSTAGRAM
            value == "x" || value.contains("akun x") || value.contains("twitter") -> AffiliatePlatform.X
            value.contains("lynk") -> AffiliatePlatform.LYNK_ID
            else -> null
        }
    }

    private fun normalizeHeader(raw: String): String =
        raw.replace('\u00A0', ' ')
            .trim()
            .replace(WHITESPACE_REGEX, " ")
            .lowercase(Locale.ROOT)

    private fun List<String>.getNormalized(index: Int): String? {
        if (index < 0 || index >= size) return null
        return this[index]
            .replace('\u00A0', ' ')
            .trim()
            .replace(WHITESPACE_REGEX, " ")
            .takeIf { it.isNotEmpty() }
    }

    private data class ColumnMap(
        val productId: Int,
        val productName: Int,
        val price: Int,
        val sold: Int,
        val shop: Int,
        val affiliateLink: Int,
        val productLink: Int,
        val imageUrl: Int,
        val videoUrl: Int,
        val galleryUrls: Int,
        val platform: Int
    ) {
        companion object {
            fun fromHeaders(headers: List<String>): ColumnMap = ColumnMap(
                productId = headers.indexOfFirst { it in PRODUCT_ID_HEADERS },
                productName = headers.indexOfFirst { it in PRODUCT_NAME_HEADERS },
                price = headers.indexOfFirst { it in PRICE_HEADERS },
                sold = headers.indexOfFirst { it in SOLD_HEADERS },
                shop = headers.indexOfFirst { it in SHOP_HEADERS },
                affiliateLink = headers.indexOfFirst { it in AFFILIATE_LINK_HEADERS },
                productLink = headers.indexOfFirst { it in PRODUCT_LINK_HEADERS },
                imageUrl = headers.indexOfFirst { it in IMAGE_URL_HEADERS },
                videoUrl = headers.indexOfFirst { it in VIDEO_URL_HEADERS },
                galleryUrls = headers.indexOfFirst { it in GALLERY_URL_HEADERS },
                platform = headers.indexOfFirst { it in PLATFORM_HEADERS }
            )
        }
    }

    internal fun parseRfc4180Rows(input: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var currentRow = ArrayList<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val length = input.length

        while (i < length) {
            val ch = input[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < length && input[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> if (field.isEmpty()) inQuotes = true else field.append('"')
                    ',' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                    }
                    '\r' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = ArrayList()
                        if (i + 1 < length && input[i + 1] == '\n') {
                            i++
                        }
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        rows.add(currentRow)
                        currentRow = ArrayList()
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }

        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow)
        }

        return rows
    }
}
