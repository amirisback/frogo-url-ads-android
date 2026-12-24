package com.frogobox.urlads.internal.engine

import com.frogobox.urlads.internal.security.UrlAdsLogger
import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.internal.security.UrlValidationResult
import com.frogobox.urlads.model.AffiliatePlatform
import com.frogobox.urlads.model.UrlAdsConfig
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

internal data class OpenGraphMetadata(
    val title: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val avatarUrl: String? = null,
    val authorName: String? = null,
    val videoUrl: String? = null,
    val screenshotUrls: List<String> = emptyList()
) {
    val hasMedia: Boolean
        get() = !imageUrl.isNullOrBlank() ||
            !avatarUrl.isNullOrBlank() ||
            !videoUrl.isNullOrBlank() ||
            screenshotUrls.isNotEmpty()
}

/**
 * Lightweight zero-dependency Open Graph / Twitter Card / public feed metadata fetcher.
 *
 * - Reads bounded `<head>` slices (up to 2 MB, stopping at `</head>`).
 * - On Google Play Store listings, reads 96 KB past `</head>` to extract up to 6 HD app screenshots.
 * - On YouTube channels, reads 96 KB past `</head>` (where YouTube injects channel `og:image`
 *   avatar and canonical `channel_id`) and queries YouTube's official public Atom RSS feed
 *   (`feeds/videos.xml?channel_id=...`) to gather recent video thumbnails.
 * - On YouTube videos, queries YouTube's official public oEmbed endpoint (`youtube.com/oembed`)
 *   to enrich author name & channel profile avatar.
 * - Never reads Tokopedia or TikTok pages, because their terms prohibit automated access.
 * Never attempts to bypass login walls, CAPTCHAs, or anti-bot gates.
 */
internal object OpenGraphMetadataFetcher {

    private const val MAX_HTML_BYTES = 2 * 1024 * 1024
    private const val POST_HEAD_EXTRA_BYTES = 96 * 1024
    private const val MAX_FEED_BYTES = 64 * 1024
    private const val MAX_SCREENSHOTS = 6
    private const val MAX_YOUTUBE_FEED_VIDEOS = 4
    private const val MAX_REDIRECTS = 3
    private const val CONNECT_TIMEOUT_MS = 6_000
    private const val READ_TIMEOUT_MS = 8_000
    private const val MAX_CACHE_ENTRIES = 64
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    /** Sites whose terms prohibit automated access. Their ads use media supplied by the developer. */
    private val NO_FETCH_DOMAINS = listOf("tokopedia.com", "tokopedia.link", "tiktok.com")

    private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    private val HEAD_CLOSE_LOWER = "</head>".toByteArray(Charsets.US_ASCII)

    private val META_TAG_REGEX = Regex("<meta\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val IMG_TAG_REGEX = Regex("<img\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val ATTR_REGEX = Regex(
        """([a-zA-Z_:][a-zA-Z0-9_:\-]*)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'>]+))"""
    )
    private val YOUTUBE_CHANNEL_ID_REGEX = Regex("""https://www\.youtube\.com/channel/(UC[A-Za-z0-9_-]{16,32})""")
    private val YOUTUBE_RSS_VIDEO_ID_REGEX = Regex("""<yt:videoId>([A-Za-z0-9_-]{11})</yt:videoId>""")
    private val JSON_STRING_FIELD_CACHE = mapOf(
        "author_name" to Regex(""""author_name"\s*:\s*"((?:\\.|[^"\\])*)""""),
        "author_url" to Regex(""""author_url"\s*:\s*"((?:\\.|[^"\\])*)"""")
    )

    private val GENERIC_PLACEHOLDER_PATTERNS = listOf(
        "deo.shopeemobile.com/shopee/shopee-mobilemall-live-sg/homepagefe/"
    )

    private val PLAY_STORE_TITLE_SUFFIXES = listOf(
        " - Apps on Google Play",
        " - Aplikasi di Google Play"
    )
    private val YOUTUBE_TITLE_SUFFIXES = listOf(
        " - YouTube"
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

    private data class BaseFetchResult(
        val normalizedUrl: String,
        val cacheKey: String,
        val html: String?,
        val metadata: OpenGraphMetadata,
        val fromCache: Boolean
    )

    fun fetch(rawUrl: String, config: UrlAdsConfig): OpenGraphMetadata? =
        fetchInternal(rawUrl, config, allowEnrichment = true)

    private fun fetchInternal(
        rawUrl: String,
        config: UrlAdsConfig,
        allowEnrichment: Boolean
    ): OpenGraphMetadata? {
        val base = fetchBase(rawUrl, config, allowEnrichment) ?: return null
        if (base.fromCache) return base.metadata

        var parsed = base.metadata
        if (allowEnrichment && isYouTubeUrl(base.normalizedUrl)) {
            parsed = enrichYouTubeMetadata(base.normalizedUrl, base.html.orEmpty(), parsed, config)
        }

        synchronized(cacheLock) {
            cache[base.cacheKey] = parsed
        }
        return parsed
    }

    private fun fetchBase(
        rawUrl: String,
        config: UrlAdsConfig,
        allowEnrichment: Boolean
    ): BaseFetchResult? {
        val initial = UrlSanitizer.validate(rawUrl, config)
        if (initial !is UrlValidationResult.Valid) return null

        val normalizedUrl = initial.normalizedUrl
        if (isFetchProhibited(normalizedUrl)) return null
        val cacheKey = buildPolicyCacheKey(normalizedUrl, config, allowEnrichment)
        synchronized(cacheLock) {
            cache[cacheKey]?.let { cached ->
                return BaseFetchResult(
                    normalizedUrl = normalizedUrl,
                    cacheKey = cacheKey,
                    html = null,
                    metadata = cached,
                    fromCache = true
                )
            }
        }

        val html = fetchHtmlSlice(normalizedUrl, config) ?: return null
        val parsed = parseHeadHtml(html, normalizedUrl, config)
        return BaseFetchResult(
            normalizedUrl = normalizedUrl,
            cacheKey = cacheKey,
            html = html,
            metadata = parsed,
            fromCache = false
        )
    }

    internal fun buildPolicyCacheKey(
        normalizedUrl: String,
        config: UrlAdsConfig,
        allowEnrichment: Boolean = true
    ): String {
        val allowed = config.allowedDomains.sorted().joinToString(",")
        val blocked = config.blockedDomains.sorted().joinToString(",")
        return "${config.allowHttp}|$allowed|$blocked|${if (allowEnrichment) 1 else 0}|$normalizedUrl"
    }

    internal fun clearCache() {
        synchronized(cacheLock) {
            cache.clear()
        }
    }

    internal fun clearCacheForTesting() {
        clearCache()
    }

    private fun enrichYouTubeMetadata(
        url: String,
        html: String,
        base: OpenGraphMetadata,
        config: UrlAdsConfig
    ): OpenGraphMetadata {
        val videoId = AffiliatePlatform.extractYouTubeVideoId(url)
        if (videoId != null) {
            // YouTube video: fetch official public oEmbed for author_name & channel URL -> channel avatar
            val oembed = fetchYouTubeOEmbed(url, config)
            val authorName = oembed?.first
            val authorUrl = oembed?.second
            var channelAvatar: String? = null
            var channelVideos: List<String> = emptyList()
            if (authorUrl != null &&
                authorUrl != url &&
                AffiliatePlatform.extractYouTubeVideoId(authorUrl) == null
            ) {
                val channelMeta = fetchYouTubeChannelMetadata(authorUrl, config)
                channelAvatar = channelMeta?.avatarUrl ?: channelMeta?.imageUrl
                channelVideos = channelMeta?.screenshotUrls
                    ?.filterNot { it.contains("/$videoId/") }
                    ?.take(3)
                    .orEmpty()
            }
            return base.copy(
                avatarUrl = channelAvatar ?: base.avatarUrl,
                authorName = authorName ?: base.authorName,
                screenshotUrls = if (channelVideos.isNotEmpty()) channelVideos else base.screenshotUrls
            )
        }

        return enrichYouTubeChannelFromHtml(html, base, config)
    }

    private fun fetchYouTubeChannelMetadata(
        channelUrl: String,
        config: UrlAdsConfig
    ): OpenGraphMetadata? {
        val base = fetchBase(channelUrl, config, allowEnrichment = false) ?: return null
        if (base.fromCache) return base.metadata
        val enriched = enrichYouTubeChannelFromHtml(base.html.orEmpty(), base.metadata, config)
        synchronized(cacheLock) {
            cache[base.cacheKey] = enriched
        }
        return enriched
    }

    private fun enrichYouTubeChannelFromHtml(
        html: String,
        base: OpenGraphMetadata,
        config: UrlAdsConfig
    ): OpenGraphMetadata {
        // YouTube channel: extract canonical channel_id -> fetch official public RSS video thumbnails
        val channelId = extractYouTubeChannelId(html)
        val recentThumbs = if (channelId != null) {
            fetchYouTubeChannelRssThumbnails(channelId, config)
        } else {
            emptyList()
        }
        return base.copy(
            avatarUrl = base.avatarUrl ?: base.imageUrl,
            screenshotUrls = if (recentThumbs.isNotEmpty()) recentThumbs else base.screenshotUrls
        )
    }

    internal fun extractYouTubeChannelId(html: String): String? =
        YOUTUBE_CHANNEL_ID_REGEX.find(html)?.groupValues?.getOrNull(1)

    internal fun parseYouTubeRssVideoThumbnails(rssXml: String, config: UrlAdsConfig): List<String> {
        val seen = LinkedHashSet<String>()
        val results = ArrayList<String>(MAX_YOUTUBE_FEED_VIDEOS)
        for (match in YOUTUBE_RSS_VIDEO_ID_REGEX.findAll(rssXml)) {
            val id = match.groupValues[1]
            if (!seen.add(id)) continue
            val thumb = resolveSafeUrl(
                "https://www.youtube.com/",
                "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                config
            ) ?: continue
            results.add(thumb)
            if (results.size >= MAX_YOUTUBE_FEED_VIDEOS) break
        }
        return results
    }

    private fun fetchYouTubeChannelRssThumbnails(channelId: String, config: UrlAdsConfig): List<String> {
        val feedUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId"
        val xml = fetchSmallText(feedUrl, config, accept = "application/atom+xml,application/xml,text/xml")
            ?: return emptyList()
        return parseYouTubeRssVideoThumbnails(xml, config)
    }

    private fun fetchYouTubeOEmbed(videoUrl: String, config: UrlAdsConfig): Pair<String?, String?>? {
        val encoded = try {
            URLEncoder.encode(videoUrl, "UTF-8")
        } catch (_: Exception) {
            return null
        }
        val oembedUrl = "https://www.youtube.com/oembed?url=$encoded&format=json"
        val json = fetchSmallText(oembedUrl, config, accept = "application/json") ?: return null
        val authorName = extractJsonString(json, "author_name")
        val rawAuthorUrl = extractJsonString(json, "author_url")
        val safeAuthorUrl = rawAuthorUrl?.let { resolveSafeUrl("https://www.youtube.com/", it, config) }
        return authorName to safeAuthorUrl
    }

    private fun extractJsonString(json: String, field: String): String? {
        val regex = JSON_STRING_FIELD_CACHE[field] ?: return null
        val raw = regex.find(json)?.groupValues?.getOrNull(1) ?: return null
        return raw.replace("\\/", "/")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
            .trim()
            .takeIf { it.isNotEmpty() }
    }

    private fun fetchSmallText(rawUrl: String, config: UrlAdsConfig, accept: String): String? {
        val check = UrlSanitizer.validate(rawUrl, config)
        if (check !is UrlValidationResult.Valid) return null
        var connection: HttpURLConnection? = null
        return try {
            val candidate = URI(check.normalizedUrl).toURL().openConnection() as? HttpURLConnection ?: return null
            connection = candidate
            connection.instanceFollowRedirects = false
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.useCaches = true
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", DESKTOP_USER_AGENT)
            connection.setRequestProperty("Accept", accept)

            if (connection.responseCode !in 200..299) return null
            connection.inputStream.use { stream ->
                val buf = ByteArray(8 * 1024)
                val out = ByteArrayOutputStream()
                var total = 0
                while (total < MAX_FEED_BYTES) {
                    val read = stream.read(buf, 0, minOf(buf.size, MAX_FEED_BYTES - total))
                    if (read == -1) break
                    out.write(buf, 0, read)
                    total += read
                }
                out.toString(Charsets.UTF_8.name())
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun fetchHtmlSlice(startUrl: String, config: UrlAdsConfig): String? {
        var currentUrl = normalizeForOpenGraphFetch(startUrl)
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
                val requestUa = if (isYouTubeUrl(currentUrl)) DESKTOP_USER_AGENT else USER_AGENT
                connection.setRequestProperty("User-Agent", requestUa)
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

                val needsPostHead = isPlayStoreUrl(currentUrl) || AffiliatePlatform.isYouTubeChannelUrl(currentUrl)
                val extraAfterHead = if (needsPostHead) POST_HEAD_EXTRA_BYTES else 0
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
        val isYtChannel = AffiliatePlatform.isYouTubeChannelUrl(baseUrl)
        // YouTube channel pages place og:title / og:image / og:description ~55 KB after </head>
        val metaSearchSection = if (isYtChannel || headEndIdx < 0) {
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

        val parsedImage = rawImage
            ?.let { resolveSafeUrl(baseUrl, it, config) }
            ?.takeUnless { isGenericPlaceholderImage(it) }
        val safeImage = parsedImage ?: fallbackYouTubeThumbnail(baseUrl, config)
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
            avatarUrl = if (isYtChannel) safeImage else null,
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

    private fun isYouTubeUrl(url: String): Boolean =
        AffiliatePlatform.detect(url) == AffiliatePlatform.YOUTUBE

    private fun normalizeForOpenGraphFetch(url: String): String {
        val host = UrlSanitizer.extractHost(url) ?: return url
        return if (host == "m.youtube.com") {
            url.replaceFirst("m.youtube.com", "www.youtube.com", ignoreCase = true)
        } else {
            url
        }
    }

    private fun cleanPlatformTitle(title: String, baseUrl: String): String {
        if (isPlayStoreUrl(baseUrl)) {
            for (suffix in PLAY_STORE_TITLE_SUFFIXES) {
                if (title.endsWith(suffix, ignoreCase = true) && title.length > suffix.length) {
                    return title.substring(0, title.length - suffix.length).trim()
                }
            }
        }
        if (isYouTubeUrl(baseUrl)) {
            for (suffix in YOUTUBE_TITLE_SUFFIXES) {
                if (title.endsWith(suffix, ignoreCase = true) && title.length > suffix.length) {
                    return title.substring(0, title.length - suffix.length).trim()
                }
            }
        }
        return title.trim()
    }

    private fun fallbackYouTubeThumbnail(baseUrl: String, config: UrlAdsConfig): String? {
        val videoId = AffiliatePlatform.extractYouTubeVideoId(baseUrl) ?: return null
        return resolveSafeUrl(baseUrl, "https://i.ytimg.com/vi/$videoId/hqdefault.jpg", config)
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
