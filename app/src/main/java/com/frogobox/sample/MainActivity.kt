package com.frogobox.sample

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frogobox.sample.ui.theme.ConsoleBorder
import com.frogobox.sample.ui.theme.ConsoleSurface
import com.frogobox.sample.ui.theme.ConsoleTagError
import com.frogobox.sample.ui.theme.ConsoleTagInfo
import com.frogobox.sample.ui.theme.ConsoleTagSuccess
import com.frogobox.sample.ui.theme.ConsoleTagWarn
import com.frogobox.sample.ui.theme.ConsoleTextMuted
import com.frogobox.sample.ui.theme.ConsoleTextPrimary
import com.frogobox.sample.ui.theme.KickStartTheme
import com.frogobox.sample.ui.theme.StatusCappedBgDark
import com.frogobox.sample.ui.theme.StatusCappedBgLight
import com.frogobox.sample.ui.theme.StatusCappedFgDark
import com.frogobox.sample.ui.theme.StatusCappedFgLight
import com.frogobox.sample.ui.theme.StatusErrorBgDark
import com.frogobox.sample.ui.theme.StatusErrorBgLight
import com.frogobox.sample.ui.theme.StatusErrorFgDark
import com.frogobox.sample.ui.theme.StatusErrorFgLight
import com.frogobox.sample.ui.theme.StatusIdleBgDark
import com.frogobox.sample.ui.theme.StatusIdleBgLight
import com.frogobox.sample.ui.theme.StatusIdleFgDark
import com.frogobox.sample.ui.theme.StatusIdleFgLight
import com.frogobox.sample.ui.theme.StatusLoadingBgDark
import com.frogobox.sample.ui.theme.StatusLoadingBgLight
import com.frogobox.sample.ui.theme.StatusLoadingFgDark
import com.frogobox.sample.ui.theme.StatusLoadingFgLight
import com.frogobox.sample.ui.theme.StatusReadyBgDark
import com.frogobox.sample.ui.theme.StatusReadyBgLight
import com.frogobox.sample.ui.theme.StatusReadyFgDark
import com.frogobox.sample.ui.theme.StatusReadyFgLight
import com.frogobox.urlads.api.AffiliateCsvParser
import com.frogobox.urlads.api.UrlAdsSdk
import com.frogobox.urlads.api.UrlInterstitialAd
import com.frogobox.urlads.api.UrlInterstitialLoadCallback
import com.frogobox.urlads.api.UrlInterstitialShowCallback
import com.frogobox.urlads.model.AdContentType
import com.frogobox.urlads.model.AffiliateMetadata
import com.frogobox.urlads.model.AffiliatePlatform
import com.frogobox.urlads.model.ClickBehavior
import com.frogobox.urlads.model.RotationStrategy
import com.frogobox.urlads.model.UrlAdError
import com.frogobox.urlads.model.UrlAdErrorCode
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            KickStartTheme {
                UrlAdsPlaygroundScreen()
            }
        }
    }
}

internal enum class PlaygroundStatus {
    IDLE,
    LOADING,
    READY,
    CAPPED,
    ERROR
}

internal enum class OneTapDecision {
    BLOCKED_LOADING,
    HOST_UNAVAILABLE,
    SHOW_READY,
    LOAD_AND_SHOW
}

internal fun decideOneTapAction(
    status: PlaygroundStatus,
    isAdReady: Boolean,
    isHostActivityUsable: Boolean
): OneTapDecision = when {
    status == PlaygroundStatus.LOADING -> OneTapDecision.BLOCKED_LOADING
    !isHostActivityUsable -> OneTapDecision.HOST_UNAVAILABLE
    isAdReady -> OneTapDecision.SHOW_READY
    else -> OneTapDecision.LOAD_AND_SHOW
}

internal fun resolvePostFailureStatus(errorCode: UrlAdErrorCode): PlaygroundStatus =
    if (errorCode == UrlAdErrorCode.FREQUENCY_CAPPED) {
        PlaygroundStatus.CAPPED
    } else {
        PlaygroundStatus.ERROR
    }

internal fun resolvePostDismissStatus(remainingCooldownMillis: Long): PlaygroundStatus =
    if (remainingCooldownMillis > 0L) {
        PlaygroundStatus.CAPPED
    } else {
        PlaygroundStatus.IDLE
    }

internal fun resolvePostConfigStatus(
    currentStatus: PlaygroundStatus,
    isAdReady: Boolean,
    remainingCooldownMillis: Long
): PlaygroundStatus = when {
    currentStatus == PlaygroundStatus.LOADING -> PlaygroundStatus.LOADING
    isAdReady -> PlaygroundStatus.READY
    remainingCooldownMillis > 0L -> PlaygroundStatus.CAPPED
    else -> PlaygroundStatus.IDLE
}

internal fun resolveTickerStatus(
    currentStatus: PlaygroundStatus,
    isAdReady: Boolean,
    remainingCooldownMillis: Long,
    impressionsInSession: Int,
    maxImpressionsPerSession: Int?
): PlaygroundStatus {
    val impressionCapped = maxImpressionsPerSession != null &&
        maxImpressionsPerSession > 0 &&
        impressionsInSession >= maxImpressionsPerSession
    return when {
        (remainingCooldownMillis > 0L || impressionCapped) && currentStatus == PlaygroundStatus.IDLE ->
            PlaygroundStatus.CAPPED
        remainingCooldownMillis == 0L && !impressionCapped && currentStatus == PlaygroundStatus.CAPPED && !isAdReady ->
            PlaygroundStatus.IDLE
        else -> currentStatus
    }
}

internal fun formatPreviewPrice(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return if (
        trimmed.startsWith("Rp", ignoreCase = true) ||
        trimmed.startsWith("$") ||
        trimmed.equals("Gratis", ignoreCase = true) ||
        trimmed.equals("Free", ignoreCase = true)
    ) {
        " $trimmed"
    } else {
        " Rp$trimmed"
    }
}

private enum class LogSeverity {
    INFO,
    SUCCESS,
    WARN,
    ERROR
}

private data class EventLogEntry(
    val id: Long,
    val timestamp: String,
    val tag: String,
    val message: String,
    val severity: LogSeverity
)

private fun loadPresetShopeeCsv(context: Context): List<UrlAdItem> = try {
    context.assets.open("shopee_affiliate_sample.csv").use { stream ->
        AffiliateCsvParser.parse(stream, defaultPlatform = AffiliatePlatform.SHOPEE)
    }
} catch (_: Exception) {
    emptyList()
}

internal fun presetPlayStore(): List<UrlAdItem> = listOf(
    UrlAdItem(
        id = "playstore_beatpulsetile",
        url = "https://play.google.com/store/apps/details?id=com.cocopocinki.piano.tiles.game.beatpulsetilepianorhythm",
        title = "Beat Pulse Tile: Piano Rhythm",
        ctaText = AffiliatePlatform.PLAY_STORE.defaultCtaText,
        clickUrl = "https://play.google.com/store/apps/details?id=com.cocopocinki.piano.tiles.game.beatpulsetilepianorhythm",
        contentType = AdContentType.AFFILIATE_CARD,
        clickBehavior = ClickBehavior.EXTERNAL_BROWSER,
        affiliate = AffiliateMetadata(
            platform = AffiliatePlatform.PLAY_STORE,
            productId = "com.cocopocinki.piano.tiles.game.beatpulsetilepianorhythm",
            price = "Gratis",
            shopName = "Google Play"
        )
    )
)

internal fun presetSocialCreator(): List<UrlAdItem> = listOf(
    UrlAdItem(
        id = "youtube_video_sample",
        url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
        title = "Contoh Video YouTube",
        clickUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
        contentType = AdContentType.AFFILIATE_CARD,
        clickBehavior = ClickBehavior.EXTERNAL_BROWSER,
        affiliate = AffiliateMetadata(platform = AffiliatePlatform.YOUTUBE)
    ),
    UrlAdItem(
        id = "youtube_channel_sample",
        url = "https://www.youtube.com/@GoogleDevelopers",
        title = "Google for Developers",
        clickUrl = "https://www.youtube.com/@GoogleDevelopers",
        contentType = AdContentType.AFFILIATE_CARD,
        clickBehavior = ClickBehavior.EXTERNAL_BROWSER,
        affiliate = AffiliateMetadata(platform = AffiliatePlatform.YOUTUBE)
    ),
    UrlAdItem(
        id = "tiktok_account_sample",
        url = "https://www.tiktok.com/@tiktok",
        title = "TikTok Official",
        clickUrl = "https://www.tiktok.com/@tiktok",
        contentType = AdContentType.AFFILIATE_CARD,
        clickBehavior = ClickBehavior.EXTERNAL_BROWSER,
        affiliate = AffiliateMetadata(platform = AffiliatePlatform.TIKTOK_ACCOUNT)
    ),
    UrlAdItem(
        id = "instagram_account_sample",
        url = "https://www.instagram.com/instagram/",
        title = "Instagram",
        clickUrl = "https://www.instagram.com/instagram/",
        contentType = AdContentType.AFFILIATE_CARD,
        clickBehavior = ClickBehavior.EXTERNAL_BROWSER,
        affiliate = AffiliateMetadata(platform = AffiliatePlatform.INSTAGRAM)
    ),
    UrlAdItem(
        id = "x_account_sample",
        url = "https://x.com/android",
        title = "Android",
        clickUrl = "https://x.com/android",
        contentType = AdContentType.AFFILIATE_CARD,
        clickBehavior = ClickBehavior.EXTERNAL_BROWSER,
        affiliate = AffiliateMetadata(platform = AffiliatePlatform.X)
    ),
    UrlAdItem(
        id = "lynkid_sample",
        url = "https://lynk.id/frogobox",
        title = "FrogoBox Digital Store",
        clickUrl = "https://lynk.id/frogobox",
        contentType = AdContentType.AFFILIATE_CARD,
        clickBehavior = ClickBehavior.EXTERNAL_BROWSER,
        affiliate = AffiliateMetadata(
            platform = AffiliatePlatform.LYNK_ID,
            price = "Gratis"
        )
    )
)

private fun presetAffiliateMix(context: Context): List<UrlAdItem> {
    val shopeeItems = loadPresetShopeeCsv(context).take(2)
    val tiktokSample = UrlAdItem(
        id = "tiktok_sample_1",
        url = "https://shop-id.tokopedia.com",
        title = "Contoh Kartu Iklan TikTok Shop Affiliate (ganti URL dengan link vt.tiktok.com Anda)",
        ctaText = AffiliatePlatform.TIKTOK.defaultCtaText,
        clickUrl = "https://shop-id.tokopedia.com",
        contentType = AdContentType.AFFILIATE_CARD,
        clickBehavior = ClickBehavior.EXTERNAL_BROWSER,
        affiliate = AffiliateMetadata(
            platform = AffiliatePlatform.TIKTOK,
            price = "49,9RB",
            soldCount = "2RB+",
            shopName = "TikTok Shop Demo"
        )
    )
    return shopeeItems + tiktokSample + presetPlayStore()
}

/** One sample per link type. Replace the URLs with your own product, store, profile, and affiliate links. */
internal fun presetTokopediaTikTok(): List<UrlAdItem> = listOf(
    UrlAdItem(
        id = "tokopedia_product_sample",
        url = "https://www.tokopedia.com",
        title = "Contoh Produk Tokopedia (ganti dengan link produk Anda)",
        clickUrl = "https://www.tokopedia.com",
        contentType = AdContentType.AFFILIATE_CARD,
        clickBehavior = ClickBehavior.EXTERNAL_BROWSER,
        affiliate = AffiliateMetadata(
            platform = AffiliatePlatform.TOKOPEDIA,
            price = "49,9RB",
            soldCount = "2RB+",
            shopName = "Toko Demo"
        )
    ),
    UrlAdItem(
        id = "tokopedia_store_sample",
        url = "https://www.tokopedia.com/samsung-digital",
        title = "Contoh Toko Tokopedia",
        clickUrl = "https://www.tokopedia.com/samsung-digital",
        contentType = AdContentType.AFFILIATE_CARD,
        clickBehavior = ClickBehavior.EXTERNAL_BROWSER,
        affiliate = AffiliateMetadata(platform = AffiliatePlatform.TOKOPEDIA_STORE)
    ),
    UrlAdItem(
        id = "tiktok_profile_sample",
        url = "https://www.tiktok.com/@tiktok",
        title = "TikTok Official",
        clickUrl = "https://www.tiktok.com/@tiktok",
        contentType = AdContentType.AFFILIATE_CARD,
        clickBehavior = ClickBehavior.EXTERNAL_BROWSER,
        affiliate = AffiliateMetadata(platform = AffiliatePlatform.TIKTOK_ACCOUNT)
    ),
    UrlAdItem(
        id = "tiktok_product_sample",
        url = "https://shop-id.tokopedia.com",
        title = "Contoh Produk TikTok Shop (ganti dengan link produk Anda)",
        clickUrl = "https://shop-id.tokopedia.com",
        contentType = AdContentType.AFFILIATE_CARD,
        clickBehavior = ClickBehavior.EXTERNAL_BROWSER,
        affiliate = AffiliateMetadata(
            platform = AffiliatePlatform.TIKTOK_PRODUCT,
            price = "49,9RB",
            soldCount = "2RB+",
            shopName = "TikTok Shop Demo"
        )
    ),
    UrlAdItem(
        id = "tiktok_affiliate_sample",
        url = "https://shop-id.tokopedia.com",
        title = "Contoh Affiliate TikTok (ganti dengan link vt.tiktok.com Anda)",
        clickUrl = "https://shop-id.tokopedia.com",
        contentType = AdContentType.AFFILIATE_CARD,
        clickBehavior = ClickBehavior.EXTERNAL_BROWSER,
        affiliate = AffiliateMetadata(
            platform = AffiliatePlatform.TIKTOK,
            price = "49,9RB",
            soldCount = "2RB+",
            shopName = "TikTok Shop Demo"
        )
    ),
    UrlAdItem(
        id = "tiktok_video_sample",
        url = "https://www.tiktok.com/@scout2015/video/6718335390845095173",
        title = "Contoh Video TikTok (ganti dengan link video Anda)",
        clickBehavior = ClickBehavior.EXTERNAL_BROWSER
    )
)

internal fun presetWebValid(): List<UrlAdItem> = listOf(
    UrlAdItem(
        id = "web-example",
        url = "https://example.com",
        title = "Example Promo Page",
        ctaText = "Visit Site",
        clickUrl = "https://example.com",
        weight = 3
    ),
    UrlAdItem(
        id = "web-android",
        url = "https://developer.android.com",
        title = "Android Developers",
        ctaText = "Explore Docs",
        clickUrl = "https://developer.android.com",
        weight = 2
    ),
    UrlAdItem(
        id = "web-wikipedia",
        url = "https://www.wikipedia.org",
        title = "Wikipedia Portal",
        weight = 1
    )
)

internal fun presetHybridImage(): List<UrlAdItem> = listOf(
    UrlAdItem(
        id = "img-kotlin",
        url = "https://developer.android.com/static/images/social/android-developers.png",
        title = "Direct Image Creative",
        ctaText = "Learn More",
        clickUrl = "https://developer.android.com",
        contentType = AdContentType.IMAGE,
        weight = 2
    ),
    UrlAdItem(
        id = "web-fallback",
        url = "https://example.com",
        title = "Landing Page Companion",
        ctaText = "Open Page",
        weight = 1
    )
)

internal fun presetFallback404(): List<UrlAdItem> = listOf(
    UrlAdItem(
        id = "broken-404",
        url = "https://example.com/this-path-does-not-exist-404",
        title = "Broken 404 Candidate"
    ),
    UrlAdItem(
        id = "healthy-fallback",
        url = "https://example.com",
        title = "Healthy Fallback Page",
        ctaText = "Open Offer"
    )
)

internal fun presetSecurityMix(): List<UrlAdItem> = listOf(
    UrlAdItem(
        id = "safe-https",
        url = "https://example.com",
        title = "Valid HTTPS Item"
    ),
    UrlAdItem(
        id = "cleartext-http",
        url = "http://example.com",
        title = "Cleartext HTTP"
    ),
    UrlAdItem(
        id = "xss-js",
        url = "javascript:alert(1)",
        title = "Blocked JS Scheme"
    ),
    UrlAdItem(
        id = "local-file",
        url = "file:///etc/hosts",
        title = "Blocked File Scheme"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UrlAdsPlaygroundScreen() {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.US) }

    val sourceItems = remember {
        mutableStateListOf<UrlAdItem>().apply { addAll(presetWebValid()) }
    }
    val logs = remember { mutableStateListOf<EventLogEntry>() }
    var nextLogId by remember { mutableLongStateOf(1L) }

    var status by remember { mutableStateOf(PlaygroundStatus.IDLE) }
    var autoShowPending by remember { mutableStateOf(false) }
    var isReady by remember { mutableStateOf(false) }
    var loadedItem by remember { mutableStateOf<UrlAdItem?>(null) }
    var loadStartedAtMs by remember { mutableLongStateOf(0L) }
    var activeSanitizedCount by remember { mutableIntStateOf(0) }
    var impressionsCount by remember { mutableIntStateOf(0) }
    var remainingCooldownSec by remember { mutableIntStateOf(0) }

    // Config state
    var rotationStrategy by remember { mutableStateOf(RotationStrategy.SEQUENTIAL) }
    var clickBehavior by remember { mutableStateOf(ClickBehavior.EXTERNAL_BROWSER) }
    val closeDelayState = remember { SliderState(value = 3f, steps = 4, trackRange = 0f..5f) }
    var cooldownInput by remember { mutableStateOf("0") }
    var maxImpressionsInput by remember { mutableStateOf("5") }
    var unlimitedImpressions by remember { mutableStateOf(false) }
    var allowedDomainsInput by remember { mutableStateOf("") }
    var allowHttp by remember { mutableStateOf(false) }
    var appliedMaxImpressions by remember { mutableStateOf<Int?>(5) }

    fun appendLog(tag: String, message: String, severity: LogSeverity) {
        val entry = EventLogEntry(
            id = nextLogId++,
            timestamp = timeFormatter.format(Date()),
            tag = tag,
            message = message,
            severity = severity
        )
        logs.add(0, entry)
        if (logs.size > 100) {
            logs.removeAt(logs.lastIndex)
        }
    }

    val interstitialAd = remember { UrlInterstitialAd(context.applicationContext) }
    DisposableEffect(Unit) {
        onDispose {
            interstitialAd.destroy()
        }
    }

    fun applyConfiguration(reason: String) {
        val parsedDomains = allowedDomainsInput
            .split(",", ";", " ")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        val cooldownSeconds = cooldownInput.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val maxCap = if (unlimitedImpressions) null else maxImpressionsInput.toIntOrNull()?.takeIf { it > 0 }
        appliedMaxImpressions = maxCap
        val delaySeconds = closeDelayState.value.roundToInt().coerceIn(
            UrlAdsConfig.MIN_CLOSE_DELAY_SECONDS,
            UrlAdsConfig.MAX_CLOSE_DELAY_SECONDS
        )

        UrlAdsSdk.initialize(context.applicationContext) {
            adSources = sourceItems.toList()
            this.rotationStrategy = rotationStrategy
            this.defaultCloseDelaySeconds = delaySeconds
            this.cooldownSeconds = cooldownSeconds
            this.maxImpressionsPerSession = maxCap
            this.allowHttp = allowHttp
            this.clickBehavior = clickBehavior
            this.allowedDomains = parsedDomains
            this.enableDebugLogging = true
        }

        activeSanitizedCount = UrlAdsSdk.getActiveSourceCount()
        impressionsCount = UrlAdsSdk.getSessionImpressionCount()
        val remMs = UrlAdsSdk.getRemainingCooldownMillis()
        remainingCooldownSec = if (remMs > 0L) ceil(remMs / 1000.0).toInt() else 0
        isReady = interstitialAd.isReady
        status = resolvePostConfigStatus(
            currentStatus = status,
            isAdReady = isReady,
            remainingCooldownMillis = remMs
        )

        appendLog(
            tag = "CONFIG",
            message = "$reason | valid=$activeSanitizedCount/${sourceItems.size}, " +
                "rot=$rotationStrategy, delay=${delaySeconds}s, cap=${maxCap ?: "INF"}, " +
                "cd=${cooldownSeconds}s, http=$allowHttp, allow=${parsedDomains.ifEmpty { setOf("*") }}",
            severity = LogSeverity.INFO
        )
    }

    LaunchedEffect(Unit) {
        applyConfiguration("Initial SDK setup")
    }

    // Periodic live cooldown & impression ticker
    LaunchedEffect(Unit) {
        while (true) {
            delay(500L)
            if (UrlAdsSdk.isInitialized()) {
                impressionsCount = UrlAdsSdk.getSessionImpressionCount()
                val remMs = UrlAdsSdk.getRemainingCooldownMillis()
                remainingCooldownSec = if (remMs > 0L) ceil(remMs / 1000.0).toInt() else 0
                status = resolveTickerStatus(
                    currentStatus = status,
                    isAdReady = isReady,
                    remainingCooldownMillis = remMs,
                    impressionsInSession = impressionsCount,
                    maxImpressionsPerSession = appliedMaxImpressions
                )
            }
        }
    }

    fun triggerShow() {
        val hostActivity = activity
        if (hostActivity == null || hostActivity.isFinishing || hostActivity.isDestroyed) {
            isReady = interstitialAd.isReady
            status = PlaygroundStatus.ERROR
            appendLog(
                tag = "SHOW_ERR",
                message = "Host Activity unavailable or finishing",
                severity = LogSeverity.ERROR
            )
            return
        }
        isReady = false
        interstitialAd.show(hostActivity, object : UrlInterstitialShowCallback {
            override fun onAdShowed(adItem: UrlAdItem) {
                impressionsCount = UrlAdsSdk.getSessionImpressionCount()
                appendLog("SHOWED", "id=${adItem.id}", LogSeverity.SUCCESS)
            }

            override fun onAdClicked(adItem: UrlAdItem, targetUrl: String) {
                appendLog("CLICKED", "id=${adItem.id} -> $targetUrl", LogSeverity.INFO)
            }

            override fun onAdDismissed(adItem: UrlAdItem) {
                isReady = interstitialAd.isReady
                loadedItem = null
                val remMs = UrlAdsSdk.getRemainingCooldownMillis()
                remainingCooldownSec = if (remMs > 0L) ceil(remMs / 1000.0).toInt() else 0
                status = resolvePostDismissStatus(remMs)
                appendLog("DISMISSED", "id=${adItem.id}", LogSeverity.INFO)
            }

            override fun onAdError(adItem: UrlAdItem?, error: UrlAdError) {
                isReady = interstitialAd.isReady
                if (!isReady) {
                    loadedItem = null
                }
                status = resolvePostFailureStatus(error.code)
                appendLog(
                    tag = "SHOW_ERR",
                    message = "id=${adItem?.id ?: "-"} ${error.code}: ${error.message}",
                    severity = LogSeverity.ERROR
                )
            }
        })
    }

    fun triggerLoad(autoShowOnLoaded: Boolean = false) {
        if (status == PlaygroundStatus.LOADING) return
        autoShowPending = autoShowOnLoaded
        status = PlaygroundStatus.LOADING
        isReady = false
        loadedItem = null
        loadStartedAtMs = SystemClock.elapsedRealtime()
        appendLog(
            tag = "LOAD_REQ",
            message = "mode=${if (autoShowOnLoaded) "one-tap" else "manual"}, " +
                "strategy=$rotationStrategy, activePool=$activeSanitizedCount",
            severity = LogSeverity.INFO
        )

        interstitialAd.load(object : UrlInterstitialLoadCallback {
            override fun onAdLoaded(adItem: UrlAdItem) {
                val elapsed = SystemClock.elapsedRealtime() - loadStartedAtMs
                autoShowPending = false
                isReady = interstitialAd.isReady
                loadedItem = adItem
                status = PlaygroundStatus.READY
                appendLog(
                    tag = "LOADED",
                    message = "id=${adItem.id} (${elapsed}ms) -> ${adItem.url}",
                    severity = LogSeverity.SUCCESS
                )
                if (autoShowOnLoaded) {
                    triggerShow()
                }
            }

            override fun onAdFailedToLoad(error: UrlAdError) {
                autoShowPending = false
                isReady = false
                loadedItem = null
                status = resolvePostFailureStatus(error.code)
                appendLog(
                    tag = "LOAD_FAIL",
                    message = "${error.code}: ${error.message}",
                    severity = if (error.code == UrlAdErrorCode.FREQUENCY_CAPPED) {
                        LogSeverity.WARN
                    } else {
                        LogSeverity.ERROR
                    }
                )
            }
        })
    }

    fun triggerRequestAndShow() {
        when (
            decideOneTapAction(
                status = status,
                isAdReady = interstitialAd.isReady,
                isHostActivityUsable = activity.isUsableForAdDisplay()
            )
        ) {
            OneTapDecision.BLOCKED_LOADING -> return
            OneTapDecision.HOST_UNAVAILABLE -> {
                autoShowPending = false
                isReady = interstitialAd.isReady
                status = PlaygroundStatus.ERROR
                appendLog(
                    tag = "SHOW_ERR",
                    message = "Host Activity unavailable or finishing",
                    severity = LogSeverity.ERROR
                )
            }
            OneTapDecision.SHOW_READY -> {
                appendLog(
                    tag = "ONE_TAP",
                    message = "Ad already ready (id=${loadedItem?.id ?: "-"}) -> showing immediately",
                    severity = LogSeverity.INFO
                )
                triggerShow()
            }
            OneTapDecision.LOAD_AND_SHOW -> {
                autoShowPending = true
                appendLog(
                    tag = "ONE_TAP",
                    message = "Requesting ad -> auto-show on load (strategy=$rotationStrategy)",
                    severity = LogSeverity.INFO
                )
                triggerLoad(autoShowOnLoaded = true)
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "URL Ads Playground",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val capLabel = if (unlimitedImpressions) "INF" else (maxImpressionsInput.ifBlank { "-" })
                        Text(
                            text = "v1.0.0 • Pool $activeSanitizedCount/${sourceItems.size} • Imp $impressionsCount/$capLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    StatusBadgePill(
                        status = status,
                        remainingCooldownSec = remainingCooldownSec
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            val isWideLayout = maxWidth >= 840.dp

            val controlsContent: @Composable (Modifier) -> Unit = { mod ->
                Column(
                    modifier = mod
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    InterstitialActionDeckPanel(
                        status = status,
                        autoShowPending = autoShowPending,
                        isReady = isReady,
                        loadedItem = loadedItem,
                        rotationStrategy = rotationStrategy,
                        clickBehavior = clickBehavior,
                        onRequestAndShow = { triggerRequestAndShow() },
                        onLoadAd = { triggerLoad(autoShowOnLoaded = false) },
                        onShowAd = { triggerShow() },
                        onResetCap = {
                            UrlAdsSdk.resetSessionFrequencyCap()
                            impressionsCount = 0
                            remainingCooldownSec = 0
                            if (status == PlaygroundStatus.CAPPED) {
                                status = PlaygroundStatus.IDLE
                            }
                            appendLog("CAP_RESET", "Session impressions & cooldown cleared", LogSeverity.INFO)
                        }
                    )

                    UrlSourcePoolPanel(
                        sourceItems = sourceItems,
                        onSelectPreset = { items, allowedDomains, reason ->
                            sourceItems.clear()
                            sourceItems.addAll(items)
                            allowedDomainsInput = allowedDomains
                            applyConfiguration(reason)
                        },
                        onAddItem = { item ->
                            sourceItems.add(item)
                            applyConfiguration("Added URL item")
                        },
                        onRemoveItemAt = { idx ->
                            if (idx in sourceItems.indices) {
                                sourceItems.removeAt(idx)
                                applyConfiguration("Removed URL item")
                            }
                        }
                    )

                    DeliverySecurityConfigPanel(
                        rotationStrategy = rotationStrategy,
                        onRotationStrategyChange = { rotationStrategy = it },
                        clickBehavior = clickBehavior,
                        onClickBehaviorChange = { clickBehavior = it },
                        closeDelayState = closeDelayState,
                        cooldownInput = cooldownInput,
                        onCooldownInputChange = { cooldownInput = it },
                        maxImpressionsInput = maxImpressionsInput,
                        onMaxImpressionsInputChange = { maxImpressionsInput = it },
                        unlimitedImpressions = unlimitedImpressions,
                        onUnlimitedImpressionsChange = { unlimitedImpressions = it },
                        allowedDomainsInput = allowedDomainsInput,
                        onAllowedDomainsInputChange = { allowedDomainsInput = it },
                        allowHttp = allowHttp,
                        onAllowHttpChange = { allowHttp = it },
                        onApplyConfig = { applyConfiguration("Applied updated config") }
                    )

                    if (!isWideLayout) {
                        LiveEventConsolePanel(
                            logs = logs,
                            onClear = { logs.clear() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                        )
                    }
                }
            }

            if (isWideLayout) {
                Row(modifier = Modifier.fillMaxSize()) {
                    controlsContent(
                        Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                    )
                    LiveEventConsolePanel(
                        logs = logs,
                        onClear = { logs.clear() },
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                            .padding(top = 16.dp, end = 16.dp, bottom = 16.dp)
                    )
                }
            } else {
                controlsContent(Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun InterstitialActionDeckPanel(
    status: PlaygroundStatus,
    autoShowPending: Boolean,
    isReady: Boolean,
    loadedItem: UrlAdItem?,
    rotationStrategy: RotationStrategy,
    clickBehavior: ClickBehavior,
    onRequestAndShow: () -> Unit,
    onLoadAd: () -> Unit,
    onShowAd: () -> Unit,
    onResetCap: () -> Unit
) {
    ConsoleSectionPanel(title = "INTERSTITIAL CONTROLS") {
        val isLoading = status == PlaygroundStatus.LOADING
        val isOneTapLoading = isLoading && autoShowPending
        val isManualLoading = isLoading && !autoShowPending

        Button(
            onClick = onRequestAndShow,
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            if (isOneTapLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Requesting & Showing…",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = "Request & Show Ad",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilledTonalButton(
                onClick = onLoadAd,
                enabled = !isLoading,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                if (isManualLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Loading…",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = "Load Ad",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedButton(
                onClick = onShowAd,
                enabled = isReady && !isLoading,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    text = "Show Ad",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = loadedItem?.let { "Ready: ${it.id}" }
                    ?: "Strategy: $rotationStrategy • Click: $clickBehavior",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onResetCap) {
                Text("Reset Cap")
            }
        }
    }
}

@Composable
private fun UrlSourcePoolPanel(
    sourceItems: List<UrlAdItem>,
    onSelectPreset: (items: List<UrlAdItem>, allowedDomains: String, reason: String) -> Unit,
    onAddItem: (UrlAdItem) -> Unit,
    onRemoveItemAt: (Int) -> Unit
) {
    val context = LocalContext.current

    var newUrlInput by remember { mutableStateOf("") }
    var selectedPreset by remember { mutableStateOf("Web Valid (3)") }
    var showMetadataForm by remember { mutableStateOf(false) }
    var metaTitle by remember { mutableStateOf("") }
    var metaCta by remember { mutableStateOf("") }
    var metaClickUrl by remember { mutableStateOf("") }
    var metaWeight by remember { mutableStateOf("1") }
    var metaContentType by remember { mutableStateOf(AdContentType.AUTO) }
    var metaPrice by remember { mutableStateOf("") }
    var metaSold by remember { mutableStateOf("") }
    var metaShop by remember { mutableStateOf("") }
    var metaImageUrl by remember { mutableStateOf("") }
    var metaVideoUrl by remember { mutableStateOf("") }

    ConsoleSectionPanel(title = "URL SOURCE POOL (${sourceItems.size})") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedPreset == "Shopee CSV (19)",
                onClick = {
                    selectedPreset = "Shopee CSV (19)"
                    val items = loadPresetShopeeCsv(context)
                    onSelectPreset(
                        items,
                        AffiliatePlatform.ALL_DOMAINS.joinToString(", "),
                        "Preset: Shopee CSV (${items.size})"
                    )
                },
                label = { Text("Shopee CSV (19)") }
            )
            FilterChip(
                selected = selectedPreset == "Play Store",
                onClick = {
                    selectedPreset = "Play Store"
                    onSelectPreset(
                        presetPlayStore(),
                        AffiliatePlatform.PLAY_STORE.defaultDomains.joinToString(", "),
                        "Preset: Play Store"
                    )
                },
                label = { Text("Play Store") }
            )
            FilterChip(
                selected = selectedPreset == "Social & Creator (6)",
                onClick = {
                    selectedPreset = "Social & Creator (6)"
                    val items = presetSocialCreator()
                    onSelectPreset(
                        items,
                        AffiliatePlatform.ALL_DOMAINS.joinToString(", "),
                        "Preset: Social & Creator (${items.size})"
                    )
                },
                label = { Text("Social & Creator (6)") }
            )
            FilterChip(
                selected = selectedPreset == "Affiliate Mix",
                onClick = {
                    selectedPreset = "Affiliate Mix"
                    onSelectPreset(
                        presetAffiliateMix(context),
                        AffiliatePlatform.ALL_DOMAINS.joinToString(", "),
                        "Preset: Affiliate Mix"
                    )
                },
                label = { Text("Affiliate Mix") }
            )
            FilterChip(
                selected = selectedPreset == "Tokopedia & TikTok (6)",
                onClick = {
                    selectedPreset = "Tokopedia & TikTok (6)"
                    val items = presetTokopediaTikTok()
                    onSelectPreset(
                        items,
                        AffiliatePlatform.ALL_DOMAINS.joinToString(", "),
                        "Preset: Tokopedia & TikTok (${items.size})"
                    )
                },
                label = { Text("Tokopedia & TikTok (6)") }
            )
            FilterChip(
                selected = selectedPreset == "Web Valid (3)",
                onClick = {
                    selectedPreset = "Web Valid (3)"
                    onSelectPreset(presetWebValid(), "", "Preset: Web Valid (3 URL)")
                },
                label = { Text("Web Valid (3)") }
            )
            FilterChip(
                selected = selectedPreset == "Hybrid Image",
                onClick = {
                    selectedPreset = "Hybrid Image"
                    onSelectPreset(presetHybridImage(), "", "Preset: Hybrid Image")
                },
                label = { Text("Hybrid Image") }
            )
            FilterChip(
                selected = selectedPreset == "Fallback 404",
                onClick = {
                    selectedPreset = "Fallback 404"
                    onSelectPreset(presetFallback404(), "", "Preset: Fallback 404 -> Valid")
                },
                label = { Text("Fallback 404") }
            )
            FilterChip(
                selected = selectedPreset == "Security Mix",
                onClick = {
                    selectedPreset = "Security Mix"
                    onSelectPreset(presetSecurityMix(), "", "Preset: Security Mix")
                },
                label = { Text("Security Mix") }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newUrlInput,
                onValueChange = { newUrlInput = it },
                label = { Text("Ad URL or shared text") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = {
                    val sharedItem = UrlAdItem.fromSharedText(newUrlInput)
                    val candidateUrl = sharedItem?.url ?: newUrlInput.trim()
                    if (candidateUrl.isNotEmpty()) {
                        val weightVal = metaWeight.toIntOrNull()?.coerceAtLeast(1) ?: 1
                        val detectedPlatform = AffiliatePlatform.detect(candidateUrl)
                        val isAffiliate = metaContentType == AdContentType.AFFILIATE_CARD ||
                            detectedPlatform != AffiliatePlatform.OTHER ||
                            metaPrice.isNotBlank() ||
                            metaSold.isNotBlank() ||
                            metaShop.isNotBlank()
                        val effectiveType = if (isAffiliate && metaContentType == AdContentType.AUTO) {
                            AdContentType.AFFILIATE_CARD
                        } else {
                            metaContentType
                        }
                        val affiliateMeta = if (isAffiliate) {
                            AffiliateMetadata(
                                platform = detectedPlatform,
                                price = metaPrice.trim().takeIf { it.isNotEmpty() },
                                soldCount = metaSold.trim().takeIf { it.isNotEmpty() },
                                shopName = metaShop.trim().takeIf { it.isNotEmpty() },
                                imageUrl = metaImageUrl.trim().takeIf { it.isNotEmpty() },
                                videoUrl = metaVideoUrl.trim().takeIf { it.isNotEmpty() }
                            )
                        } else {
                            null
                        }
                        val effectiveClick = metaClickUrl.trim().takeIf { it.isNotEmpty() }
                            ?: if (isAffiliate) candidateUrl else null
                        val item = UrlAdItem(
                            url = candidateUrl,
                            title = metaTitle.trim().takeIf { it.isNotEmpty() } ?: sharedItem?.title,
                            ctaText = metaCta.trim().takeIf { it.isNotEmpty() }
                                ?: if (isAffiliate) detectedPlatform.defaultCtaText else null,
                            clickUrl = effectiveClick,
                            weight = weightVal,
                            contentType = effectiveType,
                            clickBehavior = if (isAffiliate) ClickBehavior.EXTERNAL_BROWSER else null,
                            affiliate = affiliateMeta
                        )
                        onAddItem(item)
                        newUrlInput = ""
                        metaTitle = ""
                        metaCta = ""
                        metaClickUrl = ""
                        metaPrice = ""
                        metaSold = ""
                        metaShop = ""
                        metaImageUrl = ""
                        metaVideoUrl = ""
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("+ Add")
            }
        }

        TextButton(
            onClick = { showMetadataForm = !showMetadataForm },
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
        ) {
            Text(if (showMetadataForm) "Hide optional metadata" else "Add optional metadata (title, CTA, weight, type)")
        }

        if (showMetadataForm) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = metaTitle,
                    onValueChange = { metaTitle = it },
                    label = { Text("Title (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = metaCta,
                        onValueChange = { metaCta = it },
                        label = { Text("CTA Text") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = metaWeight,
                        onValueChange = { metaWeight = it.filter(Char::isDigit) },
                        label = { Text("Weight") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(92.dp)
                    )
                }
                OutlinedTextField(
                    value = metaClickUrl,
                    onValueChange = { metaClickUrl = it },
                    label = { Text("Click URL (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val types = listOf(
                        AdContentType.AUTO to "AUTO",
                        AdContentType.WEB_PAGE to "WEB",
                        AdContentType.IMAGE to "IMG",
                        AdContentType.AFFILIATE_CARD to "AFF"
                    )
                    types.forEachIndexed { idx, (type, label) ->
                        SegmentedButton(
                            selected = metaContentType == type,
                            onClick = { metaContentType = type },
                            shape = SegmentedButtonDefaults.itemShape(idx, types.size)
                        ) {
                            Text(label, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = metaPrice,
                        onValueChange = { metaPrice = it },
                        label = { Text("Price (21,8RB)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = metaSold,
                        onValueChange = { metaSold = it },
                        label = { Text("Sold (4RB+)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = metaShop,
                    onValueChange = { metaShop = it },
                    label = { Text("Shop Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = metaImageUrl,
                    onValueChange = { metaImageUrl = it },
                    label = { Text("Product Image URL (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = metaVideoUrl,
                    onValueChange = { metaVideoUrl = it },
                    label = { Text("Video URL: .mp4 or tiktok.com/@user/video/… (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(6.dp))

        sourceItems.forEachIndexed { idx, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.url,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val affiliateTag = item.affiliate?.let { meta ->
                        val pricePart = meta.price?.let(::formatPreviewPrice).orEmpty()
                        " • ${meta.platform.name}$pricePart"
                    }.orEmpty()
                    Text(
                        text = "id=${item.id} • w:${item.weight} • ${item.contentType}$affiliateTag" +
                            (item.ctaText?.let { " • CTA:$it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(onClick = { onRemoveItemAt(idx) }) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeliverySecurityConfigPanel(
    rotationStrategy: RotationStrategy,
    onRotationStrategyChange: (RotationStrategy) -> Unit,
    clickBehavior: ClickBehavior,
    onClickBehaviorChange: (ClickBehavior) -> Unit,
    closeDelayState: SliderState,
    cooldownInput: String,
    onCooldownInputChange: (String) -> Unit,
    maxImpressionsInput: String,
    onMaxImpressionsInputChange: (String) -> Unit,
    unlimitedImpressions: Boolean,
    onUnlimitedImpressionsChange: (Boolean) -> Unit,
    allowedDomainsInput: String,
    onAllowedDomainsInputChange: (String) -> Unit,
    allowHttp: Boolean,
    onAllowHttpChange: (Boolean) -> Unit,
    onApplyConfig: () -> Unit
) {
    ConsoleSectionPanel(title = "DELIVERY & SECURITY CONFIG") {
        Text(
            text = "Rotation Strategy",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            val strategies = RotationStrategy.entries
            strategies.forEachIndexed { idx, strat ->
                SegmentedButton(
                    selected = rotationStrategy == strat,
                    onClick = { onRotationStrategyChange(strat) },
                    shape = SegmentedButtonDefaults.itemShape(idx, strategies.size)
                ) {
                    Text(strat.name, fontSize = 11.sp, maxLines = 1)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Click Behavior",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            val behaviors = listOf(
                ClickBehavior.EXTERNAL_BROWSER to "External",
                ClickBehavior.IN_APP_WEBVIEW to "In-App",
                ClickBehavior.CALLBACK_ONLY to "Callback"
            )
            behaviors.forEachIndexed { idx, (behavior, label) ->
                SegmentedButton(
                    selected = clickBehavior == behavior,
                    onClick = { onClickBehaviorChange(behavior) },
                    shape = SegmentedButtonDefaults.itemShape(idx, behaviors.size)
                ) {
                    Text(label, fontSize = 11.sp, maxLines = 1)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Close Delay (Better Ads 0–5s)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${closeDelayState.value.roundToInt()}s",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            state = closeDelayState,
            onValueChange = { closeDelayState.value = it }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = cooldownInput,
                onValueChange = { onCooldownInputChange(it.filter(Char::isDigit)) },
                label = { Text("Cooldown (sec)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = maxImpressionsInput,
                onValueChange = { onMaxImpressionsInputChange(it.filter(Char::isDigit)) },
                label = { Text("Max / Session") },
                singleLine = true,
                enabled = !unlimitedImpressions,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Unlimited Session Impressions",
                style = MaterialTheme.typography.bodyMedium
            )
            Switch(
                checked = unlimitedImpressions,
                onCheckedChange = onUnlimitedImpressionsChange
            )
        }

        OutlinedTextField(
            value = allowedDomainsInput,
            onValueChange = onAllowedDomainsInputChange,
            label = { Text("Allowed Domains (comma-separated, empty = any HTTPS)") },
            placeholder = { Text("example.com, developer.android.com") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Allow Cleartext HTTP (Staging Only)",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Default OFF (strict HTTPS-only)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = allowHttp,
                onCheckedChange = onAllowHttpChange
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onApplyConfig,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text("Apply & Re-Initialize SDK")
        }
    }
}

@Composable
private fun ConsoleSectionPanel(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.6.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun StatusBadgePill(
    status: PlaygroundStatus,
    remainingCooldownSec: Int
) {
    val dark = isSystemInDarkTheme()
    val (bg, fg, label) = when (status) {
        PlaygroundStatus.IDLE -> Triple(
            if (dark) StatusIdleBgDark else StatusIdleBgLight,
            if (dark) StatusIdleFgDark else StatusIdleFgLight,
            "IDLE"
        )
        PlaygroundStatus.LOADING -> Triple(
            if (dark) StatusLoadingBgDark else StatusLoadingBgLight,
            if (dark) StatusLoadingFgDark else StatusLoadingFgLight,
            "LOADING"
        )
        PlaygroundStatus.READY -> Triple(
            if (dark) StatusReadyBgDark else StatusReadyBgLight,
            if (dark) StatusReadyFgDark else StatusReadyFgLight,
            "READY"
        )
        PlaygroundStatus.CAPPED -> Triple(
            if (dark) StatusCappedBgDark else StatusCappedBgLight,
            if (dark) StatusCappedFgDark else StatusCappedFgLight,
            if (remainingCooldownSec > 0) "CAPPED ${remainingCooldownSec}s" else "CAPPED"
        )
        PlaygroundStatus.ERROR -> Triple(
            if (dark) StatusErrorBgDark else StatusErrorBgLight,
            if (dark) StatusErrorFgDark else StatusErrorFgLight,
            "ERROR"
        )
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun LiveEventConsolePanel(
    logs: List<EventLogEntry>,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ConsoleSurface)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LIVE CALLBACK EVENT LOG (${logs.size})",
                color = ConsoleTextMuted,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            TextButton(
                onClick = onClear,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text(
                    text = "Clear",
                    color = ConsoleTagInfo,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
        HorizontalDivider(color = ConsoleBorder)
        Spacer(modifier = Modifier.height(8.dp))

        if (logs.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No callback events recorded yet.",
                    color = ConsoleTextMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(logs, key = { it.id }) { entry ->
                    val tagColor = when (entry.severity) {
                        LogSeverity.SUCCESS -> ConsoleTagSuccess
                        LogSeverity.INFO -> ConsoleTagInfo
                        LogSeverity.WARN -> ConsoleTagWarn
                        LogSeverity.ERROR -> ConsoleTagError
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "${entry.timestamp} ",
                            color = ConsoleTextMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                        Text(
                            text = "[${entry.tag}] ",
                            color = tagColor,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        Text(
                            text = entry.message,
                            color = ConsoleTextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

private fun Activity?.isUsableForAdDisplay(): Boolean =
    this != null && !isFinishing && !isDestroyed

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
private fun UrlAdsPlaygroundLightPreview() {
    KickStartTheme(darkTheme = false) {
        UrlAdsPlaygroundScreen()
    }
}

@Preview(name = "Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun UrlAdsPlaygroundDarkPreview() {
    KickStartTheme(darkTheme = true) {
        UrlAdsPlaygroundScreen()
    }
}
