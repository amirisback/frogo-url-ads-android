package com.frogobox.urlads.internal.ui

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import com.frogobox.urlads.R
import kotlin.math.ceil
import kotlin.math.min

/**
 * Pure Android View implementing the 48dp x 48dp minimum touch target Countdown -> Close (`X`)
 * control with zero layout shift between states and tapjacking protection enabled.
 */
internal class CountdownCloseView(context: Context) : View(context) {

    private val density = resources.displayMetrics.density
    private val minHitTargetPx = (48f * density + 0.5f).toInt()
    private val visualDiameterPx = 36f * density
    private val ringStrokePx = 2.5f * density
    private val borderStrokePx = 1f * density
    private val closeIconHalfSpanPx = 6.5f * density
    private val closeIconStrokePx = 2f * density

    private val pillSurfaceColor = ContextCompat.getColor(context, R.color.urlads_pill_surface)
    private val pillBorderColor = ContextCompat.getColor(context, R.color.urlads_pill_border)
    private val closeSurfaceColor = ContextCompat.getColor(context, R.color.urlads_close_surface)
    private val closePressedColor = ContextCompat.getColor(context, R.color.urlads_close_surface_pressed)
    private val closeBorderColor = ContextCompat.getColor(context, R.color.urlads_close_border)
    private val primaryWhite = ContextCompat.getColor(context, R.color.urlads_on_dark_primary)
    private val trackColor = ContextCompat.getColor(context, R.color.urlads_countdown_track)

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = borderStrokePx
    }

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = ringStrokePx
        color = trackColor
    }

    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = ringStrokePx
        strokeCap = Paint.Cap.ROUND
        color = primaryWhite
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = primaryWhite
        textAlign = Paint.Align.CENTER
        val spSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            13f,
            resources.displayMetrics
        )
        textSize = spSize.coerceAtMost(13f * density * 1.3f)
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        fontFeatureSettings = "tnum"
    }

    private val closeIconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = closeIconStrokePx
        strokeCap = Paint.Cap.ROUND
        color = primaryWhite
    }

    private val arcRect = RectF()
    private var isCloseReady: Boolean = false
    private var progressFraction: Float = 1f
    private var displayedSeconds: Int = 0
    private var shakeAnimator: ObjectAnimator? = null

    init {
        filterTouchesWhenObscured = true
        isClickable = true
        isFocusable = true
        minimumWidth = minHitTargetPx
        minimumHeight = minHitTargetPx
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    fun updateCountdown(remainingMillis: Long, totalMillis: Long) {
        val remainingSec = if (remainingMillis <= 0L) {
            0
        } else {
            ceil(remainingMillis / 1_000.0).toInt().coerceAtLeast(1)
        }
        val fraction = if (totalMillis > 0L) {
            (remainingMillis.toFloat() / totalMillis.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        val wasCloseReady = isCloseReady
        val secChanged = remainingSec != displayedSeconds || (remainingSec == 0) != isCloseReady

        isCloseReady = remainingSec == 0
        displayedSeconds = remainingSec
        progressFraction = fraction

        if (secChanged) {
            contentDescription = if (isCloseReady) {
                context.getString(R.string.urlads_cd_close_ad)
            } else {
                resources.getQuantityString(
                    R.plurals.urlads_cd_countdown_seconds,
                    remainingSec,
                    remainingSec
                )
            }
        }

        if (!wasCloseReady && isCloseReady && areAnimationsEnabled()) {
            scaleX = 0.90f
            scaleY = 0.90f
            animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(180L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }

        invalidate()
    }

    fun playLockedFeedback() {
        if (!areAnimationsEnabled()) return
        shakeAnimator?.cancel()
        val delta = 4f * density
        shakeAnimator = ObjectAnimator.ofFloat(
            this,
            TRANSLATION_X,
            0f,
            -delta,
            delta,
            -delta * 0.5f,
            0f
        ).apply {
            duration = 160L
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = resolveSize(minHitTargetPx, widthMeasureSpec).coerceAtLeast(minHitTargetPx)
        val h = resolveSize(minHitTargetPx, heightMeasureSpec).coerceAtLeast(minHitTargetPx)
        setMeasuredDimension(w, h)
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        invalidate()
    }

    override fun performClick(): Boolean {
        if (!isCloseReady) {
            return true
        }
        return super.performClick()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width * 0.5f
        val cy = height * 0.5f
        val radius = min(visualDiameterPx, min(width.toFloat(), height.toFloat())) * 0.5f

        if (isCloseReady) {
            fillPaint.color = if (isPressed) closePressedColor else closeSurfaceColor
            canvas.drawCircle(cx, cy, radius, fillPaint)

            borderPaint.color = closeBorderColor
            canvas.drawCircle(cx, cy, radius - borderStrokePx * 0.5f, borderPaint)

            canvas.drawLine(
                cx - closeIconHalfSpanPx,
                cy - closeIconHalfSpanPx,
                cx + closeIconHalfSpanPx,
                cy + closeIconHalfSpanPx,
                closeIconPaint
            )
            canvas.drawLine(
                cx + closeIconHalfSpanPx,
                cy - closeIconHalfSpanPx,
                cx - closeIconHalfSpanPx,
                cy + closeIconHalfSpanPx,
                closeIconPaint
            )
        } else {
            fillPaint.color = pillSurfaceColor
            canvas.drawCircle(cx, cy, radius, fillPaint)

            borderPaint.color = pillBorderColor
            canvas.drawCircle(cx, cy, radius - borderStrokePx * 0.5f, borderPaint)

            val ringInset = ringStrokePx * 0.5f + borderStrokePx
            arcRect.set(
                cx - radius + ringInset,
                cy - radius + ringInset,
                cx + radius - ringInset,
                cy + radius - ringInset
            )
            canvas.drawArc(arcRect, 0f, 360f, false, trackPaint)
            canvas.drawArc(arcRect, -90f, 360f * progressFraction, false, progressPaint)

            val label = displayedSeconds.toString()
            val textOffset = (textPaint.descent() + textPaint.ascent()) * 0.5f
            canvas.drawText(label, cx, cy - textOffset, textPaint)
        }
    }

    override fun onDetachedFromWindow() {
        animate().cancel()
        shakeAnimator?.cancel()
        shakeAnimator = null
        super.onDetachedFromWindow()
    }

    private fun areAnimationsEnabled(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ValueAnimator.areAnimatorsEnabled()
        } else {
            true
        }
}
