package com.frogobox.urlads.internal.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import com.frogobox.urlads.R
import com.frogobox.urlads.model.UrlAdsConfig

/**
 * Card for ads with a TikTok video. The player and the product details sit next to each other,
 * so nothing covers TikTok's player.
 */
internal object TikTokVideoCardRenderer {

    fun render(
        context: Context,
        container: FrameLayout,
        data: AffiliateBindData,
        videoId: String,
        config: UrlAdsConfig
    ): RenderedVariantHandles {
        val dp = { value: Float -> AffiliateUiPrimitives.dpToPx(context, value) }
        val matchParent = FrameLayout.LayoutParams.MATCH_PARENT
        val wrapContent = FrameLayout.LayoutParams.WRAP_CONTENT

        // Shown while the player loads, and instead of it when the video cannot be played
        val placeholder = AffiliateUiPrimitives.buildPlaceholder(context, data.platform, data.palette)
        val fallbackImage = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            alpha = 0f
            layoutParams = FrameLayout.LayoutParams(matchParent, matchParent)
        }
        val stage = FrameLayout(context).apply {
            addView(placeholder)
            addView(fallbackImage)
        }
        val player: WebView? = TikTokEmbedPlayer.createView(context, videoId, config, data.onCtaClicked)
        player?.let { stage.addView(it, FrameLayout.LayoutParams(matchParent, matchParent)) }

        val titleView = AffiliateUiPrimitives.buildTitleText(
            context = context,
            text = data.initialTitle ?: context.getString(R.string.urlads_affiliate_default_title),
            textSizeSp = 17.5f,
            maxLines = 2,
            shadow = false
        )
        val details = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            addView(titleView)
        }
        if (data.formattedPrice != null) {
            details.addView(
                AffiliateUiPrimitives.buildPriceText(
                    context = context,
                    formattedPrice = data.formattedPrice,
                    color = data.palette.accentEndColor,
                    textSizeSp = 24f,
                    shadow = false
                ),
                LinearLayout.LayoutParams(matchParent, wrapContent).apply { topMargin = dp(6f) }
            )
        }
        val metaLine = listOfNotNull(
            data.soldText?.let { context.getString(R.string.urlads_affiliate_sold_format, it) },
            data.shopText?.let { context.getString(R.string.urlads_affiliate_shop_format, it) }
        ).joinToString("  •  ")
        if (metaLine.isNotEmpty()) {
            details.addView(
                AffiliateUiPrimitives.buildSubtitleText(context, 12.5f, 1, shadow = false).apply {
                    text = metaLine
                    visibility = View.VISIBLE
                },
                LinearLayout.LayoutParams(matchParent, wrapContent).apply { topMargin = dp(4f) }
            )
        }
        details.addView(
            AffiliateUiPrimitives.buildGradientCtaButton(
                context = context,
                label = data.ctaLabel,
                startColor = data.palette.accentColor,
                endColor = data.palette.accentEndColor,
                pressedColor = data.palette.accentPressedColor,
                textColor = data.palette.ctaTextColor,
                minHeightDp = 52f,
                onClick = { data.onCtaClicked(data.destinationUrl) }
            ),
            LinearLayout.LayoutParams(matchParent, wrapContent).apply { topMargin = dp(14f) }
        )

        val root = LinearLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(matchParent, matchParent)
            setBackgroundColor(ContextCompat.getColor(context, R.color.urlads_backdrop_canvas))
            addView(stage)
            addView(details)
        }
        container.addView(root)

        return RenderedVariantHandles(
            productImageView = fallbackImage,
            titleView = titleView,
            placeholderView = placeholder,
            onHostResume = { player?.onResume() },
            onHostPause = { player?.onPause() },
            onRelease = { player?.let(TikTokEmbedPlayer::release) },
            applyInsets = { top, bottom, left, right, compact ->
                // Landscape phones are too short for a stacked layout
                root.orientation = if (compact) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
                stage.layoutParams = if (compact) {
                    LinearLayout.LayoutParams(0, matchParent, 1f)
                } else {
                    LinearLayout.LayoutParams(matchParent, 0, 1f)
                }
                details.layoutParams = if (compact) {
                    LinearLayout.LayoutParams(0, matchParent, 1f)
                } else {
                    LinearLayout.LayoutParams(matchParent, wrapContent)
                }
                root.setPadding(left, top + dp(if (compact) 56f else 68f), right, bottom)
                details.setPadding(dp(20f), dp(14f), dp(20f), dp(if (compact) 12f else 20f))
            }
        )
    }
}
