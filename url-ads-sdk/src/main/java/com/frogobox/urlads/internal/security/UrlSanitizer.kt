package com.frogobox.urlads.internal.security

import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

internal sealed class UrlValidationResult {
    data class Valid(
        val normalizedUrl: String,
        val scheme: String,
        val host: String
    ) : UrlValidationResult()

    data class Invalid(val reason: String) : UrlValidationResult()
}

/**
 * Strict URL validator and domain policy enforcer applied at source ingestion,
 * every HTTP/WebView redirect hop, and every external browser launch.
 */
internal object UrlSanitizer {

    const val MAX_URL_LENGTH: Int = 2048
    const val MAX_REDIRECT_HOPS: Int = 5

    private val IMAGE_EXTENSIONS = setOf(
        ".png", ".jpg", ".jpeg", ".webp", ".gif", ".bmp", ".avif"
    )

    private val DIRECT_VIDEO_EXTENSIONS = setOf(
        ".mp4", ".webm", ".m3u8"
    )

    private val BLOCKED_DOWNLOAD_EXTENSIONS = setOf(
        ".apk", ".xapk", ".apks", ".aab", ".dex", ".jar", ".zip", ".exe", ".msi", ".dmg", ".sh", ".bat"
    )

    private const val APK_MIME_TYPE = "application/vnd.android.package-archive"

    fun validate(rawUrl: String?, config: UrlAdsConfig): UrlValidationResult =
        validateInternal(
            rawUrl = rawUrl,
            allowHttp = config.allowHttp,
            allowedDomains = config.allowedDomains,
            blockedDomains = config.blockedDomains,
            alreadyNormalized = true
        )

    fun validate(
        rawUrl: String?,
        allowHttp: Boolean = false,
        allowedDomains: Set<String> = emptySet(),
        blockedDomains: Set<String> = emptySet()
    ): UrlValidationResult =
        validateInternal(
            rawUrl = rawUrl,
            allowHttp = allowHttp,
            allowedDomains = allowedDomains,
            blockedDomains = blockedDomains,
            alreadyNormalized = false
        )

    private fun validateInternal(
        rawUrl: String?,
        allowHttp: Boolean,
        allowedDomains: Set<String>,
        blockedDomains: Set<String>,
        alreadyNormalized: Boolean
    ): UrlValidationResult {
        if (rawUrl == null) {
            return UrlValidationResult.Invalid("URL is null")
        }

        // Reject ASCII control characters anywhere in the raw input (including \u0000, \r, \n, \t)
        if (rawUrl.any { ch -> ch.code <= 0x1F || ch.code == 0x7F }) {
            return UrlValidationResult.Invalid("URL contains prohibited control characters")
        }

        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return UrlValidationResult.Invalid("URL is blank")
        }

        if (trimmed.length > MAX_URL_LENGTH) {
            return UrlValidationResult.Invalid("URL exceeds maximum length of $MAX_URL_LENGTH characters")
        }

        if (trimmed.startsWith("//")) {
            return UrlValidationResult.Invalid("Protocol-relative URLs are not allowed")
        }

        if (trimmed.any { it.isWhitespace() }) {
            return UrlValidationResult.Invalid("URL contains unencoded whitespace")
        }

        val uri = try {
            URI(trimmed)
        } catch (e: URISyntaxException) {
            return UrlValidationResult.Invalid("Malformed URI: ${e.reason}")
        }

        val scheme = uri.scheme?.lowercase(Locale.ROOT)
            ?: return UrlValidationResult.Invalid("Missing URL scheme")

        val isAllowedScheme = scheme == "https" || (allowHttp && scheme == "http")
        if (!isAllowedScheme) {
            return UrlValidationResult.Invalid("Disallowed URL scheme: $scheme")
        }

        if (uri.rawUserInfo != null || uri.userInfo != null || uri.rawAuthority?.contains('@') == true) {
            return UrlValidationResult.Invalid("URL userinfo credentials are not allowed")
        }

        val rawHost = uri.host
        if (rawHost.isNullOrBlank()) {
            return UrlValidationResult.Invalid("URL host is missing")
        }

        val host = rawHost.lowercase(Locale.ROOT).trimEnd('.')
        if (host.isEmpty()) {
            return UrlValidationResult.Invalid("URL host is empty after normalization")
        }

        if (uri.port != -1 && (uri.port < 1 || uri.port > 65535)) {
            return UrlValidationResult.Invalid("URL port is out of range")
        }

        val normalizedBlocked = if (alreadyNormalized) {
            blockedDomains
        } else {
            UrlAdsConfig.normalizeDomains(blockedDomains)
        }
        if (normalizedBlocked.any { domain -> matchesDomain(host, domain) }) {
            return UrlValidationResult.Invalid("Host '$host' is blocked by blockedDomains policy")
        }

        val normalizedAllowed = if (alreadyNormalized) {
            allowedDomains
        } else {
            UrlAdsConfig.normalizeDomains(allowedDomains)
        }
        if (normalizedAllowed.isNotEmpty() && normalizedAllowed.none { domain -> matchesDomain(host, domain) }) {
            return UrlValidationResult.Invalid("Host '$host' is not permitted by allowedDomains policy")
        }

        val normalizedUrl = scheme + trimmed.substring(scheme.length)
        return UrlValidationResult.Valid(
            normalizedUrl = normalizedUrl,
            scheme = scheme,
            host = host
        )
    }

    /**
     * Exact host or strict dot-boundary subdomain match.
     * Example: `example.com` matches `example.com` and `ads.example.com`,
     * but does NOT match `evil-example.com` or `notexample.com`.
     */
    fun matchesDomain(host: String, domain: String): Boolean {
        val normalizedHost = host.trim().lowercase(Locale.ROOT).trimEnd('.')
        val normalizedDomain = domain.trim().lowercase(Locale.ROOT).removePrefix("*.").trimStart('.').trimEnd('.')
        if (normalizedHost.isEmpty() || normalizedDomain.isEmpty()) return false
        return normalizedHost == normalizedDomain || normalizedHost.endsWith(".$normalizedDomain")
    }

    /**
     * Sanitizes a [UrlAdItem] against [config]. Returns `null` if [UrlAdItem.url] is invalid.
     * If [UrlAdItem.clickUrl] is present but fails validation, it is stripped to `null`.
     */
    fun sanitizeItem(item: UrlAdItem, config: UrlAdsConfig): UrlAdItem? {
        val urlCheck = validate(item.url, config)
        if (urlCheck !is UrlValidationResult.Valid) {
            return null
        }

        val safeClickUrl = item.clickUrl?.let { rawClick ->
            when (val clickCheck = validate(rawClick, config)) {
                is UrlValidationResult.Valid -> clickCheck.normalizedUrl
                is UrlValidationResult.Invalid -> null
            }
        }

        val safeAffiliate = item.affiliate?.let { meta ->
            val safeImageUrl = meta.imageUrl?.let { rawImg ->
                when (val imgCheck = validate(rawImg, config)) {
                    is UrlValidationResult.Valid -> imgCheck.normalizedUrl
                    is UrlValidationResult.Invalid -> null
                }
            }
            val safeVideoUrl = meta.videoUrl?.let { rawVid ->
                when (val vidCheck = validate(rawVid, config)) {
                    is UrlValidationResult.Valid -> vidCheck.normalizedUrl
                    is UrlValidationResult.Invalid -> null
                }
            }
            val safeProductPageUrl = meta.productPageUrl?.let { rawPage ->
                when (val pageCheck = validate(rawPage, config)) {
                    is UrlValidationResult.Valid -> pageCheck.normalizedUrl
                    is UrlValidationResult.Invalid -> null
                }
            }
            val safeGalleryUrls = meta.galleryUrls.mapNotNull { rawMedia ->
                when (val mediaCheck = validate(rawMedia, config)) {
                    is UrlValidationResult.Valid -> mediaCheck.normalizedUrl
                    is UrlValidationResult.Invalid -> null
                }
            }
            meta.copy(
                imageUrl = safeImageUrl,
                videoUrl = safeVideoUrl,
                productPageUrl = safeProductPageUrl,
                galleryUrls = safeGalleryUrls
            )
        }

        return item.copy(
            url = urlCheck.normalizedUrl,
            clickUrl = safeClickUrl,
            affiliate = safeAffiliate
        )
    }

    fun sanitizeItems(items: List<UrlAdItem>, config: UrlAdsConfig): List<UrlAdItem> =
        items.mapNotNull { sanitizeItem(it, config) }

    fun isLikelyImageUrl(url: String): Boolean {
        val path = try {
            URI(url).path?.lowercase(Locale.ROOT).orEmpty()
        } catch (_: URISyntaxException) {
            return false
        }
        return IMAGE_EXTENSIONS.any { ext -> path.endsWith(ext) }
    }

    fun isLikelyDirectVideoUrl(url: String): Boolean {
        val path = try {
            URI(url).path?.lowercase(Locale.ROOT).orEmpty()
        } catch (_: URISyntaxException) {
            return false
        }
        return DIRECT_VIDEO_EXTENSIONS.any { ext -> path.endsWith(ext) }
    }

    fun isImageContentType(contentType: String?): Boolean {
        val mediaType = contentType
            ?.substringBefore(';')
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?: return false
        return mediaType.startsWith("image/")
    }

    fun isBlockedDownload(url: String, mimeType: String?): Boolean {
        val normalizedMime = mimeType
            ?.substringBefore(';')
            ?.trim()
            ?.lowercase(Locale.ROOT)
            .orEmpty()
        if (normalizedMime == APK_MIME_TYPE) {
            return true
        }
        val path = try {
            URI(url).path?.lowercase(Locale.ROOT).orEmpty()
        } catch (_: URISyntaxException) {
            return true
        }
        return BLOCKED_DOWNLOAD_EXTENSIONS.any { ext -> path.endsWith(ext) }
    }

    fun extractHost(url: String): String? = try {
        URI(url).host?.lowercase(Locale.ROOT)
    } catch (_: URISyntaxException) {
        null
    }

    /**
     * Redacts query parameters and fragments before writing any URL to debug logs.
     */
    fun redactForLogging(url: String): String = try {
        val uri = URI(url)
        val scheme = uri.scheme ?: "unknown"
        val host = uri.host ?: "invalid-host"
        val path = uri.path.orEmpty()
        "$scheme://$host$path"
    } catch (_: URISyntaxException) {
        "<malformed-url>"
    }
}
