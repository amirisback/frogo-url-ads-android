package com.frogobox.urlads.internal.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.VideoView
import androidx.core.content.ContextCompat
import com.frogobox.urlads.R
import com.frogobox.urlads.model.AffiliatePlatform

/**
 * Renders 5 curated full-screen edge-to-edge UI variations for Shopee / marketplace ads
 * (3 editorial + 2 playable):
 * 1. [ShopeeCardVariant.FULLBLEED_SCRIM]
 * 2. [ShopeeCardVariant.FLOATING_GLASS_CARD]
 * 3. [ShopeeCardVariant.SPLIT_DOCK_COMPACT]
 * 4. [ShopeeCardVariant.PLAYABLE_SCRATCH_REVEAL]
 * 5. [ShopeeCardVariant.PLAYABLE_GIFT_PICKER]
 */
internal object ShopeeVariantRenderer {

    fun render(
        context: Context,
        container: FrameLayout,
        variant: ShopeeCardVariant,
        data: AffiliateBindData
    ): RenderedVariantHandles {
        val dp = { value: Float -> AffiliateUiPrimitives.dpToPx(context, value) }

        container.addView(
            AffiliateUiPrimitives.buildRadialHalo(
                context = context,
                diameterPx = dp(340f),
                color = data.palette.badgeBgColor
            )
        )

        val placeholder = AffiliateUiPrimitives.buildPlaceholder(context, data.platform, data.palette)
        container.addView(placeholder)

        // Full-screen edge-to-edge product photo
        val fullScreenImage = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = View.GONE
            alpha = 0f
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        container.addView(fullScreenImage)

        val videoView = VideoView(context).apply {
            visibility = View.GONE
            alpha = 0f
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        }
        container.addView(videoView)

        val resolvedTitle = data.initialTitle ?: context.getString(R.string.urlads_affiliate_default_title)
        val white = ContextCompat.getColor(context, R.color.urlads_on_dark_primary)
        val secondary = ContextCompat.getColor(context, R.color.urlads_on_dark_secondary)
        val overlayPillBg = ContextCompat.getColor(context, R.color.urlads_affiliate_overlay_pill)
        val pillBorder = ContextCompat.getColor(context, R.color.urlads_pill_border)
        val glassSurface = ContextCompat.getColor(context, R.color.urlads_affiliate_glass_surface)
        val cardBorder = ContextCompat.getColor(context, R.color.urlads_affiliate_card_border)
        val priceColor = if (data.platform == AffiliatePlatform.OTHER) white else data.palette.accentEndColor

        return when (variant) {
            ShopeeCardVariant.FULLBLEED_SCRIM -> {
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

                if (data.soldText != null) {
                    overlay.addView(
                        AffiliateUiPrimitives.buildPill(
                            context = context,
                            label = context.getString(R.string.urlads_affiliate_sold_format, data.soldText),
                            bgColor = overlayPillBg,
                            textColor = white,
                            borderColor = pillBorder
                        ).apply {
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            )
                        }
                    )
                }

                val titleView = AffiliateUiPrimitives.buildTitleText(context, resolvedTitle, 19f, 3).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(10f) }
                }
                overlay.addView(titleView)

                addPriceShopRow(context, overlay, data, priceColor, overlayPillBg, pillBorder, 28f, dp(10f))

                overlay.addView(
                    buildPrimaryGradientCta(context, data, cornerRadiusDp = 999f).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(18f) }
                    }
                )
                container.addView(overlay)

                RenderedVariantHandles(
                    productImageView = fullScreenImage,
                    videoView = videoView,
                    titleView = titleView,
                    placeholderView = placeholder,
                    applyInsets = { top, bottom, left, right, compact ->
                        padPlaceholder(placeholder, top, bottom, left, right, compact, dp)
                        AffiliateUiPrimitives.setScrimHeight(scrim, bottom + dp(if (compact) 250f else 420f))
                        overlay.setPadding(left + dp(20f), dp(24f), right + dp(20f), bottom + dp(if (compact) 16f else 24f))
                    }
                )
            }

            ShopeeCardVariant.FLOATING_GLASS_CARD -> {
                val scrim = AffiliateUiPrimitives.buildBottomScrim(
                    context = context,
                    heightPx = dp(340f),
                    colors = intArrayOf(0x000B0D12, 0x660B0D12, 0xB80B0D12.toInt())
                )
                container.addView(scrim)

                val cardWrapper = FrameLayout(context).apply {
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM
                    )
                }
                val glassCard = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(18f), dp(18f), dp(18f), dp(18f))
                    elevation = dp(12f).toFloat()
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(24f).toFloat()
                        setColor(glassSurface)
                        setStroke(dp(1f), cardBorder)
                    }
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT
                    )
                }

                if (data.formattedPrice != null || data.soldText != null) {
                    val topRow = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    if (data.formattedPrice != null) {
                        topRow.addView(
                            AffiliateUiPrimitives.buildPriceText(context, data.formattedPrice, priceColor, 26f, shadow = false).apply {
                                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                            }
                        )
                    }
                    if (data.soldText != null) {
                        topRow.addView(
                            AffiliateUiPrimitives.buildPill(
                                context = context,
                                label = context.getString(R.string.urlads_affiliate_sold_format, data.soldText),
                                bgColor = data.palette.badgeBgColor,
                                textColor = white,
                                borderColor = data.palette.accentColor
                            )
                        )
                    }
                    glassCard.addView(topRow)
                }

                val titleView = AffiliateUiPrimitives.buildTitleText(context, resolvedTitle, 17.5f, 2, shadow = false).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(8f) }
                }
                glassCard.addView(titleView)

                if (data.shopText != null) {
                    glassCard.addView(
                        TextView(context).apply {
                            text = context.getString(R.string.urlads_affiliate_shop_format, data.shopText)
                            setTextColor(secondary)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(4f) }
                        }
                    )
                }

                glassCard.addView(
                    buildPrimaryGradientCta(context, data, cornerRadiusDp = 16f, minHeightDp = 52f).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(14f) }
                    }
                )
                cardWrapper.addView(glassCard)
                container.addView(cardWrapper)

                RenderedVariantHandles(
                    productImageView = fullScreenImage,
                    videoView = videoView,
                    titleView = titleView,
                    placeholderView = placeholder,
                    applyInsets = { top, bottom, left, right, compact ->
                        padPlaceholder(placeholder, top, bottom, left, right, compact, dp)
                        AffiliateUiPrimitives.setScrimHeight(scrim, bottom + dp(if (compact) 220f else 340f))
                        cardWrapper.setPadding(left + dp(16f), 0, right + dp(16f), bottom + dp(if (compact) 14f else 20f))
                    }
                )
            }

            ShopeeCardVariant.SPLIT_DOCK_COMPACT -> {
                val scrim = AffiliateUiPrimitives.buildBottomScrim(
                    context = context,
                    heightPx = dp(300f),
                    colors = intArrayOf(0x000B0D12, 0x800B0D12.toInt(), 0xE60B0D12.toInt(), 0xFA0B0D12.toInt())
                )
                container.addView(scrim)

                val overlay = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM
                    )
                }

                val titleView = AffiliateUiPrimitives.buildTitleText(context, resolvedTitle, 17f, 2).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                overlay.addView(titleView)

                val metaLine = buildBulletMeta(context, soldText = data.soldText, shopText = data.shopText)
                if (metaLine != null) {
                    overlay.addView(
                        TextView(context).apply {
                            text = metaLine
                            setTextColor(secondary)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(4f) }
                        }
                    )
                }

                val actionRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(14f) }
                }

                if (data.formattedPrice != null) {
                    actionRow.addView(
                        AffiliateUiPrimitives.buildPriceText(context, data.formattedPrice, priceColor, 26f).apply {
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { marginEnd = dp(14f) }
                        }
                    )
                }

                actionRow.addView(
                    buildPrimaryGradientCta(context, data, cornerRadiusDp = 999f, minHeightDp = 50f).apply {
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                )
                overlay.addView(actionRow)
                container.addView(overlay)

                RenderedVariantHandles(
                    productImageView = fullScreenImage,
                    videoView = videoView,
                    titleView = titleView,
                    placeholderView = placeholder,
                    applyInsets = { top, bottom, left, right, compact ->
                        padPlaceholder(placeholder, top, bottom, left, right, compact, dp)
                        AffiliateUiPrimitives.setScrimHeight(scrim, bottom + dp(if (compact) 210f else 300f))
                        overlay.setPadding(left + dp(20f), dp(18f), right + dp(20f), bottom + dp(if (compact) 16f else 24f))
                    }
                )
            }

            ShopeeCardVariant.PLAYABLE_SCRATCH_REVEAL -> {
                val scrim = AffiliateUiPrimitives.buildBottomScrim(context, dp(420f))
                container.addView(scrim)

                var statusPill: TextView? = null
                var revealAllButton: TextView? = null
                var ctaButton: TextView? = null

                val scratchOverlay = ScratchRevealOverlayView(context).apply {
                    configure(
                        startColor = data.palette.heroEndColor,
                        endColor = data.palette.heroStartColor,
                        onProgress = { pct ->
                            if (pct in 1..99) {
                                statusPill?.text = context.getString(R.string.urlads_playable_scratch_progress, pct)
                            }
                        },
                        onUnlocked = {
                            statusPill?.text = context.getString(R.string.urlads_playable_scratch_unlocked)
                            revealAllButton?.visibility = View.GONE
                            ctaButton?.let { btn ->
                                btn.animate().scaleX(1.04f).scaleY(1.04f).setDuration(180L).withEndAction {
                                    btn.animate().scaleX(1f).scaleY(1f).setDuration(180L).start()
                                }.start()
                            }
                        }
                    )
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
                container.addView(scratchOverlay)

                // Top floating playable prompt bar below top chrome
                val promptRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    )
                }
                val promptPill = AffiliateUiPrimitives.buildPill(
                    context = context,
                    label = context.getString(R.string.urlads_playable_scratch_prompt),
                    bgColor = overlayPillBg,
                    textColor = white,
                    borderColor = data.palette.accentEndColor,
                    textSizeSp = 12f,
                    bold = true
                )
                statusPill = promptPill
                promptRow.addView(promptPill)

                val skipScratch = AffiliateUiPrimitives.buildPill(
                    context = context,
                    label = context.getString(R.string.urlads_playable_scratch_reveal_all),
                    bgColor = data.palette.accentColor,
                    textColor = white,
                    textSizeSp = 11.5f,
                    bold = true
                ).apply {
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { scratchOverlay.revealImmediately() }
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = dp(8f) }
                }
                revealAllButton = skipScratch
                promptRow.addView(skipScratch)
                container.addView(promptRow)

                val overlay = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM
                    )
                }

                val titleView = AffiliateUiPrimitives.buildTitleText(context, resolvedTitle, 18.5f, 2)
                overlay.addView(titleView)

                addPriceShopRow(context, overlay, data, priceColor, overlayPillBg, pillBorder, 28f, dp(8f))

                val cta = buildPrimaryGradientCta(context, data, cornerRadiusDp = 999f).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(16f) }
                }
                ctaButton = cta
                overlay.addView(cta)
                container.addView(overlay)

                RenderedVariantHandles(
                    productImageView = fullScreenImage,
                    videoView = videoView,
                    titleView = titleView,
                    placeholderView = placeholder,
                    isPlayable = true,
                    onRelease = { scratchOverlay.release() },
                    applyInsets = { top, bottom, left, right, compact ->
                        padPlaceholder(placeholder, top, bottom, left, right, compact, dp)
                        promptRow.setPadding(left + dp(16f), top + dp(if (compact) 52f else 70f), right + dp(16f), 0)
                        AffiliateUiPrimitives.setScrimHeight(scrim, bottom + dp(if (compact) 250f else 420f))
                        overlay.setPadding(left + dp(20f), dp(20f), right + dp(20f), bottom + dp(if (compact) 16f else 24f))
                    }
                )
            }

            ShopeeCardVariant.PLAYABLE_GIFT_PICKER -> {
                val veil = View(context).apply {
                    setBackgroundColor(0x990B0D12.toInt())
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
                container.addView(veil)

                val scrim = AffiliateUiPrimitives.buildBottomScrim(context, dp(420f))
                container.addView(scrim)

                // Interactive 3-box mystery promo picker centered over the full-screen product photo
                val pickerStage = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }

                val promptPill = AffiliateUiPrimitives.buildPill(
                    context = context,
                    label = context.getString(R.string.urlads_playable_gift_prompt),
                    bgColor = overlayPillBg,
                    textColor = white,
                    borderColor = data.palette.accentEndColor,
                    textSizeSp = 12.5f,
                    bold = true
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                pickerStage.addView(promptPill)

                val boxesRow = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(18f) }
                }

                var picked = false
                var ctaButton: TextView? = null
                val boxViews = ArrayList<LinearLayout>(3)
                val emojis = listOf("🎁", "🛍️", "✨")
                val boxLabel = context.getString(R.string.urlads_playable_gift_box_label)

                for (i in 0 until 3) {
                    val box = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        setPadding(dp(10f), dp(18f), dp(10f), dp(16f))
                        elevation = dp(10f).toFloat()
                        isClickable = true
                        isFocusable = true
                        background = GradientDrawable(
                            GradientDrawable.Orientation.TL_BR,
                            intArrayOf(glassSurface, data.palette.heroEndColor)
                        ).apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = dp(20f).toFloat()
                            setStroke(dp(1.5f), data.palette.accentEndColor)
                        }
                        layoutParams = LinearLayout.LayoutParams(0, dp(112f), 1f).apply {
                            if (i > 0) marginStart = dp(10f)
                        }
                    }
                    box.addView(
                        TextView(context).apply {
                            text = emojis[i]
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
                            gravity = Gravity.CENTER
                        }
                    )
                    box.addView(
                        TextView(context).apply {
                            text = boxLabel
                            setTextColor(white)
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            gravity = Gravity.CENTER
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { topMargin = dp(6f) }
                        }
                    )
                    box.setOnClickListener {
                        if (picked) return@setOnClickListener
                        picked = true
                        promptPill.text = context.getString(R.string.urlads_playable_gift_unlocked)
                        veil.animate().alpha(0.15f).setDuration(300L).start()
                        boxViews.forEachIndexed { idx, other ->
                            if (idx == i) {
                                other.animate().scaleX(1.12f).scaleY(1.12f).setDuration(180L).withEndAction {
                                    other.animate().alpha(0f).scaleX(1.25f).scaleY(1.25f).setDuration(240L).withEndAction {
                                        boxesRow.visibility = View.GONE
                                    }.start()
                                }.start()
                            } else {
                                other.animate().alpha(0f).scaleX(0.85f).scaleY(0.85f).setDuration(220L).start()
                            }
                        }
                        ctaButton?.let { btn ->
                            btn.animate().scaleX(1.05f).scaleY(1.05f).setDuration(180L).withEndAction {
                                btn.animate().scaleX(1f).scaleY(1f).setDuration(180L).start()
                            }.start()
                        }
                    }
                    boxViews.add(box)
                    boxesRow.addView(box)
                }
                pickerStage.addView(boxesRow)
                container.addView(pickerStage)

                val overlay = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM
                    )
                }

                val titleView = AffiliateUiPrimitives.buildTitleText(context, resolvedTitle, 18.5f, 2)
                overlay.addView(titleView)

                addPriceShopRow(context, overlay, data, priceColor, overlayPillBg, pillBorder, 28f, dp(8f))

                val cta = buildPrimaryGradientCta(context, data, cornerRadiusDp = 999f).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(16f) }
                }
                ctaButton = cta
                overlay.addView(cta)
                container.addView(overlay)

                RenderedVariantHandles(
                    productImageView = fullScreenImage,
                    videoView = videoView,
                    titleView = titleView,
                    placeholderView = placeholder,
                    isPlayable = true,
                    onRelease = {
                        veil.animate().cancel()
                        boxViews.forEach { it.animate().cancel() }
                    },
                    applyInsets = { top, bottom, left, right, compact ->
                        padPlaceholder(placeholder, top, bottom, left, right, compact, dp)
                        pickerStage.setPadding(
                            left + dp(20f),
                            top + dp(if (compact) 48f else 68f),
                            right + dp(20f),
                            bottom + dp(if (compact) 150f else 235f)
                        )
                        AffiliateUiPrimitives.setScrimHeight(scrim, bottom + dp(if (compact) 250f else 420f))
                        overlay.setPadding(left + dp(20f), dp(20f), right + dp(20f), bottom + dp(if (compact) 16f else 24f))
                    }
                )
            }
        }
    }

    private fun buildPrimaryGradientCta(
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

    private fun addPriceShopRow(
        context: Context,
        parent: LinearLayout,
        data: AffiliateBindData,
        priceColor: Int,
        chipBg: Int,
        pillBorder: Int,
        priceSizeSp: Float,
        topMarginPx: Int
    ) {
        if (data.formattedPrice == null && data.shopText == null) return
        val dp = { v: Float -> AffiliateUiPrimitives.dpToPx(context, v) }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = topMarginPx }
        }
        if (data.formattedPrice != null) {
            row.addView(
                AffiliateUiPrimitives.buildPriceText(context, data.formattedPrice, priceColor, priceSizeSp).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (data.shopText != null) marginEnd = dp(10f)
                    }
                }
            )
        }
        if (data.shopText != null) {
            row.addView(
                AffiliateUiPrimitives.buildPill(
                    context = context,
                    label = context.getString(R.string.urlads_affiliate_shop_format, data.shopText),
                    bgColor = chipBg,
                    textColor = ContextCompat.getColor(context, R.color.urlads_on_dark_primary),
                    borderColor = pillBorder,
                    textSizeSp = 12f
                )
            )
        }
        parent.addView(row)
    }

    private fun buildBulletMeta(
        context: Context,
        soldText: String?,
        shopText: String?
    ): String? {
        val soldFormatted = soldText?.takeIf { it.isNotBlank() }?.let {
            context.getString(R.string.urlads_affiliate_sold_format, it)
        }
        val shopFormatted = shopText?.takeIf { it.isNotBlank() }?.let {
            context.getString(R.string.urlads_affiliate_shop_format, it)
        }
        return when {
            soldFormatted != null && shopFormatted != null ->
                context.getString(R.string.urlads_affiliate_meta_bullet_format, soldFormatted, shopFormatted)
            soldFormatted != null -> soldFormatted
            shopFormatted != null -> shopFormatted
            else -> null
        }
    }

    private fun padPlaceholder(
        placeholder: View,
        top: Int,
        bottom: Int,
        left: Int,
        right: Int,
        compact: Boolean,
        dp: (Float) -> Int
    ) {
        placeholder.setPadding(
            left + dp(24f),
            top + dp(if (compact) 36f else 56f),
            right + dp(24f),
            bottom + dp(if (compact) 140f else 210f)
        )
    }
}
