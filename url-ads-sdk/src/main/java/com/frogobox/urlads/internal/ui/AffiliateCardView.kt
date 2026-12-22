package com.frogobox.urlads.internal.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.media.MediaPlayer
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.VideoView
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale
import androidx.core.net.toUri
import com.frogobox.urlads.R
import com.frogobox.urlads.internal.engine.OpenGraphMetadataFetcher
import com.frogobox.urlads.internal.lifecycle.MainThreadDispatcher
import com.frogobox.urlads.internal.lifecycle.UrlAdsRuntime
import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.internal.security.UrlValidationResult
import com.frogobox.urlads.model.AffiliatePlatform
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pure Android View rendering a full-screen, edge-to-edge native promo surface for
 * Shopee Affiliate, TikTok Shop Affiliate, and Google Play Store links inside
 * [UrlInterstitialActivity].
 *
 * Product photos/videos fill the entire viewport (`MATCH_PARENT x MATCH_PARENT`, `CENTER_CROP`)
 * with titles, pricing, metadata, and the primary CTA overlaid cleanly on a smooth bottom scrim.
 */
internal class AffiliateCardView(context: Context) : FrameLayout(context) {

    private var mediaTask: Future<*>? = null
    private val released = AtomicBoolean(false)
    private val rootLayer: FrameLayout
    private val ambientBackdropView: ImageView
    private val ambientScrimView: View
    private val contentLayer: FrameLayout
    private var placeholderColumn: LinearLayout? = null
    private var appIconCardView: FrameLayout? = null
    private var appIconShowcaseView: LinearLayout? = null
    private var bottomScrimView: View? = null
    private var overlayPanel: LinearLayout? = null
    private var videoView: VideoView? = null
    private var ambientBitmapRef: Bitmap? = null
    private var boundInsetsTop: Int = 0
    private var boundInsetsBottom: Int = 0
    private var boundInsetsLeft: Int = 0
    private var boundInsetsRight: Int = 0
    private var boundLandscapeCompact: Boolean = false

    init {
        val backdropColor = ContextCompat.getColor(context, R.color.urlads_backdrop_canvas)
        setBackgroundColor(backdropColor)

        rootLayer = FrameLayout(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }

        // Dynamic ambient backdrop derived from a tiny downscaled copy of the loaded icon/image
        ambientBackdropView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = 0f
            visibility = View.GONE
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }
        rootLayer.addView(ambientBackdropView)

        ambientScrimView = View(context).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    ContextCompat.getColor(context, R.color.urlads_ambient_tint),
                    backdropColor
                )
            )
            alpha = 0f
            visibility = View.GONE
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }
        rootLayer.addView(ambientScrimView)

        contentLayer = FrameLayout(context).apply {
            isClickable = true
            isFocusable = true
            filterTouchesWhenObscured = true
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }
        rootLayer.addView(contentLayer)
        addView(rootLayer)
    }

    fun bind(
        adItem: UrlAdItem,
        config: UrlAdsConfig,
        resolvedUrl: String,
        onCtaClicked: (targetUrl: String) -> Unit
    ) {
        release()
        released.set(false)
        contentLayer.removeAllViews()
        videoView = null
        appIconCardView = null
        appIconShowcaseView = null
        bottomScrimView = null
        overlayPanel = null

        val affiliate = adItem.affiliate
        val platform = affiliate?.platform ?: AffiliatePlatform.detect(resolvedUrl)
        val palette = resolvePalette(context, platform)
        val destinationUrl = adItem.clickUrl ?: resolvedUrl
        val isPlayStore = platform == AffiliatePlatform.PLAY_STORE
        val isMarketplaceAffiliate = platform == AffiliatePlatform.SHOPEE || platform == AffiliatePlatform.TIKTOK

        rootLayer.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(palette.heroStartColor, palette.heroEndColor)
        )

        // Entire full-screen ad surface redirects on tap (Close button intercepts its own tap)
        contentLayer.setOnClickListener { onCtaClicked(destinationUrl) }

        // Soft radial halo behind placeholder / Play Store app icon
        contentLayer.addView(
            buildRadialHalo(
                diameterPx = dpToPx(340f),
                color = palette.badgeBgColor,
                gravity = Gravity.CENTER
            )
        )

        // Clean fallback placeholder (fades out once real photo/icon loads)
        val placeholder = buildPlaceholder(platform, palette)
        placeholderColumn = placeholder
        contentLayer.addView(placeholder)

        // Z=1: TRUE FULL-SCREEN edge-to-edge product photo (fills 100% of screen behind text & CTA)
        val fullScreenImageView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = View.GONE
            alpha = 0f
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }
        contentLayer.addView(fullScreenImageView)

        // Z=1b: Full-screen muted looping video creative (when direct video URL exists)
        val previewVideoView = VideoView(context).apply {
            visibility = View.GONE
            alpha = 0f
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER)
        }
        videoView = previewVideoView
        contentLayer.addView(previewVideoView)

        // Z=2: Play Store centered rounded-square app icon showcase (avoids cropping a square icon)
        val iconSizePx = dpToPx(if (boundLandscapeCompact) 92f else 136f)
        val iconRadiusPx = dpToPx(30f).toFloat()
        val appIconShowcase = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            alpha = 0f
            scaleX = 0.92f
            scaleY = 0.92f
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }
        appIconShowcaseView = appIconShowcase

        val appIconCard = FrameLayout(context).apply {
            elevation = dpToPx(16f).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = iconRadiusPx
                setColor(ContextCompat.getColor(context, R.color.urlads_affiliate_card_surface))
            }
            outlineProvider = roundedOutlineProvider(iconRadiusPx)
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(iconSizePx, iconSizePx)
        }
        appIconCardView = appIconCard

        val appIconImageView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }
        appIconCard.addView(appIconImageView)
        appIconCard.addView(
            View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = iconRadiusPx
                    setColor(0x00000000)
                    setStroke(dpToPx(1.5f), ContextCompat.getColor(context, R.color.urlads_affiliate_frame_border))
                }
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            }
        )
        appIconShowcase.addView(appIconCard)
        contentLayer.addView(appIconShowcase)

        // Z=3: Smooth bottom gradient scrim so text & CTA remain crisp over bright/white photos
        val bottomScrim = View(context).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    0x000B0D12,
                    0x800B0D12.toInt(),
                    0xD90B0D12.toInt(),
                    0xF50B0D12.toInt()
                )
            )
            isClickable = false
            isFocusable = false
            layoutParams = LayoutParams(
                LayoutParams.MATCH_PARENT,
                dpToPx(if (boundLandscapeCompact) 260f else 420f),
                Gravity.BOTTOM
            )
        }
        bottomScrimView = bottomScrim
        contentLayer.addView(bottomScrim)

        // Z=4: Text, price, metadata & primary CTA overlaid directly on top of the full-screen image
        val overlay = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        }
        overlayPanel = overlay

        // Optional metadata pills row (no "SHOPEE AFFILIATE" / "TIKTOK AFFILIATE" text)
        val formattedPrice = formatPrice(affiliate?.price)
        val isFreePrice = formattedPrice.equals("gratis", ignoreCase = true) ||
            formattedPrice.equals("free", ignoreCase = true)
        val soldText = affiliate?.soldCount?.takeIf { it.isNotBlank() && it != "0" }
        val showPlatformBadge = !isMarketplaceAffiliate
        val showFreePill = formattedPrice != null && isPlayStore && isFreePrice
        val showSoldPill = soldText != null && !isPlayStore

        if (showPlatformBadge || showFreePill || showSoldPill) {
            val headerRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }

            if (showPlatformBadge) {
                val badgeRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dpToPx(10f), dpToPx(5f), dpToPx(12f), dpToPx(5f))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dpToPx(999f).toFloat()
                        setColor(palette.badgeBgColor)
                        setStroke(dpToPx(1f), palette.accentColor)
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        if (showFreePill || showSoldPill) marginEnd = dpToPx(8f)
                    }
                }
                badgeRow.addView(
                    View(context).apply {
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(palette.accentColor)
                        }
                        layoutParams = LinearLayout.LayoutParams(dpToPx(6f), dpToPx(6f)).apply {
                            marginEnd = dpToPx(6f)
                        }
                    }
                )
                badgeRow.addView(
                    TextView(context).apply {
                        text = platform.badgeLabel
                        setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_primary))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        letterSpacing = 0.06f
                    }
                )
                headerRow.addView(badgeRow)
            }

            if (showFreePill) {
                headerRow.addView(
                    TextView(context).apply {
                        text = formattedPrice
                        setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_primary))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        setPadding(dpToPx(10f), dpToPx(4f), dpToPx(10f), dpToPx(4f))
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = dpToPx(999f).toFloat()
                            setColor(palette.accentColor)
                        }
                    }
                )
            } else if (showSoldPill) {
                headerRow.addView(
                    TextView(context).apply {
                        text = context.getString(R.string.urlads_affiliate_sold_format, soldText)
                        setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_primary))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        setPadding(dpToPx(11f), dpToPx(4f), dpToPx(11f), dpToPx(4f))
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = dpToPx(999f).toFloat()
                            setColor(ContextCompat.getColor(context, R.color.urlads_affiliate_overlay_pill))
                            setStroke(dpToPx(1f), ContextCompat.getColor(context, R.color.urlads_pill_border))
                        }
                    }
                )
            }
            overlay.addView(headerRow)
        }

        // Product / App title directly over scrim with subtle drop shadow
        val initialTitle = adItem.title?.takeIf { it.isNotBlank() }
        val titleView = TextView(context).apply {
            text = initialTitle ?: context.getString(R.string.urlads_affiliate_default_title)
            setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_primary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isPlayStore) 22f else 19f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(dpToPx(2f).toFloat(), 1.08f)
            setShadowLayer(dpToPx(4f).toFloat(), 0f, dpToPx(1f).toFloat(), 0xAA000000.toInt())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(10f)
            }
        }
        overlay.addView(titleView)

        // Concise subtitle populated from og:description (for Play Store & partner landing pages)
        val subtitleView = TextView(context).apply {
            visibility = View.GONE
            setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_secondary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(dpToPx(2f).toFloat(), 1.12f)
            setShadowLayer(dpToPx(3f).toFloat(), 0f, dpToPx(1f).toFloat(), 0x99000000.toInt())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(6f)
            }
        }
        if (isPlayStore || platform == AffiliatePlatform.OTHER) {
            overlay.addView(subtitleView)
        }

        // Price + shop metadata row (skips redundant "Google Play" store chip)
        val rawShop = affiliate?.shopName?.takeIf { it.isNotBlank() }
        val showShopChip = rawShop != null &&
            !(isPlayStore && rawShop.equals(AffiliatePlatform.PLAY_STORE.displayName, ignoreCase = true))
        val showPriceHeadline = formattedPrice != null && !(isPlayStore && isFreePrice)

        if (showPriceHeadline || showShopChip) {
            val priceShopRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dpToPx(10f)
                }
            }
            if (showPriceHeadline) {
                priceShopRow.addView(
                    TextView(context).apply {
                        text = formattedPrice
                        setTextColor(
                            if (platform == AffiliatePlatform.OTHER) {
                                ContextCompat.getColor(context, R.color.urlads_on_dark_primary)
                            } else {
                                palette.accentEndColor
                            }
                        )
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setShadowLayer(dpToPx(4f).toFloat(), 0f, dpToPx(1f).toFloat(), 0xAA000000.toInt())
                        layoutParams = LinearLayout.LayoutParams(
                            0,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            1f
                        ).apply {
                            if (showShopChip) marginEnd = dpToPx(10f)
                        }
                    }
                )
            }
            if (showShopChip) {
                priceShopRow.addView(
                    buildMetaChip(
                        context = context,
                        label = context.getString(R.string.urlads_affiliate_shop_format, rawShop)
                    )
                )
            }
            overlay.addView(priceShopRow)
        }

        // High-contrast gradient primary CTA button floating cleanly over the bottom scrim
        val rawCta = adItem.ctaText?.takeIf { it.isNotBlank() } ?: platform.defaultCtaText
        val ctaLabel = context.getString(R.string.urlads_affiliate_cta_format, rawCta)
        val ctaShape = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(palette.accentColor, palette.accentEndColor)
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(999f).toFloat()
        }
        val ctaButton = TextView(context).apply {
            text = ctaLabel
            setTextColor(palette.ctaTextColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            minHeight = dpToPx(54f)
            elevation = dpToPx(8f).toFloat()
            filterTouchesWhenObscured = true
            isClickable = true
            isFocusable = true
            background = RippleDrawable(
                ColorStateList.valueOf(palette.accentPressedColor),
                ctaShape,
                null
            )
            setOnClickListener { onCtaClicked(destinationUrl) }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(18f)
            }
        }
        overlay.addView(ctaButton)
        contentLayer.addView(overlay)

        // Resolve real media: explicit URLs first, then public Open Graph metadata
        // (prefers direct productPageUrl over shortlinks for Shopee)
        val explicitImage = affiliate?.imageUrl?.takeIf { it.isNotBlank() }
        val explicitVideo = affiliate?.videoUrl?.takeIf { it.isNotBlank() }
        val ogCandidates = buildList {
            affiliate?.productPageUrl?.takeIf { it.isNotBlank() }?.let(::add)
            add(resolvedUrl)
        }

        mediaTask = UrlAdsRuntime.mediaExecutor.submit {
            if (released.get()) return@submit

            var resolvedImageUrl = explicitImage
            var resolvedVideoUrl = explicitVideo
            var fetchedTitle: String? = null
            var fetchedDescription: String? = null

            val needsMetadata = resolvedImageUrl == null ||
                resolvedVideoUrl == null ||
                initialTitle == null ||
                isPlayStore ||
                platform == AffiliatePlatform.OTHER

            if (needsMetadata) {
                val og = OpenGraphMetadataFetcher.fetchBest(ogCandidates, config)
                if (og != null && !released.get()) {
                    if (resolvedImageUrl == null) resolvedImageUrl = og.imageUrl
                    if (resolvedVideoUrl == null) resolvedVideoUrl = og.videoUrl
                    if (initialTitle == null) fetchedTitle = og.title
                    fetchedDescription = og.description
                }
            }

            if ((fetchedTitle != null || fetchedDescription != null) && !released.get()) {
                MainThreadDispatcher.post {
                    if (!released.get()) {
                        if (fetchedTitle != null) {
                            titleView.text = fetchedTitle
                        }
                        if (!fetchedDescription.isNullOrBlank() && (isPlayStore || platform == AffiliatePlatform.OTHER)) {
                            subtitleView.text = fetchedDescription
                            subtitleView.visibility = View.VISIBLE
                        }
                    }
                }
            }

            val bitmap: Bitmap? = if (resolvedImageUrl != null && !released.get()) {
                SafeImageLoader.loadBitmap(resolvedImageUrl, config)
            } else {
                null
            }

            if (bitmap != null && !released.get()) {
                val squareIcon = isSquareAppIcon(bitmap, platform)
                val ambientCopy = if (squareIcon) buildAmbientBackdropBitmap(bitmap) else null
                MainThreadDispatcher.post {
                    if (!released.get()) {
                        placeholder.animate().alpha(0f).setDuration(200L)
                            .withEndAction { placeholder.visibility = View.GONE }
                            .start()

                        if (squareIcon) {
                            applyAmbientBackdrop(ambientCopy)
                            appIconImageView.setImageBitmap(bitmap)
                            appIconShowcase.visibility = View.VISIBLE
                            appIconShowcase.animate()
                                .alpha(1f)
                                .scaleX(1f)
                                .scaleY(1f)
                                .setDuration(280L)
                                .start()
                        } else {
                            fullScreenImageView.setImageBitmap(bitmap)
                            fullScreenImageView.visibility = View.VISIBLE
                            fullScreenImageView.animate()
                                .alpha(1f)
                                .setDuration(280L)
                                .start()
                        }
                    } else {
                        ambientCopy?.recycle()
                    }
                }
            } else if (!released.get()) {
                MainThreadDispatcher.post {
                    if (!released.get()) {
                        placeholder.findViewWithTag<View>(TAG_LOADING_ROW)?.visibility = View.GONE
                    }
                }
            }

            val safeVideoUrl = resolvedVideoUrl?.let { candidate ->
                val check = UrlSanitizer.validate(candidate, config)
                if (check is UrlValidationResult.Valid && UrlSanitizer.isLikelyDirectVideoUrl(check.normalizedUrl)) {
                    check.normalizedUrl
                } else {
                    null
                }
            }
            if (safeVideoUrl != null && !released.get()) {
                MainThreadDispatcher.post {
                    if (!released.get()) {
                        placeholder.visibility = View.GONE
                        startMutedLoopingVideo(previewVideoView, safeVideoUrl)
                    }
                }
            }
        }

        applyInsets(boundInsetsTop, boundInsetsBottom, boundInsetsLeft, boundInsetsRight, boundLandscapeCompact)
    }

    private fun buildPlaceholder(
        platform: AffiliatePlatform,
        palette: PlatformPalette
    ): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)

        val iconTileRadius = dpToPx(24f).toFloat()
        val monogramTile = TextView(context).apply {
            text = when (platform) {
                AffiliatePlatform.SHOPEE -> "S"
                AffiliatePlatform.TIKTOK -> "T"
                AffiliatePlatform.PLAY_STORE -> "▶"
                AffiliatePlatform.OTHER -> "★"
            }
            setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_primary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 40f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
            elevation = dpToPx(10f).toFloat()
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(palette.accentColor, palette.accentEndColor)
            ).apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = iconTileRadius
                setStroke(dpToPx(2f), ContextCompat.getColor(context, R.color.urlads_affiliate_frame_border))
            }
            layoutParams = LinearLayout.LayoutParams(dpToPx(92f), dpToPx(92f))
        }
        addView(monogramTile)

        val loadingRow = LinearLayout(context).apply {
            tag = TAG_LOADING_ROW
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dpToPx(18f)
            }
        }
        loadingRow.addView(
            ProgressBar(context).apply {
                isIndeterminate = true
                indeterminateTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(context, R.color.urlads_on_dark_secondary)
                )
                layoutParams = LinearLayout.LayoutParams(dpToPx(16f), dpToPx(16f)).apply {
                    marginEnd = dpToPx(8f)
                }
            }
        )
        loadingRow.addView(
            TextView(context).apply {
                text = context.getString(R.string.urlads_affiliate_loading_media)
                setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            }
        )
        addView(loadingRow)
    }

    private fun buildAmbientBackdropBitmap(source: Bitmap): Bitmap? = try {
        source.scale(18, 18, filter = true)
    } catch (_: Exception) {
        null
    }

    private fun applyAmbientBackdrop(ambientCopy: Bitmap?) {
        if (ambientCopy == null) return
        ambientBitmapRef = ambientCopy
        ambientBackdropView.setImageBitmap(ambientCopy)
        ambientBackdropView.visibility = View.VISIBLE
        ambientScrimView.visibility = View.VISIBLE
        ambientBackdropView.animate().alpha(0.65f).setDuration(320L).start()
        ambientScrimView.animate().alpha(1f).setDuration(320L).start()
    }

    private fun startMutedLoopingVideo(target: VideoView, safeVideoUrl: String) {
        try {
            target.setOnPreparedListener { mp: MediaPlayer ->
                if (released.get()) return@setOnPreparedListener
                mp.setVolume(0f, 0f)
                mp.isLooping = true
                target.visibility = View.VISIBLE
                target.animate().alpha(1f).setDuration(260L).start()
                target.start()
            }
            target.setOnErrorListener { _, _, _ ->
                target.visibility = View.GONE
                true
            }
            target.setVideoURI(safeVideoUrl.toUri())
        } catch (_: Exception) {
            target.visibility = View.GONE
        }
    }

    private fun isSquareAppIcon(bitmap: Bitmap, platform: AffiliatePlatform): Boolean {
        if (platform != AffiliatePlatform.PLAY_STORE) return false
        val ratio = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat()
        return ratio in 0.85f..1.18f
    }

    private fun roundedOutlineProvider(radiusPx: Float): ViewOutlineProvider =
        object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
            }
        }

    private fun buildRadialHalo(
        diameterPx: Int,
        color: Int,
        gravity: Int
    ): View = View(context).apply {
        val transparent = color and 0x00FFFFFF
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = diameterPx * 0.5f
            colors = intArrayOf(color, transparent)
        }
        alpha = 0.85f
        layoutParams = LayoutParams(diameterPx, diameterPx, gravity)
    }

    fun applyInsets(topPx: Int, bottomPx: Int, leftPx: Int, rightPx: Int, landscapeCompact: Boolean) {
        boundInsetsTop = topPx
        boundInsetsBottom = bottomPx
        boundInsetsLeft = leftPx
        boundInsetsRight = rightPx
        boundLandscapeCompact = landscapeCompact

        val iconSizePx = dpToPx(if (landscapeCompact) 92f else 136f)
        appIconCardView?.layoutParams = (appIconCardView?.layoutParams as? LinearLayout.LayoutParams)?.apply {
            width = iconSizePx
            height = iconSizePx
        }
        appIconShowcaseView?.setPadding(
            leftPx,
            topPx + dpToPx(if (landscapeCompact) 36f else 56f),
            rightPx,
            bottomPx + dpToPx(if (landscapeCompact) 140f else 210f)
        )
        placeholderColumn?.setPadding(
            leftPx + dpToPx(24f),
            topPx + dpToPx(if (landscapeCompact) 36f else 56f),
            rightPx + dpToPx(24f),
            bottomPx + dpToPx(if (landscapeCompact) 140f else 210f)
        )

        bottomScrimView?.layoutParams = (bottomScrimView?.layoutParams as? LayoutParams)?.apply {
            height = bottomPx + dpToPx(if (landscapeCompact) 260f else 420f)
        }
        overlayPanel?.setPadding(
            leftPx + dpToPx(20f),
            dpToPx(24f),
            rightPx + dpToPx(20f),
            bottomPx + dpToPx(if (landscapeCompact) 16f else 24f)
        )
    }

    fun release() {
        if (released.compareAndSet(false, true)) {
            mediaTask?.cancel(true)
            mediaTask = null
            ambientBackdropView.setImageDrawable(null)
            ambientBackdropView.visibility = View.GONE
            ambientBackdropView.alpha = 0f
            ambientScrimView.visibility = View.GONE
            ambientScrimView.alpha = 0f
            ambientBitmapRef?.let { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
            ambientBitmapRef = null
            videoView?.let { vv ->
                try {
                    vv.stopPlayback()
                } catch (_: Exception) {
                    // Ignore teardown errors when VideoView was never started
                }
            }
            videoView = null
        }
    }

    override fun onDetachedFromWindow() {
        release()
        super.onDetachedFromWindow()
    }

    private fun buildMetaChip(context: Context, label: String): TextView =
        TextView(context).apply {
            text = label
            setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_primary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dpToPx(11f), dpToPx(5f), dpToPx(11f), dpToPx(5f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(999f).toFloat()
                setColor(ContextCompat.getColor(context, R.color.urlads_affiliate_overlay_pill))
                setStroke(dpToPx(1f), ContextCompat.getColor(context, R.color.urlads_pill_border))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

    private fun dpToPx(dp: Float): Int =
        (dp * resources.displayMetrics.density + 0.5f).toInt()

    private data class PlatformPalette(
        val accentColor: Int,
        val accentEndColor: Int,
        val accentPressedColor: Int,
        val badgeBgColor: Int,
        val ctaTextColor: Int,
        val heroStartColor: Int,
        val heroEndColor: Int
    )

    companion object {
        private const val TAG_LOADING_ROW = "urlads_affiliate_loading_row"

        private fun resolvePalette(context: Context, platform: AffiliatePlatform): PlatformPalette =
            when (platform) {
                AffiliatePlatform.SHOPEE -> PlatformPalette(
                    accentColor = ContextCompat.getColor(context, R.color.urlads_affiliate_shopee_accent),
                    accentEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_shopee_accent_end),
                    accentPressedColor = ContextCompat.getColor(context, R.color.urlads_affiliate_shopee_pressed),
                    badgeBgColor = ContextCompat.getColor(context, R.color.urlads_affiliate_shopee_tint),
                    ctaTextColor = ContextCompat.getColor(context, R.color.urlads_on_dark_primary),
                    heroStartColor = ContextCompat.getColor(context, R.color.urlads_affiliate_shopee_hero_start),
                    heroEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_shopee_hero_end)
                )

                AffiliatePlatform.TIKTOK -> PlatformPalette(
                    accentColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tiktok_accent),
                    accentEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tiktok_accent_end),
                    accentPressedColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tiktok_pressed),
                    badgeBgColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tiktok_tint),
                    ctaTextColor = ContextCompat.getColor(context, R.color.urlads_on_dark_primary),
                    heroStartColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tiktok_hero_start),
                    heroEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tiktok_hero_end)
                )

                AffiliatePlatform.PLAY_STORE -> PlatformPalette(
                    accentColor = ContextCompat.getColor(context, R.color.urlads_affiliate_playstore_accent),
                    accentEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_playstore_accent_end),
                    accentPressedColor = ContextCompat.getColor(context, R.color.urlads_affiliate_playstore_pressed),
                    badgeBgColor = ContextCompat.getColor(context, R.color.urlads_affiliate_playstore_tint),
                    ctaTextColor = ContextCompat.getColor(context, R.color.urlads_on_dark_primary),
                    heroStartColor = ContextCompat.getColor(context, R.color.urlads_affiliate_playstore_hero_start),
                    heroEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_playstore_hero_end)
                )

                AffiliatePlatform.OTHER -> PlatformPalette(
                    accentColor = ContextCompat.getColor(context, R.color.urlads_cta_button_bg),
                    accentEndColor = ContextCompat.getColor(context, R.color.urlads_cta_button_bg_pressed),
                    accentPressedColor = ContextCompat.getColor(context, R.color.urlads_cta_button_bg_pressed),
                    badgeBgColor = ContextCompat.getColor(context, R.color.urlads_affiliate_chip_bg),
                    ctaTextColor = ContextCompat.getColor(context, R.color.urlads_cta_button_text),
                    heroStartColor = ContextCompat.getColor(context, R.color.urlads_affiliate_other_hero_start),
                    heroEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_other_hero_end)
                )
            }

        internal fun formatPrice(rawPrice: String?): String? {
            val trimmed = rawPrice?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return if (trimmed.startsWith("rp", ignoreCase = true) ||
                trimmed.startsWith("$") ||
                trimmed.equals("gratis", ignoreCase = true) ||
                trimmed.equals("free", ignoreCase = true)
            ) {
                trimmed
            } else {
                "Rp$trimmed"
            }
        }
    }
}
