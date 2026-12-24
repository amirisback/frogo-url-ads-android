package com.frogobox.urlads.internal.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.frogobox.urlads.internal.security.UrlAdsLogger
import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.internal.security.UrlValidationResult
import com.frogobox.urlads.model.UrlAdsConfig
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import kotlin.math.max

/**
 * Zero-dependency bounded image loader for affiliate product photos and app icons.
 * Enforces [UrlSanitizer] validation on every redirect hop, caps download size to 2 MB,
 * preserves alpha transparency (`ARGB_8888`) for rounded Play Store icons,
 * and caches compressed image bytes (max 6 MB) for instant repeat rendering.
 */
internal object SafeImageLoader {

    private const val MAX_IMAGE_BYTES = 2 * 1024 * 1024
    private const val MAX_CACHE_BYTES = 6 * 1024 * 1024
    private const val MAX_CACHE_ENTRIES = 16
    private const val MAX_IMAGE_DIMENSION_PX = 1024
    private const val MAX_REDIRECTS = 3
    private const val CONNECT_TIMEOUT_MS = 6_000
    private const val READ_TIMEOUT_MS = 8_000
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

    private val cacheLock = Any()
    private var cachedBytesTotal = 0
    private val byteCache = LinkedHashMap<String, ByteArray>(16, 0.75f, true)

    fun loadBitmap(rawUrl: String, config: UrlAdsConfig): Bitmap? {
        val initial = UrlSanitizer.validate(rawUrl, config)
        if (initial !is UrlValidationResult.Valid) return null

        val cached = getCachedBytes(initial.normalizedUrl)
        if (cached != null) {
            return decodeSampledBitmap(cached)
        }

        val downloaded = fetchImageBytes(initial.normalizedUrl, config) ?: return null
        val bitmap = decodeSampledBitmap(downloaded) ?: return null
        putCachedBytes(initial.normalizedUrl, downloaded)
        return bitmap
    }

    /**
     * Warms the compressed-bytes cache without decoding a Bitmap.
     */
    fun prefetch(rawUrl: String, config: UrlAdsConfig) {
        val initial = UrlSanitizer.validate(rawUrl, config)
        if (initial !is UrlValidationResult.Valid) return
        if (getCachedBytes(initial.normalizedUrl) != null) return
        val downloaded = fetchImageBytes(initial.normalizedUrl, config) ?: return
        putCachedBytes(initial.normalizedUrl, downloaded)
    }

    internal fun clearCache() {
        synchronized(cacheLock) {
            byteCache.clear()
            cachedBytesTotal = 0
        }
    }

    private fun getCachedBytes(key: String): ByteArray? = synchronized(cacheLock) {
        byteCache[key]
    }

    internal fun clearCacheForTesting() {
        clearCache()
    }

    private fun putCachedBytes(key: String, bytes: ByteArray) {
        if (bytes.size > MAX_IMAGE_BYTES) return
        synchronized(cacheLock) {
            val previous = byteCache.put(key, bytes)
            if (previous != null) {
                cachedBytesTotal -= previous.size
            }
            cachedBytesTotal += bytes.size

            val iterator = byteCache.entries.iterator()
            while (iterator.hasNext() && (byteCache.size > MAX_CACHE_ENTRIES || cachedBytesTotal > MAX_CACHE_BYTES)) {
                val eldest = iterator.next()
                cachedBytesTotal -= eldest.value.size
                iterator.remove()
            }
        }
    }

    private fun fetchImageBytes(startUrl: String, config: UrlAdsConfig): ByteArray? {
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
                connection.setRequestProperty("Accept", "image/webp,image/png,image/jpeg,image/*;q=0.8")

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
                val contentType = connection.contentType
                if (contentType != null && !UrlSanitizer.isImageContentType(contentType)) return null

                val declaredLength = connection.contentLengthLong
                if (declaredLength > MAX_IMAGE_BYTES) return null

                return connection.inputStream.use { stream ->
                    readBoundedBytes(stream, MAX_IMAGE_BYTES)
                }
            } catch (e: Exception) {
                UrlAdsLogger.w("Affiliate media load failed: ${UrlSanitizer.redactForLogging(currentUrl)}", e)
                return null
            } finally {
                connection?.disconnect()
            }
        }
        return null
    }

    private fun readBoundedBytes(stream: InputStream, maxBytes: Int): ByteArray? {
        val buffer = ByteArray(8 * 1024)
        val output = ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            output.write(buffer, 0, read)
        }
        return if (total > 0) output.toByteArray() else null
    }

    private fun decodeSampledBitmap(bytes: ByteArray): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            null
        } else {
            var sampleSize = 1
            val largest = max(bounds.outWidth, bounds.outHeight)
            while (largest / sampleSize > MAX_IMAGE_DIMENSION_PX) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
        }
    } catch (e: OutOfMemoryError) {
        UrlAdsLogger.w("OutOfMemoryError decoding affiliate bitmap (${bytes.size} bytes)", e)
        null
    }
}
