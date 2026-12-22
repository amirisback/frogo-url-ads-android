package com.frogobox.urlads.internal.engine

import com.frogobox.urlads.internal.security.UrlAdsLogger
import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.internal.security.UrlValidationResult
import com.frogobox.urlads.model.UrlAdsConfig
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.util.Locale

internal data class OpenGraphMetadata(
    val title: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val videoUrl: String? = null
) {
    val hasMedia: Boolean
        get() = !imageUrl.isNullOrBlank() || !videoUrl.isNullOrBlank()
}

/**
 * Lightweight zero-dependency Open Graph / Twitter Card metadata fetcher.
 *
 * Reads only public HTML `<head>` tags (capped at 2 MB, stopping immediately at `</head>`)
 * so large storefronts like Google Play (~1.1 MB `<head>`) and Shopee product pages (~400 KB `<head>`)
 * yield their real app icons, product photos, and taglines without downloading full page bodies.
 * Never attempts to bypass login walls, CAPTCHAs, or anti-bot gates.
 */
internal object OpenGraphMetadataFetcher {

    private const val MAX_HTML_BYTES = 2 * 1024 * 1024
    private const val MAX_REDIRECTS = 3
    private const val CONNECT_TIMEOUT_MS = 6_000
    private const val READ_TIMEOUT_MS = 8_000
    private const val MAX_CACHE_ENTRIES = 64
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    private val HEAD_CLOSE_LOWER = "</head>".toByteArray(Charsets.US_ASCII)

    private val META_TAG_REGEX = Regex("<meta\\b[^>]*>", RegexOption.IGNORE_CASE)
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

    /**
     * Tries each candidate URL in order (for example: direct `productPageUrl` first, then `resolvedUrl`)
     * and returns the first metadata payload containing media, or the first non-null metadata found.
     */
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

        val cacheKey = initial.normalizedUrl
        synchronized(cacheLock) {
            cache[cacheKey]?.let { return it }
        }

        val headHtml = fetchHeadHtml(initial.normalizedUrl, config) ?: return null
        val parsed = parseHeadHtml(headHtml, initial.normalizedUrl, config)

        synchronized(cacheLock) {
            cache[cacheKey] = parsed
        }
        return parsed
    }

    internal fun clearCacheForTesting() {
        synchronized(cacheLock) {
            cache.clear()
        }
    }

    private fun fetchHeadHtml(startUrl: String, config: UrlAdsConfig): String? {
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
                    currentUrl = nextCheck.normalizedUrl
                    continue
                }

                if (status !in 200..299) return null
                val contentType = connection.contentType?.lowercase(Locale.ROOT).orEmpty()
                if (contentType.isNotEmpty() && !contentType.contains("html")) return null

                return connection.inputStream.use { stream ->
                    readHeadBounded(stream, MAX_HTML_BYTES)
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

    internal fun readHeadBounded(stream: java.io.InputStream, maxBytes: Int): String {
        val buffer = ByteArray(16 * 1024)
        val out = ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
        var total = 0
        var matchIndex = 0

        while (total < maxBytes) {
            val read = stream.read(buffer, 0, minOf(buffer.size, maxBytes - total))
            if (read == -1) break

            var endOffset = read
            for (i in 0 until read) {
                val lowerByte = asciiToLower(buffer[i])
                if (lowerByte == HEAD_CLOSE_LOWER[matchIndex]) {
                    matchIndex++
                    if (matchIndex == HEAD_CLOSE_LOWER.size) {
                        endOffset = i + 1
                        break
                    }
                } else {
                    matchIndex = if (lowerByte == HEAD_CLOSE_LOWER[0]) 1 else 0
                }
            }

            out.write(buffer, 0, endOffset)
            total += endOffset
            if (matchIndex == HEAD_CLOSE_LOWER.size) break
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
        val tags = HashMap<String, String>()
        for (match in META_TAG_REGEX.findAll(html)) {
            val attrs = HashMap<String, String>()
            for (attr in ATTR_REGEX.findAll(match.value)) {
                val key = attr.groupValues[1].lowercase(Locale.ROOT)
                val rawVal = attr.groupValues[2]
                    .ifEmpty { attr.groupValues[3] }
                    .ifEmpty { attr.groupValues[4] }
                attrs[key] = decodeHtmlEntities(rawVal).trim()
            }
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

        return OpenGraphMetadata(
            title = cleanTitle,
            description = description,
            imageUrl = safeImage,
            videoUrl = safeVideo
        )
    }

    private fun cleanPlatformTitle(title: String, baseUrl: String): String {
        val host = UrlSanitizer.extractHost(baseUrl).orEmpty()
        if (host.contains("play.google.com")) {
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
