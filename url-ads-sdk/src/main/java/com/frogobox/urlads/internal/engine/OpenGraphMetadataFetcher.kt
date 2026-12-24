package com.frogobox.urlads.internal.engine

import com.frogobox.urlads.internal.security.UrlAdsLogger
import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.internal.security.UrlValidationResult
import com.frogobox.urlads.model.UrlAdsConfig
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.util.Locale

internal data class OpenGraphMetadata(
    val title: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val videoUrl: String? = null,
    val screenshotUrls: List<String> = emptyList()
) {
    val hasMedia: Boolean
        get() = !imageUrl.isNullOrBlank() ||
            !videoUrl.isNullOrBlank() ||
            screenshotUrls.isNotEmpty()
}

/**
 * Lightweight zero-dependency Open Graph / Twitter Card metadata fetcher.
 *
 * - Reads bounded `<head>` slices (up to 2 MB, stopping at `</head>`).
 * - On Google Play Store listings, reads 96 KB past `</head>` to extract up to 6 HD app screenshots.
 * - Never reads YouTube, Tokopedia or TikTok pages, because their terms prohibit automated access.
 * Never attempts to bypass login walls, CAPTCHAs, or anti-bot gates.
 */
internal object OpenGraphMetadataFetcher {

    private const val MAX_HTML_BYTES = 2 * 1024 * 1024
    private const val POST_HEAD_EXTRA_BYTES = 96 * 1024
    private const val MAX_SCREENSHOTS = 6
    private const val MAX_REDIRECTS = 3
    private const val CONNECT_TIMEOUT_MS = 6_000
    private const val READ_TIMEOUT_MS = 8_000
    private const val MAX_CACHE_ENTRIES = 64
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    /** Sites whose terms prohibit automated access. Their ads use media supplied by the developer. */
    private val NO_FETCH_DOMAINS = listOf(
        "youtube.com", "youtu.be", "youtube-nocookie.com",
        "tokopedia.com", "tokopedia.link", "tiktok.com"
    )

    private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    private val HEAD_CLOSE_LOWER = "</head>".toByteArray(Charsets.US_ASCII)

    private val META_TAG_REGEX = Regex("<meta\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val IMG_TAG_REGEX = Regex("<img\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val ATTR_REGEX = Regex(
        """([a-zA-Z_:][a-zA-Z0-9_:\-]*)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'>]+))"""
    )

    private val GENERIC_PLACEHOLDER_PATTERNS = listOf(
        "deo.shopeemobile.com/shopee/shopee-mobilemall-live-sg/homepagefe/"
    )

    private val PLAY_STORE_TITLE_SUFFIXES = listOf(
        " - Apps on Google Play",
        " - Aplikasi di Google Play"
    )

    private val cacheLock = Any()
    private val cache = object : LinkedHashMap<String, OpenGraphMetadata>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, OpenGraphMetadata>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    fun fetchBest(candidateUrls: List<String>, config: UrlAdsConfig): OpenGraphMetadata? {
        var bestFallback: OpenGraphMetadata? = null
        val visited = LinkedHashSet<String>()
        for (raw in candidateUrls) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || !visited.add(trimmed)) continue
            val result = fetch(trimmed, config) ?: continue
            if (result.hasMedia) return result
            if (bestFallback == null) bestFallback = result
        }
        return bestFallback
    }

    fun fetch(rawUrl: String, config: UrlAdsConfig): OpenGraphMetadata? {
        val initial = UrlSanitizer.validate(rawUrl, config)
        if (initial !is UrlValidationResult.Valid) return null

        val normalizedUrl = initial.normalizedUrl
        if (isFetchProhibited(normalizedUrl)) return null
        val cacheKey = buildPolicyCacheKey(normalizedUrl, config)
        synchronized(cacheLock) {
            cache[cacheKey]?.let { return it }
        }

        val html = fetchHtmlSlice(normalizedUrl, config) ?: return null
        val parsed = parseHeadHtml(html, normalizedUrl, config)
        synchronized(cacheLock) {
            cache[cacheKey] = parsed
        }
        return parsed
    }

    internal fun buildPolicyCacheKey(
        normalizedUrl: String,
        config: UrlAdsConfig
    ): String {
        val allowed = config.allowedDomains.sorted().joinToString(",")
        val blocked = config.blockedDomains.sorted().joinToString(",")
        return "${config.allowHttp}|$allowed|$blocked|$normalizedUrl"
    }

    internal fun clearCache() {
        synchronized(cacheLock) {
            cache.clear()
        }
    }

    internal fun clearCacheForTesting() {
        clearCache()
    }

    private fun fetchHtmlSlice(startUrl: String, config: UrlAdsConfig): String? {
        var currentUrl = startUrl
        for (hop in 0..MAX_REDIRECTS) {
            var connection: HttpURLConnection? = null
            try {
                val candidate = URI(currentUrl).toURL().openConnection() as? HttpURLConnection ?: return null
                connection = candidate
                connection.instanceFollowRedirects = false
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.useCaches = true
                connection.requestMethod = "GET"
                connection.setRequestProperty("User-Agent", USER_AGENT)
                connection.setRequestProperty("Accept", "text/html,application/xhtml+xml;q=0.9")
                connection.setRequestProperty("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")

                val status = connection.responseCode
                if (status in REDIRECT_CODES) {
                    if (hop >= MAX_REDIRECTS) return null
                    val location = connection.getHeaderField("Location")?.trim() ?: return null
                    val resolved = URI(currentUrl).resolve(location).toString()
                    val nextCheck = UrlSanitizer.validate(resolved, config)
                    if (nextCheck !is UrlValidationResult.Valid) return null
                    if (isFetchProhibited(nextCheck.normalizedUrl)) return null
                    currentUrl = nextCheck.normalizedUrl
                    continue
                }

                if (status !in 200..299) return null
                val contentType = connection.contentType?.lowercase(Locale.ROOT).orEmpty()
                if (contentType.isNotEmpty() && !contentType.contains("html")) return null

                val extraAfterHead = if (isPlayStoreUrl(currentUrl)) POST_HEAD_EXTRA_BYTES else 0
                return connection.inputStream.use { stream ->
                    readHeadBounded(stream, MAX_HTML_BYTES, extraAfterHead)
                }
            } catch (e: Exception) {
                UrlAdsLogger.w("OpenGraph fetch failed: ${UrlSanitizer.redactForLogging(currentUrl)}", e)
                return null
            } finally {
                connection?.disconnect()
            }
        }
        return null
    }

    internal fun readHeadBounded(
        stream: InputStream,
        maxBytes: Int,
        extraBytesAfterHead: Int = 0
    ): String {
        val buffer = ByteArray(16 * 1024)
        val out = ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
        var total = 0
        var matchIndex = 0
        var foundHeadEnd = false
        var remainingAfterHead = extraBytesAfterHead.coerceAtLeast(0)

        while (total < maxBytes) {
            val allowedToRead = if (foundHeadEnd) {
                minOf(buffer.size, maxBytes - total, remainingAfterHead)
            } else {
                minOf(buffer.size, maxBytes - total)
            }
            if (allowedToRead <= 0) break

            val read = stream.read(buffer, 0, allowedToRead)
            if (read == -1) break

            if (foundHeadEnd) {
                out.write(buffer, 0, read)
                total += read
                remainingAfterHead -= read
                if (remainingAfterHead <= 0) break
                continue
            }

            var endOffset = read
            for (i in 0 until read) {
                val lowerByte = asciiToLower(buffer[i])
                if (lowerByte == HEAD_CLOSE_LOWER[matchIndex]) {
                    matchIndex++
                    if (matchIndex == HEAD_CLOSE_LOWER.size) {
                        foundHeadEnd = true
                        val bytesAfterHeadInChunk = read - (i + 1)
                        if (extraBytesAfterHead <= 0) {
                            endOffset = i + 1
                        } else if (bytesAfterHeadInChunk >= remainingAfterHead) {
                            endOffset = (i + 1) + remainingAfterHead
                            remainingAfterHead = 0
                        } else {
                            remainingAfterHead -= bytesAfterHeadInChunk
                        }
                        break
                    }
                } else {
                    matchIndex = if (lowerByte == HEAD_CLOSE_LOWER[0]) 1 else 0
                }
            }

            out.write(buffer, 0, endOffset)
            total += endOffset
            if (foundHeadEnd && remainingAfterHead <= 0) break
        }

        return out.toString(Charsets.UTF_8.name())
    }

    private fun asciiToLower(b: Byte): Byte =
        if (b in 65..90) (b + 32).toByte() else b

    internal fun parseHeadHtml(
        html: String,
        baseUrl: String,
        config: UrlAdsConfig
    ): OpenGraphMetadata {
        val headEndIdx = html.indexOf("</head>", ignoreCase = true)
        val metaSearchSection = if (headEndIdx < 0) {
            html
        } else {
            html.substring(0, headEndIdx + 7)
        }
        val bodySlice = if (headEndIdx >= 0 && headEndIdx + 7 < html.length) {
            html.substring(headEndIdx + 7)
        } else {
            ""
        }

        val tags = HashMap<String, String>()
        for (match in META_TAG_REGEX.findAll(metaSearchSection)) {
            val attrs = extractAttributes(match.value)
            val metaKey = (attrs["property"] ?: attrs["name"] ?: attrs["itemprop"])
                ?.lowercase(Locale.ROOT)
                ?: continue
            val content = attrs["content"]?.takeIf { it.isNotBlank() } ?: continue
            if (!tags.containsKey(metaKey)) {
                tags[metaKey] = content
            }
        }

        val rawTitle = tags["og:title"] ?: tags["twitter:title"]
        val cleanTitle = rawTitle?.let { cleanPlatformTitle(it, baseUrl) }
        val description = (tags["og:description"] ?: tags["twitter:description"] ?: tags["description"])
            ?.trim()
            ?.takeIf { it.isNotBlank() }

        val rawImage = tags["og:image:secure_url"] ?: tags["og:image"] ?: tags["twitter:image"] ?: tags["image"]
        val rawVideo = tags["og:video:secure_url"] ?: tags["og:video:url"] ?: tags["og:video"]

        val safeImage = rawImage
            ?.let { resolveSafeUrl(baseUrl, it, config) }
            ?.takeUnless { isGenericPlaceholderImage(it) }
        val safeVideo = rawVideo
            ?.let { resolveSafeUrl(baseUrl, it, config) }
            ?.takeIf { UrlSanitizer.isLikelyDirectVideoUrl(it) }

        val screenshots = if (isPlayStoreUrl(baseUrl) && bodySlice.isNotEmpty()) {
            parsePlayStoreScreenshots(bodySlice, baseUrl, safeImage, config)
        } else {
            emptyList()
        }

        return OpenGraphMetadata(
            title = cleanTitle,
            description = description,
            imageUrl = safeImage,
            videoUrl = safeVideo,
            screenshotUrls = screenshots
        )
    }

    private fun parsePlayStoreScreenshots(
        bodyHtml: String,
        baseUrl: String,
        iconUrl: String?,
        config: UrlAdsConfig
    ): List<String> {
        val iconAssetBase = iconUrl?.substringBefore('=')
        val seenAssets = LinkedHashSet<String>()
        val results = ArrayList<String>(MAX_SCREENSHOTS)

        for (match in IMG_TAG_REGEX.findAll(bodyHtml)) {
            val attrs = extractAttributes(match.value)
            val alt = attrs["alt"].orEmpty().lowercase(Locale.ROOT)
            val itemProp = attrs["itemprop"].orEmpty().lowercase(Locale.ROOT)
            val isScreenshotTag = alt.contains("screenshot") || itemProp == "image"
            if (!isScreenshotTag) continue

            val preferredCandidate = pickBestSrcsetUrl(attrs["srcset"]) ?: attrs["src"] ?: continue
            val safeUrl = resolveSafeUrl(baseUrl, preferredCandidate, config) ?: continue
            val isPlayStoreImageHost = UrlSanitizer.extractHost(safeUrl)
                ?.let { UrlSanitizer.matchesDomain(it, "play-lh.googleusercontent.com") } == true
            if (!isPlayStoreImageHost) continue
            val assetBase = safeUrl.substringBefore('=')
            if (iconAssetBase != null && assetBase == iconAssetBase) continue
            if (seenAssets.add(assetBase)) {
                results.add(safeUrl)
                if (results.size >= MAX_SCREENSHOTS) break
            }
        }
        return results
    }

    private fun pickBestSrcsetUrl(srcset: String?): String? {
        if (srcset.isNullOrBlank()) return null
        val entries = srcset.split(',')
            .mapNotNull { entry ->
                val parts = entry.trim().split(WHITESPACE_REGEX)
                val url = parts.firstOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val descriptor = parts.getOrNull(1).orEmpty().lowercase(Locale.ROOT)
                val weight = when {
                    descriptor.endsWith("x") -> descriptor.removeSuffix("x").toFloatOrNull() ?: 1f
                    descriptor.endsWith("w") -> (descriptor.removeSuffix("w").toFloatOrNull() ?: 1f) / 500f
                    else -> 1f
                }
                url to weight
            }
        return entries.maxByOrNull { it.second }?.first
    }

    private fun extractAttributes(tagHtml: String): HashMap<String, String> {
        val attrs = HashMap<String, String>()
        for (attr in ATTR_REGEX.findAll(tagHtml)) {
            val key = attr.groupValues[1].lowercase(Locale.ROOT)
            val rawVal = attr.groupValues[2]
                .ifEmpty { attr.groupValues[3] }
                .ifEmpty { attr.groupValues[4] }
            attrs[key] = decodeHtmlEntities(rawVal).trim()
        }
        return attrs
    }

    internal fun isFetchProhibited(url: String): Boolean {
        val host = UrlSanitizer.extractHost(url) ?: return false
        return NO_FETCH_DOMAINS.any { domain -> UrlSanitizer.matchesDomain(host, domain) }
    }

    private fun isPlayStoreUrl(url: String): Boolean =
        UrlSanitizer.extractHost(url)?.let { UrlSanitizer.matchesDomain(it, "play.google.com") } == true

    private fun cleanPlatformTitle(title: String, baseUrl: String): String {
        if (isPlayStoreUrl(baseUrl)) {
            for (suffix in PLAY_STORE_TITLE_SUFFIXES) {
                if (title.endsWith(suffix, ignoreCase = true) && title.length > suffix.length) {
                    return title.substring(0, title.length - suffix.length).trim()
                }
            }
        }
        return title.trim()
    }

    private fun isGenericPlaceholderImage(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return GENERIC_PLACEHOLDER_PATTERNS.any { pattern -> lower.contains(pattern) }
    }

    private fun resolveSafeUrl(baseUrl: String, candidate: String, config: UrlAdsConfig): String? {
        val resolved = try {
            URI(baseUrl).resolve(candidate.trim()).toString()
        } catch (_: Exception) {
            return null
        }
        return (UrlSanitizer.validate(resolved, config) as? UrlValidationResult.Valid)?.normalizedUrl
    }

    private fun decodeHtmlEntities(value: String): String =
        value.replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
}
