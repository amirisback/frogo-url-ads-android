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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.graphics.Color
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
import com.frogobox.urlads.api.UrlAdsSdk
import com.frogobox.urlads.api.UrlInterstitialAd
import com.frogobox.urlads.api.UrlInterstitialLoadCallback
import com.frogobox.urlads.api.UrlInterstitialShowCallback
import com.frogobox.urlads.model.AdContentType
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

private enum class PlaygroundStatus {
    IDLE,
    LOADING,
    READY,
    CAPPED,
    ERROR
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

private fun presetWebValid(): List<UrlAdItem> = listOf(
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

private fun presetHybridImage(): List<UrlAdItem> = listOf(
    UrlAdItem(
        id = "img-kotlin",
        url = "https://developer.android.com/static/images/brand/Android_Robot.png",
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

private fun presetFallback404(): List<UrlAdItem> = listOf(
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

private fun presetSecurityMix(): List<UrlAdItem> = listOf(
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

    // Add URL form state
    var newUrlInput by remember { mutableStateOf("") }
    var showMetadataForm by remember { mutableStateOf(false) }
    var metaTitle by remember { mutableStateOf("") }
    var metaCta by remember { mutableStateOf("") }
    var metaClickUrl by remember { mutableStateOf("") }
    var metaWeight by remember { mutableStateOf("1") }
    var metaContentType by remember { mutableStateOf(AdContentType.AUTO) }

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
        isReady = interstitialAd.isReady
        if (!isReady && status != PlaygroundStatus.LOADING) {
            status = PlaygroundStatus.IDLE
        }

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
                if (remMs > 0L && status == PlaygroundStatus.IDLE) {
                    status = PlaygroundStatus.CAPPED
                } else if (remMs == 0L && status == PlaygroundStatus.CAPPED && !isReady) {
                    status = PlaygroundStatus.IDLE
                }
            }
        }
    }

    fun triggerLoad() {
        status = PlaygroundStatus.LOADING
        isReady = false
        loadedItem = null
        loadStartedAtMs = SystemClock.elapsedRealtime()
        appendLog(
            tag = "LOAD_REQ",
            message = "strategy=$rotationStrategy, activePool=$activeSanitizedCount",
            severity = LogSeverity.INFO
        )

        interstitialAd.load(object : UrlInterstitialLoadCallback {
            override fun onAdLoaded(adItem: UrlAdItem) {
                val elapsed = SystemClock.elapsedRealtime() - loadStartedAtMs
                isReady = interstitialAd.isReady
                loadedItem = adItem
                status = PlaygroundStatus.READY
                appendLog(
                    tag = "LOADED",
                    message = "id=${adItem.id} (${elapsed}ms) -> ${adItem.url}",
                    severity = LogSeverity.SUCCESS
                )
            }

            override fun onAdFailedToLoad(error: UrlAdError) {
                isReady = false
                loadedItem = null
                status = if (error.code == UrlAdErrorCode.FREQUENCY_CAPPED) {
                    PlaygroundStatus.CAPPED
                } else {
                    PlaygroundStatus.ERROR
                }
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

    fun triggerShow() {
        val hostActivity = activity
        if (hostActivity == null) {
            appendLog("ERROR", "No active Activity available", LogSeverity.ERROR)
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
                status = if (remMs > 0L) PlaygroundStatus.CAPPED else PlaygroundStatus.IDLE
                appendLog("DISMISSED", "id=${adItem.id}", LogSeverity.INFO)
            }

            override fun onAdError(adItem: UrlAdItem?, error: UrlAdError) {
                isReady = interstitialAd.isReady
                status = if (error.code == UrlAdErrorCode.FREQUENCY_CAPPED) {
                    PlaygroundStatus.CAPPED
                } else {
                    PlaygroundStatus.ERROR
                }
                appendLog(
                    tag = "SHOW_ERR",
                    message = "id=${adItem?.id ?: "-"} ${error.code}: ${error.message}",
                    severity = LogSeverity.ERROR
                )
            }
        })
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
        ) {
            val isWideLayout = maxWidth >= 840.dp

            val controlsContent: @Composable (Modifier) -> Unit = { mod ->
                Column(
                    modifier = mod
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Action Deck
                    ConsoleSectionPanel(title = "INTERSTITIAL CONTROLS") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { triggerLoad() },
                                enabled = status != PlaygroundStatus.LOADING,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                if (status == PlaygroundStatus.LOADING) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Loading…")
                                } else {
                                    Text("Load Ad")
                                }
                            }

                            Button(
                                onClick = { triggerShow() },
                                enabled = isReady,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Show Ad")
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
                            TextButton(
                                onClick = {
                                    UrlAdsSdk.resetSessionFrequencyCap()
                                    impressionsCount = 0
                                    remainingCooldownSec = 0
                                    if (status == PlaygroundStatus.CAPPED) {
                                        status = PlaygroundStatus.IDLE
                                    }
                                    appendLog("CAP_RESET", "Session impressions & cooldown cleared", LogSeverity.INFO)
                                }
                            ) {
                                Text("Reset Cap")
                            }
                        }
                    }

                    // URL Source Pool & QA Presets
                    ConsoleSectionPanel(title = "URL SOURCE POOL (${sourceItems.size})") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    sourceItems.clear()
                                    sourceItems.addAll(presetWebValid())
                                    applyConfiguration("Preset: Web Valid (3 URL)")
                                },
                                label = { Text("Web Valid (3)") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = {
                                    sourceItems.clear()
                                    sourceItems.addAll(presetHybridImage())
                                    applyConfiguration("Preset: Hybrid Image")
                                },
                                label = { Text("Hybrid Image") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = {
                                    sourceItems.clear()
                                    sourceItems.addAll(presetFallback404())
                                    applyConfiguration("Preset: Fallback 404 -> Valid")
                                },
                                label = { Text("Fallback 404") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = {
                                    sourceItems.clear()
                                    sourceItems.addAll(presetSecurityMix())
                                    applyConfiguration("Preset: Security Mix")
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
                                label = { Text("Ad URL (https://...)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = {
                                    val candidateUrl = newUrlInput.trim()
                                    if (candidateUrl.isNotEmpty()) {
                                        val weightVal = metaWeight.toIntOrNull()?.coerceAtLeast(1) ?: 1
                                        val item = UrlAdItem(
                                            url = candidateUrl,
                                            title = metaTitle.trim().takeIf { it.isNotEmpty() },
                                            ctaText = metaCta.trim().takeIf { it.isNotEmpty() },
                                            clickUrl = metaClickUrl.trim().takeIf { it.isNotEmpty() },
                                            weight = weightVal,
                                            contentType = metaContentType
                                        )
                                        sourceItems.add(item)
                                        newUrlInput = ""
                                        metaTitle = ""
                                        metaCta = ""
                                        metaClickUrl = ""
                                        applyConfiguration("Added URL item")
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
                                    val types = listOf(AdContentType.AUTO, AdContentType.WEB_PAGE, AdContentType.IMAGE)
                                    types.forEachIndexed { idx, type ->
                                        SegmentedButton(
                                            selected = metaContentType == type,
                                            onClick = { metaContentType = type },
                                            shape = SegmentedButtonDefaults.itemShape(idx, types.size)
                                        ) {
                                            Text(type.name, fontSize = 11.sp)
                                        }
                                    }
                                }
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
                                    Text(
                                        text = "id=${item.id} • w:${item.weight} • ${item.contentType}" +
                                            (item.ctaText?.let { " • CTA:$it" } ?: ""),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        if (idx in sourceItems.indices) {
                                            sourceItems.removeAt(idx)
                                            applyConfiguration("Removed URL item")
                                        }
                                    }
                                ) {
                                    Text("Remove", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    // Delivery & Security Policy Config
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
                                    onClick = { rotationStrategy = strat },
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
                                    onClick = { clickBehavior = behavior },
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
                                onValueChange = { cooldownInput = it.filter(Char::isDigit) },
                                label = { Text("Cooldown (sec)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = maxImpressionsInput,
                                onValueChange = { maxImpressionsInput = it.filter(Char::isDigit) },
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
                                onCheckedChange = { unlimitedImpressions = it }
                            )
                        }

                        OutlinedTextField(
                            value = allowedDomainsInput,
                            onValueChange = { allowedDomainsInput = it },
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
                                onCheckedChange = { allowHttp = it }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = { applyConfiguration("Applied updated config") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Apply & Re-Initialize SDK")
                        }
                    }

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
