package com.frogobox.urlads.internal.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.frogobox.urlads.R
import com.frogobox.urlads.internal.lifecycle.InterstitialSession
import com.frogobox.urlads.internal.lifecycle.MainThreadDispatcher
import com.frogobox.urlads.internal.lifecycle.UrlAdsRuntime
import com.frogobox.urlads.internal.security.ExternalLaunchResult
import com.frogobox.urlads.internal.security.ExternalUrlLauncher
import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.internal.security.UrlValidationResult
import com.frogobox.urlads.model.AdContentType
import com.frogobox.urlads.model.ClickBehavior
import com.frogobox.urlads.model.UrlAdError
import com.frogobox.urlads.model.UrlAdErrorCode
import kotlin.math.min

/**
 * Isolated full-screen interstitial host Activity.
 * Declared `android:exported="false"` with zero intent-filters and pure Android View UI.
 */
internal class UrlInterstitialActivity : ComponentActivity() {

    private var session: InterstitialSession? = null
    private var webViewController: HardenedWebViewController? = null
    private var affiliateCardView: AffiliateCardView? = null
    private var countdownController: CountdownController? = null

    private lateinit var outerRoot: FrameLayout
    private lateinit var stageContainer: FrameLayout
    private lateinit var webViewHost: FrameLayout
    private lateinit var topProgressBar: ProgressBar
    private lateinit var topScrimView: View
    private lateinit var topChromeBar: FrameLayout
    private lateinit var countdownCloseView: CountdownCloseView
    private lateinit var loadingOverlay: LinearLayout
    private lateinit var errorOverlay: LinearLayout
    private var ctaDock: LinearLayout? = null

    private var lastSystemInsets: Insets = Insets.NONE
    private var hasRenderedContent: Boolean = false
    private var hasTriggeredError: Boolean = false
    private var countdownStarted: Boolean = false

    private val mainHandler = Handler(Looper.getMainLooper())
    private val loadingEscapeHatchRunnable = Runnable {
        if (!hasRenderedContent && !isFinishing) {
            countdownController?.unlockImmediately()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        val token = intent?.getStringExtra(EXTRA_SESSION_TOKEN)
        val activeSession = token?.let { UrlAdsRuntime.sessionRegistry.markAttached(it) }
        if (activeSession == null) {
            // Safe recovery after process death or invalid/missing session token
            finish()
            return
        }
        session = activeSession

        buildViewHierarchy(activeSession)
        setContentView(outerRoot)
        applyAdaptiveFraming()
        setupInsetsListener()
        setupBackNavigation()
        setupCountdown(activeSession, savedInstanceState)

        // Dispatch onAdShowed exactly once as the interstitial surface becomes active
        dispatchShowedOnce(activeSession)

        if (activeSession.resolvedContentType == AdContentType.AFFILIATE_CARD) {
            setupAffiliateCard(activeSession)
        } else {
            setupWebView(activeSession)
            // Anti-trap escape hatch: if loading stalls beyond 3s, unlock Close so user is never trapped
            if (countdownController?.isUnlocked != true) {
                mainHandler.postDelayed(loadingEscapeHatchRunnable, LOADING_ESCAPE_HATCH_MILLIS)
            }
            webViewController?.loadContent(activeSession.resolvedUrl, activeSession.resolvedContentType)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        countdownController?.let { controller ->
            outState.putLong(STATE_COUNTDOWN_REMAINING_MS, controller.remainingMillisSnapshot)
            outState.putLong(STATE_COUNTDOWN_TOTAL_MS, controller.totalMillisSnapshot)
            outState.putBoolean(STATE_COUNTDOWN_STARTED, controller.isStarted)
            outState.putBoolean(STATE_COUNTDOWN_UNLOCKED, controller.isUnlocked)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Reject unknown/spoofed tokens cleanly; never overwrite or hijack an active valid session
        val token = intent.getStringExtra(EXTRA_SESSION_TOKEN)
        val activeSession = session
        if (activeSession != null) {
            if (token == activeSession.token) {
                setIntent(intent)
            }
            return
        }
        if (token.isNullOrBlank() || UrlAdsRuntime.sessionRegistry.get(token) == null) {
            finish()
        } else {
            setIntent(intent)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyAdaptiveFraming()
        applyCurrentInsets()
    }

    override fun onResume() {
        super.onResume()
        webViewController?.onResume()
        affiliateCardView?.onHostResume()
        countdownController?.resume()
    }

    override fun onPause() {
        countdownController?.pause()
        webViewController?.onPause()
        affiliateCardView?.onHostPause()
        super.onPause()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(loadingEscapeHatchRunnable)
        countdownController?.stop()
        countdownController = null
        affiliateCardView?.release()
        affiliateCardView = null
        webViewController?.teardown()
        webViewController = null

        if (isFinishing || !isChangingConfigurations) {
            val activeSession = session
            session = null
            if (activeSession != null) {
                UrlAdsRuntime.sessionRegistry.remove(activeSession.token)
                UrlAdsRuntime.sessionRegistry.releaseDisplay()
                dispatchDismissedOnce(activeSession)
            }
        }
        super.onDestroy()
    }

    private fun buildViewHierarchy(activeSession: InterstitialSession) {
        val backdropColor = ContextCompat.getColor(this, R.color.urlads_backdrop_canvas)

        outerRoot = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(backdropColor)
        }

        stageContainer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
            setBackgroundColor(backdropColor)
        }

        // Z=1: Full-bleed WebView host
        webViewHost = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(backdropColor)
        }
        stageContainer.addView(webViewHost)

        // Z=2a: Loading overlay
        loadingOverlay = buildLoadingOverlay()
        stageContainer.addView(loadingOverlay)

        // Z=2b: Error state overlay (initially GONE)
        errorOverlay = buildErrorOverlay()
        errorOverlay.visibility = View.GONE
        stageContainer.addView(errorOverlay)

        // Z=3: Non-interactive protective top gradient scrim
        topScrimView = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dpToPx(72f),
                Gravity.TOP
            )
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_scrim_top_start),
                    ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_scrim_top_mid),
                    ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_scrim_transparent)
                )
            )
            isClickable = false
            isFocusable = false
        }
        stageContainer.addView(topScrimView)

        // Thin 2dp top loading progress bar
        topProgressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dpToPx(2.5f),
                Gravity.TOP
            )
            max = 100
            progress = 15
            progressTintList = ColorStateList.valueOf(
                ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_on_dark_primary)
            )
            progressBackgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
        }
        stageContainer.addView(topProgressBar)

        // Z=4: Optional Bottom CTA Dock (hidden for native affiliate cards which include a primary CTA)
        val ctaText = activeSession.adItem.ctaText?.takeIf { it.isNotBlank() }
        if (ctaText != null && activeSession.resolvedContentType != AdContentType.AFFILIATE_CARD) {
            val dock = buildBottomCtaDock(activeSession, ctaText)
            ctaDock = dock
            stageContainer.addView(dock)
        }

        // Z=5: Top Chrome Bar ("Ad" badge top-start + Countdown/Close 48x48dp top-end)
        topChromeBar = buildTopChromeBar(activeSession)
        stageContainer.addView(topChromeBar)

        outerRoot.addView(stageContainer)
    }

    private fun buildTopChromeBar(activeSession: InterstitialSession): FrameLayout {
        val bar = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        }

        // Top-Start: Ad badge + optional host/title pill
        val startGroup = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.START or Gravity.CENTER_VERTICAL
            )
        }

        val adBadge = TextView(this).apply {
            text = getString(R.string.urlads_badge_label)
            contentDescription = getString(R.string.urlads_cd_ad_badge)
            setTextColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_on_dark_primary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.04f
            gravity = Gravity.CENTER
            minHeight = dpToPx(24f)
            setPadding(dpToPx(8f), dpToPx(3f), dpToPx(8f), dpToPx(3f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(6f).toFloat()
                setColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_pill_surface))
                setStroke(
                    dpToPx(1f),
                    ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_pill_border)
                )
            }
        }
        startGroup.addView(adBadge)

        val metaLabel = activeSession.adItem.title?.takeIf { it.isNotBlank() }
            ?: UrlSanitizer.extractHost(activeSession.resolvedUrl)
        if (!metaLabel.isNullOrBlank()) {
            val hostPill = TextView(this).apply {
                text = metaLabel
                setTextColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_on_dark_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                maxWidth = dpToPx(176f)
                minHeight = dpToPx(24f)
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dpToPx(8f), dpToPx(3f), dpToPx(8f), dpToPx(3f))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpToPx(6f).toFloat()
                    setColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_pill_surface))
                    setStroke(
                        dpToPx(1f),
                        ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_pill_border)
                    )
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = dpToPx(6f)
                }
            }
            startGroup.addView(hostPill)
        }
        bar.addView(startGroup)

        // Top-End: 48dp x 48dp Countdown -> Close (X) button (0dp layout shift)
        countdownCloseView = CountdownCloseView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                dpToPx(48f),
                dpToPx(48f),
                Gravity.END or Gravity.CENTER_VERTICAL
            )
            setOnClickListener {
                if (countdownController?.isLocked == false) {
                    dismissInterstitial()
                }
            }
        }
        bar.addView(countdownCloseView)

        return bar
    }

    private fun buildBottomCtaDock(
        activeSession: InterstitialSession,
        ctaText: String
    ): LinearLayout {
        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            setPadding(dpToPx(14f), dpToPx(10f), dpToPx(12f), dpToPx(10f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(16f).toFloat()
                setColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_cta_dock_surface))
                setStroke(
                    dpToPx(1f),
                    ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_cta_dock_border)
                )
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            )
        }

        val textColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                marginEnd = dpToPx(12f)
            }
        }

        val titleText = activeSession.adItem.title?.takeIf { it.isNotBlank() }
        val destinationUrl = activeSession.adItem.clickUrl ?: activeSession.resolvedUrl
        val destinationHost = UrlSanitizer.extractHost(destinationUrl).orEmpty()

        if (titleText != null) {
            val titleView = TextView(this).apply {
                text = titleText
                setTextColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_on_dark_primary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            textColumn.addView(titleView)
        }

        if (destinationHost.isNotEmpty()) {
            val domainView = TextView(this).apply {
                text = destinationHost
                setTextColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_on_dark_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            textColumn.addView(domainView)
        }
        dock.addView(textColumn)

        val ctaButtonShape = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(999f).toFloat()
            setColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_cta_button_bg))
        }
        val ctaButton = TextView(this).apply {
            text = ctaText
            setTextColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_cta_button_text))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            minHeight = dpToPx(48f)
            minWidth = dpToPx(88f)
            setPadding(dpToPx(18f), dpToPx(10f), dpToPx(18f), dpToPx(10f))
            filterTouchesWhenObscured = true
            isClickable = true
            isFocusable = true
            background = RippleDrawable(
                ColorStateList.valueOf(
                    ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_cta_button_bg_pressed)
                ),
                ctaButtonShape,
                null
            )
            setOnClickListener {
                handleCtaClick(activeSession, destinationUrl)
            }
        }
        dock.addView(ctaButton)

        return dock
    }

    private fun buildLoadingOverlay(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setBackgroundColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_backdrop_canvas))
        layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )

        val spinner = ProgressBar(this@UrlInterstitialActivity).apply {
            isIndeterminate = true
            indeterminateTintList = ColorStateList.valueOf(
                ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_on_dark_primary)
            )
        }
        addView(spinner)

        val label = TextView(this@UrlInterstitialActivity).apply {
            text = getString(R.string.urlads_loading_message)
            setTextColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_on_dark_secondary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(12f)
            }
        }
        addView(label)
    }

    private fun buildErrorOverlay(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        setPadding(dpToPx(24f), dpToPx(24f), dpToPx(24f), dpToPx(24f))
        setBackgroundColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_backdrop_canvas))
        layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )

        val card = LinearLayout(this@UrlInterstitialActivity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dpToPx(24f), dpToPx(24f), dpToPx(24f), dpToPx(24f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(16f).toFloat()
                setColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_error_surface))
                setStroke(
                    dpToPx(1f),
                    ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_pill_border)
                )
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                val maxSide = dpToPx(24f)
                marginStart = maxSide
                marginEnd = maxSide
            }
        }

        val title = TextView(this@UrlInterstitialActivity).apply {
            text = getString(R.string.urlads_error_title)
            setTextColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_on_dark_primary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        card.addView(title)

        val subtitle = TextView(this@UrlInterstitialActivity).apply {
            text = getString(R.string.urlads_error_subtitle)
            setTextColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_on_dark_secondary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(8f)
            }
        }
        card.addView(subtitle)

        val closeButton = TextView(this@UrlInterstitialActivity).apply {
            text = getString(R.string.urlads_action_close)
            setTextColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_cta_button_text))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
            minHeight = dpToPx(48f)
            minWidth = dpToPx(120f)
            setPadding(dpToPx(24f), dpToPx(10f), dpToPx(24f), dpToPx(10f))
            filterTouchesWhenObscured = true
            isClickable = true
            isFocusable = true
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(999f).toFloat()
                setColor(ContextCompat.getColor(this@UrlInterstitialActivity, R.color.urlads_cta_button_bg))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(20f)
            }
            setOnClickListener { dismissInterstitial() }
        }
        card.addView(closeButton)
        addView(card)
    }

    private fun setupInsetsListener() {
        ViewCompat.setOnApplyWindowInsetsListener(outerRoot) { _, windowInsets ->
            val types = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            lastSystemInsets = windowInsets.getInsets(types)
            applyCurrentInsets()
            windowInsets
        }
        ViewCompat.requestApplyInsets(outerRoot)
    }

    private fun isTabletFramedMode(): Boolean {
        val config = resources.configuration
        return config.screenWidthDp >= 600 && config.screenHeightDp >= 600
    }

    private fun isLandscapeCompact(): Boolean {
        val config = resources.configuration
        return config.screenWidthDp > config.screenHeightDp && config.screenHeightDp < 480
    }

    private fun applyAdaptiveFraming() {
        val tabletFramed = isTabletFramedMode()
        val stageParams = stageContainer.layoutParams as FrameLayout.LayoutParams

        if (tabletFramed) {
            outerRoot.setBackgroundColor(ContextCompat.getColor(this, R.color.urlads_tablet_dim_scrim))
            val maxW = dpToPx(600f)
            val maxH = min(dpToPx(840f), (resources.displayMetrics.heightPixels * 0.88f).toInt())
            stageParams.width = maxW
            stageParams.height = maxH
            stageParams.gravity = Gravity.CENTER
            val cornerRadiusPx = dpToPx(20f).toFloat()
            stageContainer.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, cornerRadiusPx)
                }
            }
            stageContainer.clipToOutline = true
        } else {
            outerRoot.setBackgroundColor(ContextCompat.getColor(this, R.color.urlads_backdrop_canvas))
            stageParams.width = FrameLayout.LayoutParams.MATCH_PARENT
            stageParams.height = FrameLayout.LayoutParams.MATCH_PARENT
            stageParams.gravity = Gravity.CENTER
            stageContainer.outlineProvider = ViewOutlineProvider.BACKGROUND
            stageContainer.clipToOutline = false
        }
        stageContainer.layoutParams = stageParams

        ctaDock?.let { dock ->
            val dockParams = dock.layoutParams as FrameLayout.LayoutParams
            if (isLandscapeCompact()) {
                dockParams.width = dpToPx(360f)
                dockParams.gravity = Gravity.BOTTOM or Gravity.END
            } else {
                dockParams.width = FrameLayout.LayoutParams.MATCH_PARENT
                dockParams.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            }
            dock.layoutParams = dockParams
        }
    }

    private fun applyCurrentInsets() {
        val tabletFramed = isTabletFramedMode()
        val landscapeCompact = isLandscapeCompact()

        val insetTop = if (tabletFramed) 0 else lastSystemInsets.top
        val insetBottom = if (tabletFramed) 0 else lastSystemInsets.bottom
        val insetLeft = if (tabletFramed) 0 else lastSystemInsets.left
        val insetRight = if (tabletFramed) 0 else lastSystemInsets.right

        val baseMargin = dpToPx(if (landscapeCompact) 8f else 12f)
        val topChromeParams = topChromeBar.layoutParams as FrameLayout.LayoutParams
        topChromeParams.topMargin = insetTop + baseMargin
        topChromeParams.leftMargin = insetLeft + baseMargin
        topChromeParams.rightMargin = insetRight + baseMargin
        topChromeBar.layoutParams = topChromeParams

        val scrimParams = topScrimView.layoutParams as FrameLayout.LayoutParams
        scrimParams.height = insetTop + dpToPx(if (landscapeCompact) 56f else 72f)
        topScrimView.layoutParams = scrimParams

        ctaDock?.let { dock ->
            val dockParams = dock.layoutParams as FrameLayout.LayoutParams
            dockParams.bottomMargin = insetBottom + baseMargin
            dockParams.leftMargin = insetLeft + baseMargin
            dockParams.rightMargin = insetRight + baseMargin
            dock.layoutParams = dockParams
        }

        affiliateCardView?.applyInsets(
            topPx = insetTop,
            bottomPx = insetBottom,
            leftPx = insetLeft,
            rightPx = insetRight,
            landscapeCompact = landscapeCompact
        )
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val controller = countdownController
                    if (controller != null && controller.isLocked) {
                        countdownCloseView.playLockedFeedback()
                        return
                    }
                    dismissInterstitial()
                }
            }
        )
    }

    private fun setupCountdown(activeSession: InterstitialSession, savedInstanceState: Bundle?) {
        val delaySeconds = activeSession.configSnapshot.resolveCloseDelaySeconds(activeSession.adItem)
        countdownCloseView.updateCountdown(delaySeconds * 1_000L, delaySeconds * 1_000L)

        val controller = CountdownController(
            onTick = { remainingMs, totalMs ->
                countdownCloseView.updateCountdown(remainingMs, totalMs)
            },
            onUnlocked = {
                countdownCloseView.updateCountdown(0L, 0L)
            }
        )
        countdownController = controller

        if (savedInstanceState != null && savedInstanceState.containsKey(STATE_COUNTDOWN_STARTED)) {
            val savedStarted = savedInstanceState.getBoolean(STATE_COUNTDOWN_STARTED, false)
            val savedUnlocked = savedInstanceState.getBoolean(STATE_COUNTDOWN_UNLOCKED, false)
            val savedTotal = savedInstanceState.getLong(STATE_COUNTDOWN_TOTAL_MS, delaySeconds * 1_000L)
            val savedRemaining = savedInstanceState.getLong(STATE_COUNTDOWN_REMAINING_MS, savedTotal)
            countdownStarted = savedStarted
            controller.restoreState(
                savedRemainingMillis = savedRemaining,
                savedTotalMillis = savedTotal,
                wasStarted = savedStarted,
                wasUnlocked = savedUnlocked
            )
        } else if (delaySeconds == 0) {
            controller.unlockImmediately()
        }
    }

    private fun setupAffiliateCard(activeSession: InterstitialSession) {
        val cardView = AffiliateCardView(this).apply {
            bind(
                adItem = activeSession.adItem,
                config = activeSession.configSnapshot,
                resolvedUrl = activeSession.resolvedUrl,
                onCtaClicked = { targetUrl ->
                    handleAffiliateCardClick(activeSession, targetUrl)
                }
            )
        }
        affiliateCardView = cardView
        webViewHost.addView(
            cardView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        applyCurrentInsets()

        hasRenderedContent = true
        mainHandler.removeCallbacks(loadingEscapeHatchRunnable)
        loadingOverlay.visibility = View.GONE
        topProgressBar.visibility = View.GONE
        startCountdownIfNeeded(activeSession)
    }

    private fun handleAffiliateCardClick(activeSession: InterstitialSession, rawTargetUrl: String) {
        val targetUrl = validateAndDispatchClick(
            activeSession = activeSession,
            rawTargetUrl = rawTargetUrl,
            blockedMessagePrefix = "Blocked unsafe affiliate click URL"
        ) ?: return

        val behavior = activeSession.adItem.clickBehavior ?: if (
            activeSession.configSnapshot.clickBehavior == ClickBehavior.CALLBACK_ONLY
        ) {
            ClickBehavior.CALLBACK_ONLY
        } else {
            ClickBehavior.EXTERNAL_BROWSER
        }
        when (behavior) {
            ClickBehavior.EXTERNAL_BROWSER -> {
                launchExternalBrowser(activeSession, targetUrl)
            }

            ClickBehavior.IN_APP_WEBVIEW -> {
                // Switch seamlessly to WebView only when caller explicitly forced IN_APP_WEBVIEW on the item
                if (webViewController == null) {
                    affiliateCardView?.release()
                    affiliateCardView = null
                    webViewHost.removeAllViews()
                    hasRenderedContent = false
                    loadingOverlay.visibility = View.VISIBLE
                    topProgressBar.progress = 15
                    topProgressBar.visibility = View.VISIBLE
                    if (countdownController?.isUnlocked != true) {
                        mainHandler.removeCallbacks(loadingEscapeHatchRunnable)
                        mainHandler.postDelayed(loadingEscapeHatchRunnable, LOADING_ESCAPE_HATCH_MILLIS)
                    }
                    setupWebView(activeSession)
                    webViewController?.loadContent(targetUrl, AdContentType.WEB_PAGE)
                } else {
                    webViewController?.navigateInWebView(targetUrl)
                }
            }

            ClickBehavior.CALLBACK_ONLY -> Unit
        }
    }

    private fun setupWebView(activeSession: InterstitialSession) {
        val controller = try {
            HardenedWebViewController(
                context = this,
                adItem = activeSession.adItem,
                config = activeSession.configSnapshot,
                onProgressChanged = { progress ->
                    topProgressBar.progress = progress
                    topProgressBar.visibility = if (progress >= 100) View.GONE else View.VISIBLE
                },
                onPageReady = {
                    hasRenderedContent = true
                    mainHandler.removeCallbacks(loadingEscapeHatchRunnable)
                    loadingOverlay.visibility = View.GONE
                    topProgressBar.visibility = View.GONE
                    startCountdownIfNeeded(activeSession)
                },
                onUserClick = { targetUrl ->
                    MainThreadDispatcher.post {
                        activeSession.showCallback?.onAdClicked(activeSession.adItem, targetUrl)
                    }
                },
                onOpenExternal = { targetUrl ->
                    launchExternalBrowser(activeSession, targetUrl)
                },
                onRenderError = { reason ->
                    val code = if (reason.contains("timed out", ignoreCase = true)) {
                        UrlAdErrorCode.LOAD_TIMEOUT
                    } else {
                        UrlAdErrorCode.WEB_RENDER_ERROR
                    }
                    showFatalErrorState(activeSession, UrlAdError(code = code, message = reason))
                },
                onRenderProcessCrashed = {
                    handleRendererCrash(activeSession)
                }
            )
        } catch (e: RuntimeException) {
            showFatalErrorState(
                activeSession,
                UrlAdError(
                    code = UrlAdErrorCode.WEB_RENDER_ERROR,
                    message = "WebView unavailable: ${e.message.orEmpty()}",
                    cause = e
                )
            )
            return
        }

        webViewController = controller
        controller.view?.let { webView ->
            webViewHost.addView(
                webView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }
    }

    private fun startCountdownIfNeeded(activeSession: InterstitialSession) {
        val controller = countdownController ?: return
        if (countdownStarted || hasTriggeredError || controller.isUnlocked || controller.isStarted) return
        countdownStarted = true
        val delaySeconds = activeSession.configSnapshot.resolveCloseDelaySeconds(activeSession.adItem)
        controller.start(delaySeconds)
    }

    private fun handleCtaClick(activeSession: InterstitialSession, rawTargetUrl: String) {
        val targetUrl = validateAndDispatchClick(
            activeSession = activeSession,
            rawTargetUrl = rawTargetUrl,
            blockedMessagePrefix = "Blocked unsafe CTA click URL"
        ) ?: return

        when (activeSession.configSnapshot.resolveClickBehavior(activeSession.adItem)) {
            ClickBehavior.EXTERNAL_BROWSER -> {
                launchExternalBrowser(activeSession, targetUrl)
            }

            ClickBehavior.IN_APP_WEBVIEW -> {
                webViewController?.navigateInWebView(targetUrl)
            }

            ClickBehavior.CALLBACK_ONLY -> Unit
        }
    }

    private fun validateAndDispatchClick(
        activeSession: InterstitialSession,
        rawTargetUrl: String,
        blockedMessagePrefix: String
    ): String? {
        val validation = ExternalUrlLauncher.validateLaunchTarget(rawTargetUrl, activeSession.configSnapshot)
        if (validation !is UrlValidationResult.Valid) {
            val reason = (validation as UrlValidationResult.Invalid).reason
            MainThreadDispatcher.post {
                activeSession.showCallback?.onAdError(
                    activeSession.adItem,
                    UrlAdError(
                        code = UrlAdErrorCode.WEB_RENDER_ERROR,
                        message = "$blockedMessagePrefix: $reason"
                    )
                )
            }
            return null
        }

        val targetUrl = validation.normalizedUrl
        MainThreadDispatcher.post {
            activeSession.showCallback?.onAdClicked(activeSession.adItem, targetUrl)
        }
        return targetUrl
    }

    private fun launchExternalBrowser(activeSession: InterstitialSession, targetUrl: String) {
        val result = ExternalUrlLauncher.launch(this, targetUrl, activeSession.configSnapshot)
        if (result is ExternalLaunchResult.Failed) {
            MainThreadDispatcher.post {
                activeSession.showCallback?.onAdError(activeSession.adItem, result.error)
            }
        }
    }

    private fun showFatalErrorState(activeSession: InterstitialSession, error: UrlAdError) {
        if (hasTriggeredError) return
        hasTriggeredError = true
        mainHandler.removeCallbacks(loadingEscapeHatchRunnable)

        loadingOverlay.visibility = View.GONE
        topProgressBar.visibility = View.GONE
        errorOverlay.visibility = View.VISIBLE

        // Play Store Better Ads mandate: error pages MUST enable Close immediately (0s)
        countdownController?.unlockImmediately()

        MainThreadDispatcher.post {
            activeSession.showCallback?.onAdError(activeSession.adItem, error)
        }
    }

    private fun handleRendererCrash(activeSession: InterstitialSession) {
        webViewController?.teardown()
        webViewController = null
        showFatalErrorState(
            activeSession,
            UrlAdError(
                code = UrlAdErrorCode.WEB_RENDER_ERROR,
                message = "WebView renderer process terminated unexpectedly"
            )
        )
    }

    private fun dismissInterstitial() {
        if (!isFinishing) {
            finish()
        }
    }

    private fun dispatchShowedOnce(activeSession: InterstitialSession) {
        if (activeSession.tryMarkImpressionDispatched()) {
            activeSession.onShowedInternal()
            MainThreadDispatcher.post {
                activeSession.showCallback?.onAdShowed(activeSession.adItem)
            }
        }
    }

    private fun dispatchDismissedOnce(activeSession: InterstitialSession) {
        if (activeSession.tryMarkDismissedDispatched()) {
            if (activeSession.impressionDispatched.get()) {
                activeSession.onDismissedInternal()
            }
            MainThreadDispatcher.post {
                activeSession.showCallback?.onAdDismissed(activeSession.adItem)
            }
        }
    }

    private fun dpToPx(dp: Float): Int = AffiliateUiPrimitives.dpToPx(this, dp)

    companion object {
        const val EXTRA_SESSION_TOKEN: String = "com.frogobox.urlads.EXTRA_SESSION_TOKEN"
        private const val LOADING_ESCAPE_HATCH_MILLIS: Long = 3_000L
        private const val STATE_COUNTDOWN_REMAINING_MS: String = "urlads_countdown_remaining_ms"
        private const val STATE_COUNTDOWN_TOTAL_MS: String = "urlads_countdown_total_ms"
        private const val STATE_COUNTDOWN_STARTED: String = "urlads_countdown_started"
        private const val STATE_COUNTDOWN_UNLOCKED: String = "urlads_countdown_unlocked"
    }
}
