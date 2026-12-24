package com.frogobox.urlads.internal.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.VideoView
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale
import androidx.core.net.toUri
import com.frogobox.urlads.R
import com.frogobox.urlads.internal.engine.OpenGraphMetadataFetcher
import com.frogobox.urlads.internal.lifecycle.MainThreadDispatcher
import com.frogobox.urlads.internal.lifecycle.UrlAdsRuntime
import com.frogobox.urlads.internal.security.UrlAdsLogger
import com.frogobox.urlads.internal.security.UrlSanitizer
import com.frogobox.urlads.internal.security.UrlValidationResult
import com.frogobox.urlads.model.AffiliatePlatform
import com.frogobox.urlads.model.UrlAdItem
import com.frogobox.urlads.model.UrlAdsConfig
import java.util.concurrent.Future
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Pure Android View coordinator rendering a full-screen, edge-to-edge native promo surface
 * for Shopee, TikTok Shop, Google Play Store, and Social/Creator interstitial ads inside
 * [UrlInterstitialActivity].
 *
 * Randomly selects among 5 distinct Shopee/marketplace UI variations ([ShopeeCardVariant]),
 * 5 distinct Google Play Store UI variations ([PlayStoreCardVariant]), or 5 distinct
 * Social/Creator UI variations ([SocialCardVariant]) on each impression. Ads with a TikTok video
 * use [TikTokVideoCardRenderer] instead.
 */
internal class AffiliateCardView(context: Context) : FrameLayout(context) {

    private var mediaTask: Future<*>? = null
    private val released = AtomicBoolean(false)
    private val bindGeneration = AtomicInteger(0)
    private val rootLayer: FrameLayout
    private val ambientBackdropView: ImageView
    private val ambientScrimView: View
    private val contentLayer: FrameLayout
    private var activeHandles: RenderedVariantHandles? = null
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
        val generation = bindGeneration.incrementAndGet()
        released.set(false)
        contentLayer.removeAllViews()
        activeHandles = null

        val affiliate = adItem.affiliate
        val platform = affiliate?.platform ?: AffiliatePlatform.detect(resolvedUrl)
        val palette = AffiliateUiPrimitives.resolvePalette(context, platform)
        val destinationUrl = adItem.clickUrl ?: resolvedUrl
        val isPlayStore = platform == AffiliatePlatform.PLAY_STORE
        val tikTokVideoId = TikTokEmbedPlayer.resolveVideoId(affiliate, resolvedUrl, config)
        val isSocialOrCreator = platform.isSocialOrCreator && tikTokVideoId == null
        val isYouTubeVideo = platform == AffiliatePlatform.YOUTUBE &&
            AffiliatePlatform.extractYouTubeVideoId(resolvedUrl) != null

        rootLayer.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(palette.heroStartColor, palette.heroEndColor)
        )

        contentLayer.setOnClickListener { onCtaClicked(destinationUrl) }

        val opensTikTokVideo = AffiliatePlatform.extractTikTokVideoId(destinationUrl) != null
        val defaultPlatformCta = when {
            platform == AffiliatePlatform.YOUTUBE && AffiliatePlatform.isYouTubeChannelUrl(resolvedUrl) ->
                context.getString(R.string.urlads_social_youtube_channel_cta)
            opensTikTokVideo -> context.getString(R.string.urlads_tiktok_video_cta)
            else -> platform.defaultCtaText
        }
        val rawCta = adItem.ctaText?.takeIf { it.isNotBlank() } ?: defaultPlatformCta
        val bindData = AffiliateBindData(
            adItem = adItem,
            platform = platform,
            palette = palette,
            destinationUrl = destinationUrl,
            initialTitle = adItem.title?.takeIf { it.isNotBlank() }
                ?: if (opensTikTokVideo) AffiliatePlatform.extractHandle(destinationUrl) else null,
            formattedPrice = formatPrice(affiliate?.price),
            soldText = affiliate?.soldCount?.takeIf { it.isNotBlank() && it != "0" },
            shopText = affiliate?.shopName?.takeIf { it.isNotBlank() },
            ctaLabel = context.getString(R.string.urlads_affiliate_cta_format, rawCta),
            onCtaClicked = onCtaClicked
        )

        val handles = when {
            tikTokVideoId != null ->
                TikTokVideoCardRenderer.render(context, contentLayer, bindData, tikTokVideoId, config)
            isPlayStore -> {
                val variant = AffiliateVariantRandomizer.nextPlayStoreVariant()
                UrlAdsLogger.d("Rendering Play Store ad variant: $variant")
                PlayStoreVariantRenderer.render(context, contentLayer, variant, bindData)
            }
            isSocialOrCreator -> {
                val variant = AffiliateVariantRandomizer.nextSocialVariant()
                UrlAdsLogger.d("Rendering social/creator ad variant: $variant (platform=$platform)")
                SocialCreatorVariantRenderer.render(context, contentLayer, variant, bindData, resolvedUrl)
            }
            else -> {
                val variant = AffiliateVariantRandomizer.nextShopeeVariant()
                UrlAdsLogger.d("Rendering marketplace ad variant: $variant (platform=$platform)")
                ShopeeVariantRenderer.render(context, contentLayer, variant, bindData)
            }
        }
        activeHandles = handles
        if (handles.isPlayable) {
            contentLayer.setOnClickListener(null)
            contentLayer.isClickable = false
        } else {
            contentLayer.isClickable = true
            contentLayer.setOnClickListener { onCtaClicked(destinationUrl) }
        }

        // Resolve real media asynchronously: explicit URLs first, then Open Graph metadata
        val explicitImage = affiliate?.imageUrl?.takeIf { it.isNotBlank() }
        val explicitVideo = affiliate?.videoUrl?.takeIf { it.isNotBlank() }
        val ogCandidates = buildList {
            affiliate?.productPageUrl?.takeIf { it.isNotBlank() }?.let(::add)
            add(resolvedUrl)
        }

        mediaTask = try {
            UrlAdsRuntime.mediaExecutor.submit {
                if (isStale(generation)) return@submit

                var resolvedImageUrl = explicitImage
                var resolvedAvatarUrl: String? = if (isSocialOrCreator && !isYouTubeVideo) explicitImage else null
                var resolvedVideoUrl = explicitVideo
                var fetchedTitle: String? = null
                var fetchedDescription: String? = null
                var fetchedAuthor: String? = null
                var remoteGalleryUrls: List<String> = affiliate?.galleryUrls.orEmpty()

                val needsMetadata = resolvedImageUrl == null ||
                    resolvedVideoUrl == null ||
                    bindData.initialTitle == null ||
                    isPlayStore ||
                    isSocialOrCreator ||
                    platform == AffiliatePlatform.OTHER

                if (needsMetadata) {
                    val og = OpenGraphMetadataFetcher.fetchBest(ogCandidates, config)
                    if (og != null && !isStale(generation)) {
                        if (resolvedImageUrl == null) resolvedImageUrl = og.imageUrl
                        if (resolvedAvatarUrl == null) resolvedAvatarUrl = og.avatarUrl ?: if (!isYouTubeVideo) og.imageUrl else null
                        if (resolvedVideoUrl == null) resolvedVideoUrl = og.videoUrl
                        if (bindData.initialTitle == null) fetchedTitle = og.title
                        fetchedDescription = og.description
                        fetchedAuthor = og.authorName
                        if (remoteGalleryUrls.isEmpty() && og.screenshotUrls.isNotEmpty()) {
                            remoteGalleryUrls = og.screenshotUrls
                        }
                    }
                }

                if ((fetchedTitle != null || fetchedDescription != null || fetchedAuthor != null) && !isStale(generation)) {
                    MainThreadDispatcher.post {
                        if (!isStale(generation)) {
                            if (fetchedTitle != null) {
                                handles.titleView.text = fetchedTitle
                            }
                            if (!fetchedDescription.isNullOrBlank()) {
                                handles.subtitleView?.let { sub ->
                                    sub.text = fetchedDescription
                                    sub.visibility = View.VISIBLE
                                }
                            }
                            if (!fetchedAuthor.isNullOrBlank()) {
                                handles.authorView?.text = fetchedAuthor
                            }
                        }
                    }
                }

                val bitmap: Bitmap? = if (resolvedImageUrl != null && !isStale(generation)) {
                    SafeImageLoader.loadBitmap(resolvedImageUrl, config)
                } else {
                    null
                }

                val avatarBitmap: Bitmap? = when {
                    isStale(generation) -> null
                    !isSocialOrCreator -> null
                    resolvedAvatarUrl == null -> null
                    resolvedAvatarUrl == resolvedImageUrl -> bitmap
                    else -> SafeImageLoader.loadBitmap(resolvedAvatarUrl, config)
                }

                val galleryBitmaps: List<Bitmap> = if (isSocialOrCreator && remoteGalleryUrls.isNotEmpty() && !isStale(generation)) {
                    remoteGalleryUrls.take(3).mapNotNull { url ->
                        if (isStale(generation)) null else SafeImageLoader.loadBitmap(url, config)
                    }
                } else {
                    emptyList()
                }

                val playStoreDeckBitmaps: List<Bitmap> = if (isPlayStore && handles.onScreenshotsReady != null && remoteGalleryUrls.isNotEmpty() && !isStale(generation)) {
                    remoteGalleryUrls.take(4).mapNotNull { url ->
                        if (isStale(generation)) null else SafeImageLoader.loadBitmap(url, config)
                    }
                } else {
                    emptyList()
                }

                val screenshotBitmap: Bitmap? = when {
                    !isPlayStore || isStale(generation) -> null
                    playStoreDeckBitmaps.isNotEmpty() -> playStoreDeckBitmaps.first()
                    remoteGalleryUrls.isNotEmpty() -> SafeImageLoader.loadBitmap(remoteGalleryUrls.random(), config)
                    else -> null
                }

                if (isStale(generation)) {
                    recycleUnusedBitmaps(bitmap, avatarBitmap, screenshotBitmap, null, galleryBitmaps, playStoreDeckBitmaps)
                    return@submit
                }

                if (bitmap != null || avatarBitmap != null || screenshotBitmap != null || galleryBitmaps.isNotEmpty()) {
                    val backdropSource = when {
                        isPlayStore && screenshotBitmap != null -> null
                        isSocialOrCreator && galleryBitmaps.isNotEmpty() -> galleryBitmaps.first()
                        isPlayStore || isSocialOrCreator -> bitmap ?: avatarBitmap
                        else -> null
                    }
                    val useCrispPostBackdrop = isSocialOrCreator && galleryBitmaps.isNotEmpty()
                    val ambientFallback = if (!useCrispPostBackdrop && backdropSource != null) {
                        buildAmbientBackdropBitmap(backdropSource)
                    } else {
                        null
                    }
                    MainThreadDispatcher.post {
                        if (!isStale(generation)) {
                            handles.placeholderView?.let { placeholder ->
                                placeholder.animate().alpha(0f).setDuration(200L)
                                    .withEndAction { placeholder.visibility = View.GONE }
                                    .start()
                            }

                            if (isPlayStore) {
                                if (screenshotBitmap != null) {
                                    applyScreenshotBackdrop(
                                        screenshot = screenshotBitmap,
                                        ownForRecycle = playStoreDeckBitmaps.isEmpty()
                                    )
                                } else {
                                    applyAmbientBackdrop(ambientFallback)
                                }
                                if (playStoreDeckBitmaps.isNotEmpty()) {
                                    handles.onScreenshotsReady?.invoke(playStoreDeckBitmaps)
                                } else if (bitmap != null) {
                                    handles.onScreenshotsReady?.invoke(listOf(bitmap))
                                }
                                if (bitmap != null) {
                                    handles.appIconImageView?.setImageBitmap(bitmap)
                                    handles.iconRevealView?.let { reveal ->
                                        reveal.visibility = View.VISIBLE
                                        reveal.animate()
                                            .alpha(1f)
                                            .scaleX(1f)
                                            .scaleY(1f)
                                            .setDuration(280L)
                                            .start()
                                    }
                                }
                            } else if (isSocialOrCreator) {
                                if (useCrispPostBackdrop) {
                                    applyScreenshotBackdrop(galleryBitmaps.first(), ownForRecycle = false)
                                } else {
                                    applyAmbientBackdrop(ambientFallback)
                                }
                                if (isYouTubeVideo && bitmap != null) {
                                    handles.productImageView?.setImageBitmap(bitmap)
                                    handles.iconRevealView?.let { reveal ->
                                        reveal.visibility = View.VISIBLE
                                        reveal.animate()
                                            .alpha(1f)
                                            .scaleX(1f)
                                            .scaleY(1f)
                                            .setDuration(280L)
                                            .start()
                                    }
                                }
                                if (avatarBitmap != null) {
                                    handles.appIconImageView?.let { avatar ->
                                        avatar.setImageBitmap(avatarBitmap)
                                        avatar.visibility = View.VISIBLE
                                        avatar.animate().alpha(1f).setDuration(280L).start()
                                    }
                                }
                                if (galleryBitmaps.isNotEmpty() && handles.galleryImageViews.isNotEmpty()) {
                                    handles.galleryImageViews.forEachIndexed { idx, imgView ->
                                        val tileBmp = galleryBitmaps.getOrNull(idx)
                                        if (tileBmp != null) {
                                            imgView.setImageBitmap(tileBmp)
                                            (imgView.parent as? View)?.visibility = View.VISIBLE
                                        } else {
                                            (imgView.parent as? View)?.visibility = View.GONE
                                        }
                                    }
                                    handles.galleryContainer?.let { row ->
                                        row.visibility = View.VISIBLE
                                        row.animate().alpha(1f).setDuration(280L).start()
                                    }
                                }
                            } else if (bitmap != null) {
                                handles.productImageView?.let { img ->
                                    img.setImageBitmap(bitmap)
                                    img.visibility = View.VISIBLE
                                    img.animate().alpha(1f).setDuration(280L).start()
                                }
                            }
                        } else {
                            recycleUnusedBitmaps(
                                bitmap,
                                avatarBitmap,
                                screenshotBitmap,
                                ambientFallback,
                                galleryBitmaps,
                                playStoreDeckBitmaps
                            )
                        }
                    }
                } else if (!isStale(generation)) {
                    MainThreadDispatcher.post {
                        if (!isStale(generation)) {
                            handles.placeholderView
                                ?.findViewWithTag<View>(AffiliateUiPrimitives.TAG_LOADING_ROW)
                                ?.visibility = View.GONE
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
                val videoTarget = handles.videoView
                if (safeVideoUrl != null && videoTarget != null && !isStale(generation)) {
                    MainThreadDispatcher.post {
                        if (!isStale(generation)) {
                            handles.placeholderView?.visibility = View.GONE
                            startMutedLoopingVideo(videoTarget, safeVideoUrl)
                        }
                    }
                }
            }
        } catch (e: RejectedExecutionException) {
            UrlAdsLogger.w("Affiliate media executor rejected load task", e)
            handles.placeholderView
                ?.findViewWithTag<View>(AffiliateUiPrimitives.TAG_LOADING_ROW)
                ?.visibility = View.GONE
            null
        }

        applyInsets(boundInsetsTop, boundInsetsBottom, boundInsetsLeft, boundInsetsRight, boundLandscapeCompact)
    }

    private fun isStale(generation: Int): Boolean =
        released.get() || bindGeneration.get() != generation

    private fun recycleUnusedBitmaps(
        bitmap: Bitmap?,
        avatarBitmap: Bitmap?,
        screenshotBitmap: Bitmap?,
        ambientFallback: Bitmap?,
        galleryBitmaps: List<Bitmap>,
        playStoreDeckBitmaps: List<Bitmap>
    ) {
        val unique = ArrayList<Bitmap>()
        fun collect(bmp: Bitmap?) {
            if (bmp != null && unique.none { it === bmp }) {
                unique.add(bmp)
            }
        }
        collect(bitmap)
        collect(avatarBitmap)
        collect(screenshotBitmap)
        collect(ambientFallback)
        galleryBitmaps.forEach(::collect)
        playStoreDeckBitmaps.forEach(::collect)
        unique.forEach { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
    }

    private fun replaceAmbientBitmapRef(newOwned: Bitmap?) {
        val previous = ambientBitmapRef
        ambientBitmapRef = newOwned
        if (previous != null && previous !== newOwned && !previous.isRecycled) {
            previous.recycle()
        }
    }

    private fun buildAmbientBackdropBitmap(source: Bitmap): Bitmap? = try {
        source.scale(18, 18, filter = true)
    } catch (_: Exception) {
        null
    }

    private fun applyAmbientBackdrop(ambientCopy: Bitmap?) {
        if (ambientCopy == null) return
        val backdropColor = ContextCompat.getColor(context, R.color.urlads_backdrop_canvas)
        ambientScrimView.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                ContextCompat.getColor(context, R.color.urlads_ambient_tint),
                backdropColor
            )
        )
        ambientBackdropView.setImageBitmap(ambientCopy)
        replaceAmbientBitmapRef(ambientCopy)
        ambientBackdropView.visibility = View.VISIBLE
        ambientScrimView.visibility = View.VISIBLE
        ambientBackdropView.animate().alpha(0.65f).setDuration(320L).start()
        ambientScrimView.animate().alpha(1f).setDuration(320L).start()
    }

    private fun applyScreenshotBackdrop(screenshot: Bitmap, ownForRecycle: Boolean = true) {
        ambientScrimView.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                0x590B0D12,
                0x730B0D12,
                0xCC0B0D12.toInt(),
                0xF20B0D12.toInt()
            )
        )
        ambientBackdropView.setImageBitmap(screenshot)
        replaceAmbientBitmapRef(if (ownForRecycle) screenshot else null)
        ambientBackdropView.visibility = View.VISIBLE
        ambientScrimView.visibility = View.VISIBLE
        ambientBackdropView.animate().alpha(1f).setDuration(320L).start()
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

    fun applyInsets(topPx: Int, bottomPx: Int, leftPx: Int, rightPx: Int, landscapeCompact: Boolean) {
        boundInsetsTop = topPx
        boundInsetsBottom = bottomPx
        boundInsetsLeft = leftPx
        boundInsetsRight = rightPx
        boundLandscapeCompact = landscapeCompact
        activeHandles?.applyInsets?.invoke(topPx, bottomPx, leftPx, rightPx, landscapeCompact)
    }

    fun onHostResume() {
        activeHandles?.onHostResume?.invoke()
    }

    fun onHostPause() {
        activeHandles?.onHostPause?.invoke()
    }

    fun release() {
        bindGeneration.incrementAndGet()
        if (released.compareAndSet(false, true)) {
            mediaTask?.cancel(true)
            mediaTask = null
            ambientBackdropView.animate().cancel()
            ambientScrimView.animate().cancel()
            ambientBackdropView.setImageDrawable(null)
            ambientBackdropView.visibility = View.GONE
            ambientBackdropView.alpha = 0f
            ambientScrimView.visibility = View.GONE
            ambientScrimView.alpha = 0f
            replaceAmbientBitmapRef(null)
            activeHandles?.onRelease?.invoke()
            activeHandles?.videoView?.let { vv ->
                try {
                    vv.setOnPreparedListener(null)
                    vv.setOnErrorListener(null)
                    vv.stopPlayback()
                } catch (_: Exception) {
                    // Ignore teardown errors when VideoView was never started
                }
            }
            activeHandles = null
        }
    }

    override fun onDetachedFromWindow() {
        release()
        super.onDetachedFromWindow()
    }

    companion object {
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
