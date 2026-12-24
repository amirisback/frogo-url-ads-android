package com.frogobox.urlads.internal.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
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
import androidx.core.graphics.withClip
import com.frogobox.urlads.R
import com.frogobox.urlads.model.AffiliatePlatform
import com.frogobox.urlads.model.UrlAdItem

internal data class PlatformPalette(
    val accentColor: Int,
    val accentEndColor: Int,
    val accentPressedColor: Int,
    val badgeBgColor: Int,
    val ctaTextColor: Int,
    val heroStartColor: Int,
    val heroEndColor: Int
)

internal data class AffiliateBindData(
    val adItem: UrlAdItem,
    val platform: AffiliatePlatform,
    val palette: PlatformPalette,
    val destinationUrl: String,
    val initialTitle: String?,
    val formattedPrice: String?,
    val soldText: String?,
    val shopText: String?,
    val ctaLabel: String,
    val onCtaClicked: (targetUrl: String) -> Unit
)

internal data class RenderedVariantHandles(
    val productImageView: ImageView? = null,
    val appIconImageView: ImageView? = null,
    val videoView: VideoView? = null,
    val titleView: TextView,
    val subtitleView: TextView? = null,
    val authorView: TextView? = null,
    val placeholderView: View? = null,
    val iconRevealView: View? = null,
    val galleryContainer: View? = null,
    val galleryImageViews: List<ImageView> = emptyList(),
    val isPlayable: Boolean = false,
    val onScreenshotsReady: ((List<Bitmap>) -> Unit)? = null,
    val onRelease: (() -> Unit)? = null,
    val applyInsets: (topPx: Int, bottomPx: Int, leftPx: Int, rightPx: Int, landscapeCompact: Boolean) -> Unit
)

internal object AffiliateUiPrimitives {

    const val TAG_LOADING_ROW = "urlads_affiliate_loading_row"

    fun dpToPx(context: Context, dp: Float): Int =
        (dp * context.resources.displayMetrics.density + 0.5f).toInt()

    fun resolvePalette(context: Context, platform: AffiliatePlatform): PlatformPalette =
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

            AffiliatePlatform.TIKTOK, AffiliatePlatform.TIKTOK_PRODUCT -> PlatformPalette(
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

            AffiliatePlatform.YOUTUBE -> PlatformPalette(
                accentColor = ContextCompat.getColor(context, R.color.urlads_affiliate_youtube_accent),
                accentEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_youtube_accent_end),
                accentPressedColor = ContextCompat.getColor(context, R.color.urlads_affiliate_youtube_pressed),
                badgeBgColor = ContextCompat.getColor(context, R.color.urlads_affiliate_youtube_tint),
                ctaTextColor = ContextCompat.getColor(context, R.color.urlads_on_dark_primary),
                heroStartColor = ContextCompat.getColor(context, R.color.urlads_affiliate_youtube_hero_start),
                heroEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_youtube_hero_end)
            )

            AffiliatePlatform.TIKTOK_ACCOUNT -> PlatformPalette(
                accentColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tiktok_accent),
                accentEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tiktok_accent_end),
                accentPressedColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tiktok_pressed),
                badgeBgColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tiktok_tint),
                ctaTextColor = ContextCompat.getColor(context, R.color.urlads_on_dark_primary),
                heroStartColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tiktok_hero_start),
                heroEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tiktok_hero_end)
            )

            AffiliatePlatform.INSTAGRAM -> PlatformPalette(
                accentColor = ContextCompat.getColor(context, R.color.urlads_affiliate_instagram_accent),
                accentEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_instagram_accent_end),
                accentPressedColor = ContextCompat.getColor(context, R.color.urlads_affiliate_instagram_pressed),
                badgeBgColor = ContextCompat.getColor(context, R.color.urlads_affiliate_instagram_tint),
                ctaTextColor = ContextCompat.getColor(context, R.color.urlads_on_dark_primary),
                heroStartColor = ContextCompat.getColor(context, R.color.urlads_affiliate_instagram_hero_start),
                heroEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_instagram_hero_end)
            )

            AffiliatePlatform.X -> PlatformPalette(
                accentColor = ContextCompat.getColor(context, R.color.urlads_affiliate_x_accent),
                accentEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_x_accent_end),
                accentPressedColor = ContextCompat.getColor(context, R.color.urlads_affiliate_x_pressed),
                badgeBgColor = ContextCompat.getColor(context, R.color.urlads_affiliate_x_tint),
                ctaTextColor = ContextCompat.getColor(context, R.color.urlads_cta_button_text),
                heroStartColor = ContextCompat.getColor(context, R.color.urlads_affiliate_x_hero_start),
                heroEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_x_hero_end)
            )

            AffiliatePlatform.LYNK_ID -> PlatformPalette(
                accentColor = ContextCompat.getColor(context, R.color.urlads_affiliate_lynkid_accent),
                accentEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_lynkid_accent_end),
                accentPressedColor = ContextCompat.getColor(context, R.color.urlads_affiliate_lynkid_pressed),
                badgeBgColor = ContextCompat.getColor(context, R.color.urlads_affiliate_lynkid_tint),
                ctaTextColor = ContextCompat.getColor(context, R.color.urlads_on_dark_primary),
                heroStartColor = ContextCompat.getColor(context, R.color.urlads_affiliate_lynkid_hero_start),
                heroEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_lynkid_hero_end)
            )

            AffiliatePlatform.TOKOPEDIA, AffiliatePlatform.TOKOPEDIA_STORE -> PlatformPalette(
                accentColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tokopedia_accent),
                accentEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tokopedia_accent_end),
                accentPressedColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tokopedia_pressed),
                badgeBgColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tokopedia_tint),
                ctaTextColor = ContextCompat.getColor(context, R.color.urlads_on_dark_primary),
                heroStartColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tokopedia_hero_start),
                heroEndColor = ContextCompat.getColor(context, R.color.urlads_affiliate_tokopedia_hero_end)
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

    fun roundedOutlineProvider(radiusPx: Float): ViewOutlineProvider =
        object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
            }
        }

    fun buildRadialHalo(
        context: Context,
        diameterPx: Int,
        color: Int,
        gravity: Int = Gravity.CENTER,
        alphaValue: Float = 0.85f
    ): View = View(context).apply {
        val transparent = color and 0x00FFFFFF
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = diameterPx * 0.5f
            colors = intArrayOf(color, transparent)
        }
        alpha = alphaValue
        isClickable = false
        isFocusable = false
        layoutParams = FrameLayout.LayoutParams(diameterPx, diameterPx, gravity)
    }

    fun buildBottomScrim(
        context: Context,
        heightPx: Int,
        colors: IntArray = intArrayOf(
            0x000B0D12,
            0x800B0D12.toInt(),
            0xD90B0D12.toInt(),
            0xF50B0D12.toInt()
        )
    ): View = View(context).apply {
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors)
        isClickable = false
        isFocusable = false
        layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            heightPx,
            Gravity.BOTTOM
        )
    }

    fun buildPlaceholder(
        context: Context,
        platform: AffiliatePlatform,
        palette: PlatformPalette
    ): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )

        val iconTileRadius = dpToPx(context, 24f).toFloat()
        val monogramTile = TextView(context).apply {
            text = when (platform) {
                AffiliatePlatform.SHOPEE -> "S"
                AffiliatePlatform.TIKTOK, AffiliatePlatform.TIKTOK_PRODUCT, AffiliatePlatform.TIKTOK_ACCOUNT -> "♪"
                AffiliatePlatform.PLAY_STORE -> "▶"
                AffiliatePlatform.YOUTUBE -> "▶"
                AffiliatePlatform.INSTAGRAM -> "IG"
                AffiliatePlatform.X -> "𝕏"
                AffiliatePlatform.LYNK_ID -> "L"
                AffiliatePlatform.TOKOPEDIA, AffiliatePlatform.TOKOPEDIA_STORE -> "T"
                AffiliatePlatform.OTHER -> "★"
            }
            setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_primary))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 40f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
            elevation = dpToPx(context, 10f).toFloat()
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(palette.accentColor, palette.accentEndColor)
            ).apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = iconTileRadius
                setStroke(dpToPx(context, 2f), ContextCompat.getColor(context, R.color.urlads_affiliate_frame_border))
            }
            layoutParams = LinearLayout.LayoutParams(dpToPx(context, 92f), dpToPx(context, 92f))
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
                topMargin = dpToPx(context, 18f)
            }
        }
        loadingRow.addView(
            ProgressBar(context).apply {
                isIndeterminate = true
                indeterminateTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(context, R.color.urlads_on_dark_secondary)
                )
                layoutParams = LinearLayout.LayoutParams(dpToPx(context, 16f), dpToPx(context, 16f)).apply {
                    marginEnd = dpToPx(context, 8f)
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

    fun buildRoundedLinearCard(
        context: Context,
        radiusDp: Float,
        bgColor: Int,
        strokeColor: Int,
        strokeWidthDp: Float = 1.2f,
        elevationDp: Float = 14f
    ): LinearLayout {
        val radiusPx = dpToPx(context, radiusDp).toFloat()
        return object : LinearLayout(context) {
            private val clipPath = Path()
            private val rectF = RectF()
            override fun dispatchDraw(canvas: Canvas) {
                clipPath.reset()
                rectF.set(0f, 0f, width.toFloat(), height.toFloat())
                clipPath.addRoundRect(rectF, radiusPx, radiusPx, Path.Direction.CW)
                canvas.withClip(clipPath) {
                    super.dispatchDraw(this)
                }
            }
        }.apply {
            orientation = LinearLayout.VERTICAL
            elevation = dpToPx(context, elevationDp).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = radiusPx
                setColor(bgColor)
                setStroke(dpToPx(context, strokeWidthDp), strokeColor)
            }
            outlineProvider = roundedOutlineProvider(radiusPx)
            clipToOutline = true
        }
    }

    fun buildCircularAvatarRing(
        context: Context,
        outerSizePx: Int,
        ringColors: IntArray,
        monogramText: String,
        monogramTextColor: Int,
        monogramBgColors: IntArray
    ): Pair<FrameLayout, ImageView> {
        val ringPad = dpToPx(context, 4f)
        val innerGap = dpToPx(context, 3f)
        val outerRing = FrameLayout(context).apply {
            elevation = dpToPx(context, 14f).toFloat()
            setPadding(ringPad, ringPad, ringPad, ringPad)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, ringColors).apply {
                shape = GradientDrawable.OVAL
            }
            layoutParams = LinearLayout.LayoutParams(outerSizePx, outerSizePx)
        }

        val innerHole = FrameLayout(context).apply {
            setPadding(innerGap, innerGap, innerGap, innerGap)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ContextCompat.getColor(context, R.color.urlads_backdrop_canvas))
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val avatarClip = object : FrameLayout(context) {
            private val clipPath = Path()
            private val rectF = RectF()
            override fun dispatchDraw(canvas: Canvas) {
                clipPath.reset()
                rectF.set(0f, 0f, width.toFloat(), height.toFloat())
                clipPath.addOval(rectF, Path.Direction.CW)
                canvas.withClip(clipPath) {
                    super.dispatchDraw(this)
                }
            }
        }.apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, monogramBgColors).apply {
                shape = GradientDrawable.OVAL
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val monogramView = TextView(context).apply {
            text = monogramText
            setTextColor(monogramTextColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (outerSizePx < dpToPx(context, 90f)) 26f else 42f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        avatarClip.addView(monogramView)

        val avatarImage = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            visibility = View.GONE
            alpha = 0f
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        avatarClip.addView(avatarImage)

        innerHole.addView(avatarClip)
        outerRing.addView(innerHole)
        return outerRing to avatarImage
    }

    fun buildMediaGalleryStrip(
        context: Context,
        tileCount: Int = 3,
        tileHeightDp: Float = 72f,
        showPlayBadge: Boolean = false,
        accentColor: Int = ContextCompat.getColor(context, R.color.urlads_affiliate_frame_border)
    ): Pair<LinearLayout, List<ImageView>> {
        val radiusPx = dpToPx(context, 12f).toFloat()
        val gapPx = dpToPx(context, 8f)
        val tileHeightPx = dpToPx(context, tileHeightDp)
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            alpha = 0f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val imageViews = ArrayList<ImageView>(tileCount)
        for (i in 0 until tileCount) {
            val tile = object : FrameLayout(context) {
                private val clipPath = Path()
                private val rectF = RectF()
                override fun dispatchDraw(canvas: Canvas) {
                    clipPath.reset()
                    rectF.set(0f, 0f, width.toFloat(), height.toFloat())
                    clipPath.addRoundRect(rectF, radiusPx, radiusPx, Path.Direction.CW)
                    canvas.withClip(clipPath) {
                        super.dispatchDraw(this)
                    }
                }
            }.apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = radiusPx
                    setColor(ContextCompat.getColor(context, R.color.urlads_affiliate_card_surface))
                }
                outlineProvider = roundedOutlineProvider(radiusPx)
                clipToOutline = true
                layoutParams = LinearLayout.LayoutParams(0, tileHeightPx, 1f).apply {
                    if (i > 0) marginStart = gapPx
                }
            }

            val img = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            tile.addView(img)
            imageViews.add(img)

            if (showPlayBadge) {
                tile.addView(
                    TextView(context).apply {
                        text = "▶"
                        setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_primary))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                        gravity = Gravity.CENTER
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(0xA6000000.toInt())
                            setStroke(dpToPx(context, 1f), accentColor)
                        }
                        layoutParams = FrameLayout.LayoutParams(
                            dpToPx(context, 24f),
                            dpToPx(context, 24f),
                            Gravity.CENTER
                        )
                    }
                )
            }

            tile.addView(
                View(context).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = radiusPx
                        setColor(0x00000000)
                        setStroke(dpToPx(context, 1f), ContextCompat.getColor(context, R.color.urlads_affiliate_frame_border))
                    }
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                }
            )
            row.addView(tile)
        }
        return row to imageViews
    }

    fun buildRoundedIconCard(
        context: Context,
        sizePx: Int,
        radiusDp: Float = 28f,
        strokeColor: Int = ContextCompat.getColor(context, R.color.urlads_affiliate_frame_border),
        strokeWidthDp: Float = 1.5f
    ): Pair<FrameLayout, ImageView> {
        val radiusPx = dpToPx(context, radiusDp).toFloat()
        val card = object : FrameLayout(context) {
            private val clipPath = Path()
            private val rectF = RectF()
            override fun dispatchDraw(canvas: Canvas) {
                clipPath.reset()
                rectF.set(0f, 0f, width.toFloat(), height.toFloat())
                clipPath.addRoundRect(rectF, radiusPx, radiusPx, Path.Direction.CW)
                canvas.withClip(clipPath) {
                    super.dispatchDraw(this)
                }
            }
        }.apply {
            elevation = dpToPx(context, 14f).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = radiusPx
                setColor(ContextCompat.getColor(context, R.color.urlads_affiliate_card_surface))
            }
            outlineProvider = roundedOutlineProvider(radiusPx)
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
        }
        val imageView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        card.addView(imageView)
        card.addView(
            View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = radiusPx
                    setColor(0x00000000)
                    setStroke(dpToPx(context, strokeWidthDp), strokeColor)
                }
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
        )
        return card to imageView
    }

    fun buildGradientCtaButton(
        context: Context,
        label: String,
        startColor: Int,
        endColor: Int,
        pressedColor: Int,
        textColor: Int,
        cornerRadiusDp: Float = 999f,
        minHeightDp: Float = 54f,
        strokeColor: Int? = null,
        horizontalPaddingDp: Float = 20f,
        onClick: () -> Unit
    ): TextView {
        val shape = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(startColor, endColor)
        ).apply {
            this.shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(context, cornerRadiusDp).toFloat()
            if (strokeColor != null) {
                setStroke(dpToPx(context, 1.2f), strokeColor)
            }
        }
        return TextView(context).apply {
            text = label
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            minHeight = dpToPx(context, minHeightDp)
            setPadding(dpToPx(context, horizontalPaddingDp), 0, dpToPx(context, horizontalPaddingDp), 0)
            elevation = dpToPx(context, 8f).toFloat()
            filterTouchesWhenObscured = true
            isClickable = true
            isFocusable = true
            background = RippleDrawable(ColorStateList.valueOf(pressedColor), shape, null)
            setOnClickListener { onClick() }
        }
    }

    fun buildSolidCtaButton(
        context: Context,
        label: String,
        bgColor: Int,
        pressedColor: Int,
        textColor: Int,
        cornerRadiusDp: Float = 999f,
        minHeightDp: Float = 54f,
        onClick: () -> Unit
    ): TextView = buildGradientCtaButton(
        context = context,
        label = label,
        startColor = bgColor,
        endColor = bgColor,
        pressedColor = pressedColor,
        textColor = textColor,
        cornerRadiusDp = cornerRadiusDp,
        minHeightDp = minHeightDp,
        onClick = onClick
    )

    fun buildPill(
        context: Context,
        label: String,
        bgColor: Int,
        textColor: Int,
        borderColor: Int? = null,
        textSizeSp: Float = 11.5f,
        bold: Boolean = false,
        cornerRadiusDp: Float = 999f,
        horizontalPaddingDp: Float = 11f,
        verticalPaddingDp: Float = 4.5f
    ): TextView = TextView(context).apply {
        text = label
        setTextColor(textColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
        typeface = if (bold) {
            Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        } else {
            Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setPadding(
            dpToPx(context, horizontalPaddingDp),
            dpToPx(context, verticalPaddingDp),
            dpToPx(context, horizontalPaddingDp),
            dpToPx(context, verticalPaddingDp)
        )
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(context, cornerRadiusDp).toFloat()
            setColor(bgColor)
            if (borderColor != null) {
                setStroke(dpToPx(context, 1f), borderColor)
            }
        }
    }

    fun buildDotBadge(
        context: Context,
        label: String,
        dotColor: Int,
        bgColor: Int,
        borderColor: Int
    ): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dpToPx(context, 10f), dpToPx(context, 5f), dpToPx(context, 12f), dpToPx(context, 5f))
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(context, 999f).toFloat()
            setColor(bgColor)
            setStroke(dpToPx(context, 1f), borderColor)
        }
        addView(
            View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(dotColor)
                }
                layoutParams = LinearLayout.LayoutParams(dpToPx(context, 6f), dpToPx(context, 6f)).apply {
                    marginEnd = dpToPx(context, 6f)
                }
            }
        )
        addView(
            TextView(context).apply {
                text = label
                setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_primary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                letterSpacing = 0.06f
            }
        )
    }

    fun buildTitleText(
        context: Context,
        text: String,
        textSizeSp: Float = 19f,
        maxLines: Int = 3,
        gravity: Int = Gravity.START,
        serif: Boolean = false,
        shadow: Boolean = true
    ): TextView = TextView(context).apply {
        this.text = text
        setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_primary))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
        typeface = Typeface.create(if (serif) Typeface.SERIF else Typeface.SANS_SERIF, Typeface.BOLD)
        this.maxLines = maxLines
        ellipsize = TextUtils.TruncateAt.END
        this.gravity = gravity
        setLineSpacing(dpToPx(context, 2f).toFloat(), 1.08f)
        if (shadow) {
            setShadowLayer(dpToPx(context, 4f).toFloat(), 0f, dpToPx(context, 1f).toFloat(), 0xAA000000.toInt())
        }
    }

    fun buildSubtitleText(
        context: Context,
        textSizeSp: Float = 13.5f,
        maxLines: Int = 2,
        gravity: Int = Gravity.START,
        shadow: Boolean = true
    ): TextView = TextView(context).apply {
        visibility = View.GONE
        setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_secondary))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
        this.maxLines = maxLines
        ellipsize = TextUtils.TruncateAt.END
        this.gravity = gravity
        setLineSpacing(dpToPx(context, 2f).toFloat(), 1.12f)
        if (shadow) {
            setShadowLayer(dpToPx(context, 3f).toFloat(), 0f, dpToPx(context, 1f).toFloat(), 0x99000000.toInt())
        }
    }

    fun buildPriceText(
        context: Context,
        formattedPrice: String,
        color: Int,
        textSizeSp: Float = 28f,
        gravity: Int = Gravity.START,
        shadow: Boolean = true
    ): TextView = TextView(context).apply {
        text = formattedPrice
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        this.gravity = gravity
        if (shadow) {
            setShadowLayer(dpToPx(context, 4f).toFloat(), 0f, dpToPx(context, 1f).toFloat(), 0xAA000000.toInt())
        }
    }
}
