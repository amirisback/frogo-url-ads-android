package com.frogobox.urlads.internal.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.frogobox.urlads.R
import com.frogobox.urlads.model.AffiliatePlatform

/**
 * Renders 3 distinct full-screen UI variations for YouTube (video & channel),
 * TikTok accounts, Instagram accounts, X accounts, and Lynk.id:
 * 1. [SocialCardVariant.SPOTLIGHT_CREATOR_HERO]
 * 2. [SocialCardVariant.FLOATING_CREATOR_CARD]
 * 3. [SocialCardVariant.CREATOR_SHOWCASE_SHEET]
 *
 * Each variation displays the creator profile photo (with platform gradient ring),
 * optional 16:9 video theater (for YouTube videos), and a 3-tile recent posts/videos
 * gallery strip whenever remote or explicit media is available.
 */
internal object SocialCreatorVariantRenderer {

    fun render(
        context: Context,
        container: FrameLayout,
        variant: SocialCardVariant,
        data: AffiliateBindData,
        resolvedUrl: String
    ): RenderedVariantHandles {
        val dp = { v: Float -> AffiliateUiPrimitives.dpToPx(context, v) }
        val platform = data.platform
        val isYouTubeVideo = platform == AffiliatePlatform.YOUTUBE &&
            AffiliatePlatform.extractYouTubeVideoId(resolvedUrl) != null
        val isVideoPlatform = platform == AffiliatePlatform.YOUTUBE || platform == AffiliatePlatform.TIKTOK_ACCOUNT
        val handle = AffiliatePlatform.extractHandle(resolvedUrl, platform)
            ?: data.shopText?.let { if (it.startsWith("@")) it else "@$it" }

        val white = ContextCompat.getColor(context, R.color.urlads_on_dark_primary)
        val glassSurface = ContextCompat.getColor(context, R.color.urlads_affiliate_glass_surface)
        val sheetSurface = ContextCompat.getColor(context, R.color.urlads_affiliate_sheet_surface)
        val cardBorder = ContextCompat.getColor(context, R.color.urlads_affiliate_card_border)
        val chipBg = ContextCompat.getColor(context, R.color.urlads_affiliate_chip_bg)
        val pillBorder = ContextCompat.getColor(context, R.color.urlads_pill_border)

        val ringColors = resolveRingColors(context, platform, data.palette)
        val monogramText = resolveMonogram(platform)
        val monogramBg = resolveMonogramBg(context, platform, data.palette)
        val tagLabel = resolveTagLabel(context, platform, isYouTubeVideo)
        val defaultBio = resolveDefaultBio(context, platform)
        val resolvedTitle = data.initialTitle ?: handle ?: platform.displayName

        // Layered atmospheric halos so creator screens stay lively even without remote background posts
        container.addView(
            AffiliateUiPrimitives.buildRadialHalo(
                context = context,
                diameterPx = dp(380f),
                color = data.palette.badgeBgColor,
                gravity = Gravity.CENTER
            )
        )
        container.addView(
            AffiliateUiPrimitives.buildRadialHalo(
                context = context,
                diameterPx = dp(240f),
                color = ringColors.first(),
                gravity = Gravity.TOP or Gravity.END,
                alphaValue = 0.22f
            )
        )

        return when (variant) {
            SocialCardVariant.SPOTLIGHT_CREATOR_HERO -> {
                val centerCol = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }

                var thumbImage: ImageView? = null
                var thumbCardReveal: View? = null
                var avatarRingView: View? = null
                var avatarImage: ImageView? = null

                if (isYouTubeVideo) {
                    val (card, img) = buildYouTubeThumbCard(context, data, glassSurface, white, dp(204f), dp)
                    thumbCardReveal = card
                    thumbImage = img
                    centerCol.addView(card)
                } else {
                    val (ring, img) = AffiliateUiPrimitives.buildCircularAvatarRing(
                        context = context,
                        outerSizePx = dp(132f),
                        ringColors = ringColors,
                        monogramText = monogramText,
                        monogramTextColor = white,
                        monogramBgColors = monogramBg
                    )
                    avatarRingView = ring
                    avatarImage = img
                    centerCol.addView(ring)

                    if (handle != null && !handle.equals(resolvedTitle, ignoreCase = true)) {
                        centerCol.addView(
                            AffiliateUiPrimitives.buildPill(
                                context = context,
                                label = handle,
                                bgColor = chipBg,
                                textColor = white,
                                borderColor = pillBorder,
                                textSizeSp = 13f,
                                bold = true
                            ).apply {
                                layoutParams = LinearLayout.LayoutParams(
                                    LinearLayout.LayoutParams.WRAP_CONTENT,
                                    LinearLayout.LayoutParams.WRAP_CONTENT
                                ).apply { topMargin = dp(14f) }
                            }
                        )
                    }
                }
                container.addView(centerCol)

                val scrim = AffiliateUiPrimitives.buildBottomScrim(context, dp(450f))
                container.addView(scrim)

                val overlay = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM
                    )
                }

                // Author mini-row for YouTube videos (shows channel avatar + channel name)
                var authorView: TextView? = null
                if (isYouTubeVideo) {
                    val authorRow = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    val (miniRing, miniAvatar) = AffiliateUiPrimitives.buildCircularAvatarRing(
                        context = context,
                        outerSizePx = dp(40f),
                        ringColors = ringColors,
                        monogramText = monogramText,
                        monogramTextColor = white,
                        monogramBgColors = monogramBg
                    )
                    avatarImage = miniAvatar
                    authorRow.addView(miniRing)

                    val authorText = TextView(context).apply {
                        text = tagLabel
                        setTextColor(white)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { marginStart = dp(10f) }
                    }
                    authorView = authorText
                    authorRow.addView(authorText)
                    overlay.addView(authorRow)
                } else {
                    overlay.addView(buildPlatformTagRow(context, data, tagLabel, white, dp))
                }

                val titleView = AffiliateUiPrimitives.buildTitleText(context, resolvedTitle, 21f, 2).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(10f) }
                }
                overlay.addView(titleView)

                val subtitleView = AffiliateUiPrimitives.buildSubtitleText(context, 13f, 2).apply {
                    text = defaultBio
                    visibility = View.VISIBLE
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(5f) }
                }
                overlay.addView(subtitleView)

                val (galleryRow, galleryImgs) = AffiliateUiPrimitives.buildMediaGalleryStrip(
                    context = context,
                    tileCount = 3,
                    tileHeightDp = 66f,
                    showPlayBadge = isVideoPlatform,
                    accentColor = data.palette.accentEndColor
                )
                galleryRow.layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12f) }
                overlay.addView(galleryRow)

                overlay.addView(
                    buildSocialCta(context, data, cornerRadiusDp = 999f).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(16f) }
                    }
                )
                container.addView(overlay)

                RenderedVariantHandles(
                    productImageView = thumbImage,
                    appIconImageView = avatarImage,
                    titleView = titleView,
                    subtitleView = subtitleView,
                    authorView = authorView,
                    iconRevealView = thumbCardReveal ?: avatarImage,
                    galleryContainer = galleryRow,
                    galleryImageViews = galleryImgs,
                    applyInsets = { top, bottom, left, right, compact ->
                        avatarRingView?.let { resizeSquare(it, dp(if (compact) 86f else 132f)) }
                        thumbCardReveal?.let { cardView ->
                            cardView.layoutParams = (cardView.layoutParams as? LinearLayout.LayoutParams)?.apply {
                                height = dp(if (compact) 132f else 204f)
                            }
                        }
                        centerCol.setPadding(
                            left + dp(20f),
                            top + dp(if (compact) 36f else 56f),
                            right + dp(20f),
                            bottom + dp(if (compact) 150f else 245f)
                        )
                        setScrimHeight(scrim, bottom + dp(if (compact) 260f else 450f))
                        overlay.setPadding(left + dp(20f), dp(20f), right + dp(20f), bottom + dp(if (compact) 16f else 24f))
                    }
                )
            }

            SocialCardVariant.FLOATING_CREATOR_CARD -> {
                val wrapper = FrameLayout(context).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }

                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(dp(20f), dp(22f), dp(20f), dp(20f))
                    elevation = dp(16f).toFloat()
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(28f).toFloat()
                        setColor(glassSurface)
                        setStroke(dp(1f), cardBorder)
                    }
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER
                    )
                }

                var thumbImage: ImageView? = null
                var thumbCardReveal: View? = null
                var avatarRingView: View? = null
                var avatarImage: ImageView? = null
                var authorView: TextView? = null

                if (isYouTubeVideo) {
                    val (tCard, tImg) = buildYouTubeThumbCard(context, data, sheetSurface, white, dp(176f), dp)
                    thumbCardReveal = tCard
                    thumbImage = tImg
                    card.addView(tCard)
                }

                val (ring, img) = AffiliateUiPrimitives.buildCircularAvatarRing(
                    context = context,
                    outerSizePx = dp(if (isYouTubeVideo) 64f else 104f),
                    ringColors = ringColors,
                    monogramText = monogramText,
                    monogramTextColor = white,
                    monogramBgColors = monogramBg
                )
                avatarRingView = ring
                avatarImage = img
                if (isYouTubeVideo) {
                    ring.layoutParams = LinearLayout.LayoutParams(dp(64f), dp(64f)).apply {
                        topMargin = dp(14f)
                    }
                }
                card.addView(ring)

                val badgePill = AffiliateUiPrimitives.buildPill(
                    context = context,
                    label = handle?.takeIf { !isYouTubeVideo } ?: tagLabel,
                    bgColor = data.palette.badgeBgColor,
                    textColor = white,
                    borderColor = data.palette.accentColor,
                    textSizeSp = 11f,
                    bold = true
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(12f) }
                }
                if (isYouTubeVideo) authorView = badgePill
                card.addView(badgePill)

                val titleView = AffiliateUiPrimitives.buildTitleText(
                    context = context,
                    text = resolvedTitle,
                    textSizeSp = 20f,
                    maxLines = 2,
                    gravity = Gravity.CENTER,
                    shadow = false
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(8f) }
                }
                card.addView(titleView)

                val subtitleView = AffiliateUiPrimitives.buildSubtitleText(
                    context = context,
                    textSizeSp = 13f,
                    maxLines = 2,
                    gravity = Gravity.CENTER,
                    shadow = false
                ).apply {
                    text = defaultBio
                    visibility = View.VISIBLE
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(6f) }
                }
                card.addView(subtitleView)

                val (galleryRow, galleryImgs) = AffiliateUiPrimitives.buildMediaGalleryStrip(
                    context = context,
                    tileCount = 3,
                    tileHeightDp = 64f,
                    showPlayBadge = isVideoPlatform,
                    accentColor = data.palette.accentEndColor
                )
                galleryRow.layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(14f) }
                card.addView(galleryRow)

                card.addView(
                    buildSocialCta(context, data, cornerRadiusDp = 999f, minHeightDp = 50f).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(16f) }
                    }
                )
                wrapper.addView(card)
                container.addView(wrapper)

                RenderedVariantHandles(
                    productImageView = thumbImage,
                    appIconImageView = avatarImage,
                    titleView = titleView,
                    subtitleView = subtitleView,
                    authorView = authorView,
                    iconRevealView = thumbCardReveal ?: avatarImage,
                    galleryContainer = galleryRow,
                    galleryImageViews = galleryImgs,
                    applyInsets = { top, bottom, left, right, compact ->
                        resizeSquare(avatarRingView, dp(if (isYouTubeVideo) 54f else if (compact) 72f else 104f))
                        thumbCardReveal?.let { cardView ->
                            cardView.layoutParams = (cardView.layoutParams as? LinearLayout.LayoutParams)?.apply {
                                height = dp(if (compact) 118f else 176f)
                            }
                        }
                        wrapper.setPadding(
                            left + dp(18f),
                            top + dp(if (compact) 46f else 66f),
                            right + dp(18f),
                            bottom + dp(if (compact) 14f else 22f)
                        )
                    }
                )
            }

            SocialCardVariant.CREATOR_SHOWCASE_SHEET -> {
                // Upper showcase: 16:9 YouTube theater card OR subtle brand emblem over post backdrop
                var thumbImage: ImageView? = null
                var thumbCardReveal: View? = null
                val upperStage = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
                if (isYouTubeVideo) {
                    val (tCard, tImg) = buildYouTubeThumbCard(context, data, glassSurface, white, dp(200f), dp)
                    thumbCardReveal = tCard
                    thumbImage = tImg
                    upperStage.addView(tCard)
                } else {
                    upperStage.addView(
                        TextView(context).apply {
                            text = monogramText
                            setTextColor(white)
                            alpha = 0.09f
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 148f)
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            gravity = Gravity.CENTER
                        }
                    )
                }
                container.addView(upperStage)

                val wrapper = FrameLayout(context).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM
                    )
                }

                val card = AffiliateUiPrimitives.buildRoundedLinearCard(
                    context = context,
                    radiusDp = 24f,
                    bgColor = sheetSurface,
                    strokeColor = data.palette.accentColor,
                    elevationDp = 16f
                ).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT
                    )
                }

                // Brand top accent bar
                card.addView(
                    View(context).apply {
                        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, ringColors)
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(4f))
                    }
                )

                val body = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(18f), dp(16f), dp(18f), dp(18f))
                }

                val headRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val (avatarRing, avatarImage) = AffiliateUiPrimitives.buildCircularAvatarRing(
                    context = context,
                    outerSizePx = dp(74f),
                    ringColors = ringColors,
                    monogramText = monogramText,
                    monogramTextColor = white,
                    monogramBgColors = monogramBg
                )
                headRow.addView(avatarRing)

                val col = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = dp(14f)
                    }
                }
                val titleView = AffiliateUiPrimitives.buildTitleText(context, resolvedTitle, 19f, 2, shadow = false)
                col.addView(titleView)

                val authorView = TextView(context).apply {
                    text = handle?.takeIf { !it.equals(resolvedTitle, ignoreCase = true) } ?: tagLabel
                    setTextColor(data.palette.accentEndColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(3f) }
                }
                col.addView(authorView)
                headRow.addView(col)
                body.addView(headRow)

                val subtitleView = AffiliateUiPrimitives.buildSubtitleText(context, 13f, 2, shadow = false).apply {
                    text = defaultBio
                    visibility = View.VISIBLE
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(10f) }
                }
                body.addView(subtitleView)

                val (galleryRow, galleryImgs) = AffiliateUiPrimitives.buildMediaGalleryStrip(
                    context = context,
                    tileCount = 3,
                    tileHeightDp = 64f,
                    showPlayBadge = isVideoPlatform,
                    accentColor = data.palette.accentEndColor
                )
                galleryRow.layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12f) }
                body.addView(galleryRow)

                body.addView(
                    buildSocialCta(context, data, cornerRadiusDp = 14f, minHeightDp = 50f).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(16f) }
                    }
                )
                card.addView(body)
                wrapper.addView(card)
                container.addView(wrapper)

                RenderedVariantHandles(
                    productImageView = thumbImage,
                    appIconImageView = avatarImage,
                    titleView = titleView,
                    subtitleView = subtitleView,
                    authorView = authorView,
                    iconRevealView = thumbCardReveal ?: avatarImage,
                    galleryContainer = galleryRow,
                    galleryImageViews = galleryImgs,
                    applyInsets = { top, bottom, left, right, compact ->
                        resizeSquare(avatarRing, dp(if (compact) 58f else 74f))
                        thumbCardReveal?.let { cardView ->
                            cardView.layoutParams = (cardView.layoutParams as? LinearLayout.LayoutParams)?.apply {
                                height = dp(if (compact) 128f else 200f)
                            }
                        }
                        upperStage.setPadding(
                            left + dp(20f),
                            top + dp(if (compact) 44f else 64f),
                            right + dp(20f),
                            bottom + dp(if (compact) 160f else 280f)
                        )
                        wrapper.setPadding(left + dp(16f), 0, right + dp(16f), bottom + dp(if (compact) 14f else 22f))
                    }
                )
            }

            SocialCardVariant.PLAYABLE_LIKE_BURST -> {
                val centerCol = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }

                var thumbImage: ImageView? = null
                var thumbCardReveal: View? = null
                var avatarRingView: View? = null
                var avatarImage: ImageView? = null

                val statusPill = AffiliateUiPrimitives.buildPill(
                    context = context,
                    label = context.getString(R.string.urlads_playable_like_prompt, 0, 5),
                    bgColor = ContextCompat.getColor(context, R.color.urlads_affiliate_overlay_pill),
                    textColor = white,
                    borderColor = data.palette.accentEndColor,
                    textSizeSp = 12.5f,
                    bold = true
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(16f) }
                }
                centerCol.addView(statusPill)

                if (isYouTubeVideo) {
                    val (tCard, tImg) = buildYouTubeThumbCard(context, data, glassSurface, white, dp(192f), dp)
                    thumbCardReveal = tCard
                    thumbImage = tImg
                    centerCol.addView(tCard)
                } else {
                    val (ring, img) = AffiliateUiPrimitives.buildCircularAvatarRing(
                        context = context,
                        outerSizePx = dp(126f),
                        ringColors = ringColors,
                        monogramText = monogramText,
                        monogramTextColor = white,
                        monogramBgColors = monogramBg
                    )
                    avatarRingView = ring
                    avatarImage = img
                    centerCol.addView(ring)
                }
                container.addView(centerCol)

                var ctaButton: TextView? = null
                val burstSymbols = when (platform) {
                    AffiliatePlatform.YOUTUBE -> listOf("▶", "❤️", "🔥", "⭐")
                    AffiliatePlatform.TIKTOK_ACCOUNT -> listOf("♪", "❤️", "🔥", "✨")
                    AffiliatePlatform.INSTAGRAM -> listOf("❤️", "🔥", "😍", "✨")
                    AffiliatePlatform.X -> listOf("⚡", "❤️", "🔁", "✨")
                    else -> listOf("✨", "⭐", "❤️", "🔥")
                }
                val burstCanvas = ReactionBurstCanvasView(context).apply {
                    configure(
                        symbols = burstSymbols,
                        goal = 5,
                        onTapCount = { count, goal ->
                            val bounceTarget = avatarRingView ?: thumbCardReveal
                            bounceTarget?.let { v ->
                                v.animate().scaleX(1.08f).scaleY(1.08f).setDuration(90L).withEndAction {
                                    v.animate().scaleX(1f).scaleY(1f).setDuration(120L).start()
                                }.start()
                            }
                            if (count >= goal) {
                                statusPill.text = context.getString(R.string.urlads_playable_like_done)
                                ctaButton?.let { btn ->
                                    btn.animate().scaleX(1.04f).scaleY(1.04f).setDuration(160L).withEndAction {
                                        btn.animate().scaleX(1f).scaleY(1f).setDuration(160L).start()
                                    }.start()
                                }
                            } else {
                                statusPill.text = context.getString(R.string.urlads_playable_like_prompt, count, goal)
                            }
                        }
                    )
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
                container.addView(burstCanvas)

                val scrim = AffiliateUiPrimitives.buildBottomScrim(context, dp(420f))
                container.addView(scrim)

                val overlay = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM
                    )
                }

                overlay.addView(buildPlatformTagRow(context, data, tagLabel, white, dp))

                val titleView = AffiliateUiPrimitives.buildTitleText(context, resolvedTitle, 21f, 2).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(10f) }
                }
                overlay.addView(titleView)

                val subtitleView = AffiliateUiPrimitives.buildSubtitleText(context, 13f, 2).apply {
                    text = defaultBio
                    visibility = View.VISIBLE
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(5f) }
                }
                overlay.addView(subtitleView)

                val (galleryRow, galleryImgs) = AffiliateUiPrimitives.buildMediaGalleryStrip(
                    context = context,
                    tileCount = 3,
                    tileHeightDp = 62f,
                    showPlayBadge = isVideoPlatform,
                    accentColor = data.palette.accentEndColor
                )
                galleryRow.layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10f) }
                overlay.addView(galleryRow)

                val cta = buildSocialCta(context, data, cornerRadiusDp = 999f).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(16f) }
                }
                ctaButton = cta
                overlay.addView(cta)
                container.addView(overlay)

                RenderedVariantHandles(
                    productImageView = thumbImage,
                    appIconImageView = avatarImage,
                    titleView = titleView,
                    subtitleView = subtitleView,
                    iconRevealView = thumbCardReveal ?: avatarImage,
                    galleryContainer = galleryRow,
                    galleryImageViews = galleryImgs,
                    isPlayable = true,
                    onRelease = { burstCanvas.release() },
                    applyInsets = { top, bottom, left, right, compact ->
                        avatarRingView?.let { resizeSquare(it, dp(if (compact) 84f else 126f)) }
                        thumbCardReveal?.let { cardView ->
                            cardView.layoutParams = (cardView.layoutParams as? LinearLayout.LayoutParams)?.apply {
                                height = dp(if (compact) 128f else 192f)
                            }
                        }
                        centerCol.setPadding(
                            left + dp(20f),
                            top + dp(if (compact) 44f else 64f),
                            right + dp(20f),
                            bottom + dp(if (compact) 150f else 250f)
                        )
                        setScrimHeight(scrim, bottom + dp(if (compact) 250f else 420f))
                        overlay.setPadding(left + dp(20f), dp(20f), right + dp(20f), bottom + dp(if (compact) 16f else 24f))
                    }
                )
            }

            SocialCardVariant.PLAYABLE_QUIZ_POLL -> {
                val wrapper = FrameLayout(context).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }

                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(dp(20f), dp(22f), dp(20f), dp(20f))
                    elevation = dp(16f).toFloat()
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(26f).toFloat()
                        setColor(sheetSurface)
                        setStroke(dp(1.2f), data.palette.accentColor)
                    }
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER
                    )
                }

                var thumbImage: ImageView? = null
                var thumbCardReveal: View? = null
                if (isYouTubeVideo) {
                    val (tCard, tImg) = buildYouTubeThumbCard(context, data, glassSurface, white, dp(160f), dp)
                    thumbCardReveal = tCard
                    thumbImage = tImg
                    card.addView(tCard)
                }

                val headRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { if (isYouTubeVideo) topMargin = dp(14f) }
                }
                val (avatarRing, avatarImage) = AffiliateUiPrimitives.buildCircularAvatarRing(
                    context = context,
                    outerSizePx = dp(64f),
                    ringColors = ringColors,
                    monogramText = monogramText,
                    monogramTextColor = white,
                    monogramBgColors = monogramBg
                )
                headRow.addView(avatarRing)

                val col = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = dp(12f)
                    }
                }
                val titleView = AffiliateUiPrimitives.buildTitleText(context, resolvedTitle, 18.5f, 2, shadow = false)
                col.addView(titleView)

                val authorView = TextView(context).apply {
                    text = handle?.takeIf { !it.equals(resolvedTitle, ignoreCase = true) } ?: tagLabel
                    setTextColor(data.palette.accentEndColor)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(2f) }
                }
                col.addView(authorView)
                headRow.addView(col)
                card.addView(headRow)

                val subtitleView = AffiliateUiPrimitives.buildSubtitleText(context, 12.5f, 2, shadow = false).apply {
                    text = defaultBio
                    visibility = View.VISIBLE
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(10f) }
                }
                card.addView(subtitleView)

                val questionText = TextView(context).apply {
                    text = context.getString(R.string.urlads_playable_poll_question)
                    setTextColor(white)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(14f) }
                }
                card.addView(questionText)

                var voted = false
                var ctaButton: TextView? = null
                val optABtn = buildPollOptionButton(
                    context = context,
                    label = context.getString(R.string.urlads_playable_poll_opt_a),
                    bgColor = chipBg,
                    borderColor = pillBorder,
                    textColor = white,
                    dp = dp
                )
                val optBBtn = buildPollOptionButton(
                    context = context,
                    label = context.getString(R.string.urlads_playable_poll_opt_b),
                    bgColor = chipBg,
                    borderColor = pillBorder,
                    textColor = white,
                    dp = dp
                )

                fun submitVote(choseA: Boolean) {
                    if (voted) return
                    voted = true
                    val pctA = if (choseA) 84 else 62
                    val pctB = 100 - pctA
                    questionText.text = context.getString(R.string.urlads_playable_poll_thanks)
                    optABtn.text = context.getString(R.string.urlads_playable_poll_result_a, pctA)
                    optBBtn.text = context.getString(R.string.urlads_playable_poll_result_b, pctB)
                    val selectedBtn = if (choseA) optABtn else optBBtn
                    selectedBtn.background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(12f).toFloat()
                        setColor(data.palette.badgeBgColor)
                        setStroke(dp(1.5f), data.palette.accentEndColor)
                    }
                    ctaButton?.let { btn ->
                        btn.animate().scaleX(1.04f).scaleY(1.04f).setDuration(180L).withEndAction {
                            btn.animate().scaleX(1f).scaleY(1f).setDuration(180L).start()
                        }.start()
                    }
                }

                optABtn.setOnClickListener { submitVote(choseA = true) }
                optBBtn.setOnClickListener { submitVote(choseA = false) }
                card.addView(optABtn)
                card.addView(optBBtn)

                val (galleryRow, galleryImgs) = AffiliateUiPrimitives.buildMediaGalleryStrip(
                    context = context,
                    tileCount = 3,
                    tileHeightDp = 60f,
                    showPlayBadge = isVideoPlatform,
                    accentColor = data.palette.accentEndColor
                )
                galleryRow.layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12f) }
                card.addView(galleryRow)

                val cta = buildSocialCta(context, data, cornerRadiusDp = 999f, minHeightDp = 50f).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(16f) }
                }
                ctaButton = cta
                card.addView(cta)
                wrapper.addView(card)
                container.addView(wrapper)

                RenderedVariantHandles(
                    productImageView = thumbImage,
                    appIconImageView = avatarImage,
                    titleView = titleView,
                    subtitleView = subtitleView,
                    authorView = authorView,
                    iconRevealView = thumbCardReveal ?: avatarImage,
                    galleryContainer = galleryRow,
                    galleryImageViews = galleryImgs,
                    isPlayable = true,
                    applyInsets = { top, bottom, left, right, compact ->
                        resizeSquare(avatarRing, dp(if (compact) 52f else 64f))
                        thumbCardReveal?.let { cardView ->
                            cardView.layoutParams = (cardView.layoutParams as? LinearLayout.LayoutParams)?.apply {
                                height = dp(if (compact) 110f else 160f)
                            }
                        }
                        wrapper.setPadding(
                            left + dp(18f),
                            top + dp(if (compact) 46f else 66f),
                            right + dp(18f),
                            bottom + dp(if (compact) 14f else 22f)
                        )
                    }
                )
            }
        }
    }

    private fun buildPollOptionButton(
        context: Context,
        label: String,
        bgColor: Int,
        borderColor: Int,
        textColor: Int,
        dp: (Float) -> Int
    ): TextView = TextView(context).apply {
        text = label
        setTextColor(textColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        gravity = Gravity.CENTER_VERTICAL or Gravity.START
        minHeight = dp(44f)
        setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
        isClickable = true
        isFocusable = true
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(12f).toFloat()
            setColor(bgColor)
            setStroke(dp(1f), borderColor)
        }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(8f) }
    }

    private fun buildYouTubeThumbCard(
        context: Context,
        data: AffiliateBindData,
        bgColor: Int,
        white: Int,
        heightPx: Int,
        dp: (Float) -> Int
    ): Pair<LinearLayout, ImageView> {
        val card = AffiliateUiPrimitives.buildRoundedLinearCard(
            context = context,
            radiusDp = 18f,
            bgColor = bgColor,
            strokeColor = ContextCompat.getColor(context, R.color.urlads_affiliate_frame_border),
            elevationDp = 14f
        ).apply {
            visibility = View.GONE
            alpha = 0f
            scaleX = 0.94f
            scaleY = 0.94f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                heightPx
            )
        }
        val frame = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        }
        val img = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        frame.addView(img)
        frame.addView(
            TextView(context).apply {
                text = "▶"
                setTextColor(white)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                gravity = Gravity.CENTER
                elevation = dp(8f).toFloat()
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(12f).toFloat()
                    setColor(data.palette.accentColor)
                }
                layoutParams = FrameLayout.LayoutParams(dp(58f), dp(40f), Gravity.CENTER)
            }
        )
        card.addView(frame)
        return card to img
    }

    private fun buildPlatformTagRow(
        context: Context,
        data: AffiliateBindData,
        tagLabel: String,
        white: Int,
        dp: (Float) -> Int
    ): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(
            AffiliateUiPrimitives.buildDotBadge(
                context = context,
                label = tagLabel,
                dotColor = data.palette.accentEndColor,
                bgColor = data.palette.badgeBgColor,
                borderColor = data.palette.accentColor
            )
        )
        if (data.formattedPrice != null) {
            addView(
                AffiliateUiPrimitives.buildPill(
                    context = context,
                    label = data.formattedPrice,
                    bgColor = data.palette.accentColor,
                    textColor = white,
                    textSizeSp = 11f,
                    bold = true
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = dp(8f) }
                }
            )
        }
    }

    private fun buildSocialCta(
        context: Context,
        data: AffiliateBindData,
        cornerRadiusDp: Float,
        minHeightDp: Float = 54f
    ): TextView = AffiliateUiPrimitives.buildGradientCtaButton(
        context = context,
        label = data.ctaLabel,
        startColor = data.palette.accentColor,
        endColor = data.palette.accentEndColor,
        pressedColor = data.palette.accentPressedColor,
        textColor = data.palette.ctaTextColor,
        cornerRadiusDp = cornerRadiusDp,
        minHeightDp = minHeightDp,
        onClick = { data.onCtaClicked(data.destinationUrl) }
    )

    private fun resolveRingColors(
        context: Context,
        platform: AffiliatePlatform,
        palette: PlatformPalette
    ): IntArray = when (platform) {
        AffiliatePlatform.INSTAGRAM -> intArrayOf(
            ContextCompat.getColor(context, R.color.urlads_affiliate_instagram_accent_end),
            ContextCompat.getColor(context, R.color.urlads_affiliate_instagram_accent),
            ContextCompat.getColor(context, R.color.urlads_affiliate_instagram_purple)
        )
        AffiliatePlatform.TIKTOK_ACCOUNT -> intArrayOf(
            ContextCompat.getColor(context, R.color.urlads_affiliate_tiktok_cyan),
            palette.accentColor
        )
        AffiliatePlatform.X -> intArrayOf(
            ContextCompat.getColor(context, R.color.urlads_on_dark_primary),
            ContextCompat.getColor(context, R.color.urlads_pill_border)
        )
        else -> intArrayOf(palette.accentColor, palette.accentEndColor)
    }

    private fun resolveMonogram(platform: AffiliatePlatform): String = when (platform) {
        AffiliatePlatform.YOUTUBE -> "▶"
        AffiliatePlatform.TIKTOK_ACCOUNT -> "♪"
        AffiliatePlatform.INSTAGRAM -> "IG"
        AffiliatePlatform.X -> "𝕏"
        AffiliatePlatform.LYNK_ID -> "L"
        else -> "★"
    }

    private fun resolveMonogramBg(
        context: Context,
        platform: AffiliatePlatform,
        palette: PlatformPalette
    ): IntArray = when (platform) {
        AffiliatePlatform.X -> intArrayOf(
            ContextCompat.getColor(context, R.color.urlads_affiliate_x_hero_end),
            ContextCompat.getColor(context, R.color.urlads_affiliate_x_hero_start)
        )
        AffiliatePlatform.INSTAGRAM -> intArrayOf(
            ContextCompat.getColor(context, R.color.urlads_affiliate_instagram_purple),
            ContextCompat.getColor(context, R.color.urlads_affiliate_instagram_accent)
        )
        else -> intArrayOf(palette.accentColor, palette.accentEndColor)
    }

    private fun resolveTagLabel(
        context: Context,
        platform: AffiliatePlatform,
        isYouTubeVideo: Boolean
    ): String = when (platform) {
        AffiliatePlatform.YOUTUBE -> context.getString(
            if (isYouTubeVideo) R.string.urlads_social_youtube_video_tag
            else R.string.urlads_social_youtube_channel_tag
        )
        AffiliatePlatform.TIKTOK_ACCOUNT -> context.getString(R.string.urlads_social_tiktok_tag)
        AffiliatePlatform.INSTAGRAM -> context.getString(R.string.urlads_social_instagram_tag)
        AffiliatePlatform.X -> context.getString(R.string.urlads_social_x_tag)
        AffiliatePlatform.LYNK_ID -> context.getString(R.string.urlads_social_lynkid_tag)
        else -> platform.badgeLabel
    }

    private fun resolveDefaultBio(context: Context, platform: AffiliatePlatform): String = when (platform) {
        AffiliatePlatform.YOUTUBE -> context.getString(R.string.urlads_social_default_bio_youtube)
        AffiliatePlatform.TIKTOK_ACCOUNT -> context.getString(R.string.urlads_social_default_bio_tiktok)
        AffiliatePlatform.INSTAGRAM -> context.getString(R.string.urlads_social_default_bio_instagram)
        AffiliatePlatform.X -> context.getString(R.string.urlads_social_default_bio_x)
        AffiliatePlatform.LYNK_ID -> context.getString(R.string.urlads_social_default_bio_lynkid)
        else -> context.getString(R.string.urlads_affiliate_default_title)
    }

    private fun resizeSquare(view: View, sizePx: Int) {
        view.layoutParams = view.layoutParams?.apply {
            width = sizePx
            height = sizePx
        }
    }

    private fun setScrimHeight(scrim: View, heightPx: Int) {
        scrim.layoutParams = (scrim.layoutParams as? FrameLayout.LayoutParams)?.apply {
            height = heightPx
        }
    }
}
