package com.frogobox.urlads.internal.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import com.frogobox.urlads.R
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Interactive finger-scratch foil overlay for Shopee playable ad #1 (`PLAYABLE_SCRATCH_REVEAL`).
 * Rubbing across the surface erases the metallic gradient veil to reveal the real product photo.
 */
internal class ScratchRevealOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var startColor: Int = ContextCompat.getColor(context, R.color.urlads_affiliate_shopee_hero_end)
    private var endColor: Int = ContextCompat.getColor(context, R.color.urlads_affiliate_shopee_hero_start)
    private var onProgress: (percent: Int) -> Unit = {}
    private var onUnlocked: () -> Unit = {}

    fun configure(
        startColor: Int,
        endColor: Int,
        onProgress: (percent: Int) -> Unit,
        onUnlocked: () -> Unit
    ) {
        this.startColor = startColor
        this.endColor = endColor
        this.onProgress = onProgress
        this.onUnlocked = onUnlocked
    }

    private var foilBitmap: Bitmap? = null
    private var foilCanvas: Canvas? = null
    private val erasePath = Path()
    private val erasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = AffiliateUiPrimitives.dpToPx(context, 46f).toFloat()
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gridCols = 12
    private val gridRows = 16
    private val touchedCells = BooleanArray(gridCols * gridRows)
    private var touchedCount = 0
    private var unlocked = false
    private var lastX = 0f
    private var lastY = 0f

    init {
        isClickable = true
        setLayerType(LAYER_TYPE_HARDWARE, null)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (unlocked || w <= 0 || h <= 0) return
        recycleFoil()
        val bmp = createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                w.toFloat(),
                h.toFloat(),
                intArrayOf(startColor, endColor, startColor),
                null,
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), fillPaint)

        // Subtle shimmer diagonal stripes on scratch foil
        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x1AFFFFFF
            strokeWidth = AffiliateUiPrimitives.dpToPx(context, 14f).toFloat()
        }
        val step = AffiliateUiPrimitives.dpToPx(context, 56f).toFloat()
        var offset = -h.toFloat()
        while (offset < w + h) {
            c.drawLine(offset, 0f, offset + h, h.toFloat(), stripePaint)
            offset += step
        }

        // Center sparkle icon cue painted directly onto the foil so it erases as user rubs
        val cuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
            textSize = AffiliateUiPrimitives.dpToPx(context, 44f).toFloat()
        }
        c.drawText("✨", w * 0.5f, h * 0.42f, cuePaint)

        foilBitmap = bmp
        foilCanvas = c
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val bmp = foilBitmap ?: return
        if (!bmp.isRecycled) {
            canvas.drawBitmap(bmp, 0f, 0f, bitmapPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (unlocked) return false
        val c = foilCanvas ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastX = event.x
                lastY = event.y
                erasePath.reset()
                erasePath.moveTo(lastX, lastY)
                c.drawCircle(lastX, lastY, erasePaint.strokeWidth * 0.5f, erasePaint)
                markCellsAlong(lastX, lastY)
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - lastX
                val dy = event.y - lastY
                if (hypot(dx.toDouble(), dy.toDouble()) >= 4.0) {
                    erasePath.quadTo(lastX, lastY, (event.x + lastX) * 0.5f, (event.y + lastY) * 0.5f)
                    c.drawPath(erasePath, erasePaint)
                    markCellsAlong(event.x, event.y)
                    lastX = event.x
                    lastY = event.y
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                erasePath.reset()
                performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    fun revealImmediately() {
        if (unlocked) return
        unlocked = true
        onProgress(100)
        animate().alpha(0f).setDuration(260L).withEndAction {
            visibility = GONE
            recycleFoil()
        }.start()
        onUnlocked()
    }

    fun release() {
        animate().cancel()
        recycleFoil()
    }

    override fun onDetachedFromWindow() {
        release()
        super.onDetachedFromWindow()
    }

    private fun markCellsAlong(x: Float, y: Float) {
        if (width <= 0 || height <= 0 || unlocked) return
        val col = ((x / width) * gridCols).toInt().coerceIn(0, gridCols - 1)
        val row = ((y / height) * gridRows).toInt().coerceIn(0, gridRows - 1)
        // Mark a 3x3 brush footprint around touch
        for (r in (row - 1).coerceAtLeast(0)..(row + 1).coerceAtMost(gridRows - 1)) {
            for (c in (col - 1).coerceAtLeast(0)..(col + 1).coerceAtMost(gridCols - 1)) {
                val idx = r * gridCols + c
                if (!touchedCells[idx]) {
                    touchedCells[idx] = true
                    touchedCount++
                }
            }
        }
        val pct = ((touchedCount * 100) / touchedCells.size).coerceIn(0, 100)
        onProgress(pct)
        if (pct >= 36) {
            revealImmediately()
        }
    }

    private fun recycleFoil() {
        foilCanvas = null
        foilBitmap?.let { bmp ->
            if (!bmp.isRecycled) bmp.recycle()
        }
        foilBitmap = null
    }
}

/**
 * Interactive 3-lane arcade tap mini-game for Play Store playable ad #1 (`PLAYABLE_TAP_RHYTHM`).
 * Users tap glowing target tiles to build their score before installing the full app.
 */
internal class MiniRhythmTilesView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private var accentColor: Int = ContextCompat.getColor(context, R.color.urlads_affiliate_playstore_accent)
    private var accentEndColor: Int = ContextCompat.getColor(context, R.color.urlads_affiliate_playstore_accent_end)
    private var targetGoal: Int = 5
    private var onScoreChanged: (score: Int, goal: Int) -> Unit = { _, _ -> }
    private var onCompleted: () -> Unit = {}
    private val laneTiles = ArrayList<FrameLayout>(3)
    private val laneLabels = ArrayList<TextView>(3)
    private var activeLane = 1
    private var score = 0
    private var completed = false
    private val rng = Random(System.nanoTime())

    fun configure(
        accentColor: Int,
        accentEndColor: Int,
        targetGoal: Int = 5,
        onScoreChanged: (score: Int, goal: Int) -> Unit,
        onCompleted: () -> Unit
    ) {
        this.accentColor = accentColor
        this.accentEndColor = accentEndColor
        this.targetGoal = targetGoal
        this.onScoreChanged = onScoreChanged
        this.onCompleted = onCompleted
        renderLanes()
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        val dp = { v: Float -> AffiliateUiPrimitives.dpToPx(context, v) }
        val cardRadius = dp(18f).toFloat()
        val tapLabel = context.getString(R.string.urlads_playable_rhythm_tap)

        for (lane in 0 until 3) {
            val tile = FrameLayout(context).apply {
                isClickable = true
                isFocusable = true
                layoutParams = LayoutParams(0, dp(112f), 1f).apply {
                    if (lane > 0) marginStart = dp(10f)
                }
                setOnClickListener { handleLaneTap(lane) }
            }
            val label = TextView(context).apply {
                text = tapLabel
                setTextColor(ContextCompat.getColor(context, R.color.urlads_on_dark_primary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            tile.addView(label)
            tile.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = cardRadius
            }
            laneTiles.add(tile)
            laneLabels.add(label)
            addView(tile)
        }
        renderLanes()
    }

    private fun handleLaneTap(lane: Int) {
        if (completed || lane != activeLane) return
        score++
        val tappedTile = laneTiles[lane]
        tappedTile.animate().cancel()
        tappedTile.scaleX = 0.88f
        tappedTile.scaleY = 0.88f
        tappedTile.animate().scaleX(1f).scaleY(1f).setDuration(180L).start()

        onScoreChanged(score, targetGoal)
        if (score >= targetGoal) {
            completed = true
            renderLanes()
            onCompleted()
            return
        }

        val candidates = (0 until 3).filter { it != activeLane }
        activeLane = candidates[rng.nextInt(candidates.size)]
        renderLanes()
    }

    private fun renderLanes() {
        val dp = { v: Float -> AffiliateUiPrimitives.dpToPx(context, v) }
        val radius = dp(18f).toFloat()
        val inactiveBg = ContextCompat.getColor(context, R.color.urlads_affiliate_glass_surface)
        val borderColor = ContextCompat.getColor(context, R.color.urlads_affiliate_card_border)
        val white = ContextCompat.getColor(context, R.color.urlads_on_dark_primary)

        for (i in laneTiles.indices) {
            val isLit = completed || i == activeLane
            val tile = laneTiles[i]
            val label = laneLabels[i]
            tile.background = if (isLit) {
                GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(accentColor, accentEndColor)
                ).apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = radius
                    setStroke(dp(2f), white)
                }
            } else {
                GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = radius
                    setColor(inactiveBg)
                    setStroke(dp(1f), borderColor)
                }
            }
            tile.elevation = dp(if (isLit) 12f else 2f).toFloat()
            label.visibility = if (isLit) VISIBLE else INVISIBLE
            label.text = if (completed) "★" else context.getString(R.string.urlads_playable_rhythm_tap)
        }
    }

    fun release() {
        laneTiles.forEach { it.animate().cancel() }
    }

    override fun onDetachedFromWindow() {
        release()
        super.onDetachedFromWindow()
    }
}

/**
 * Interactive swipe/tap card stack for Play Store playable ad #2 (`PLAYABLE_TRY_SLIDER`).
 * Lets users swipe or tap through real Play Store screenshots with tactile spring feedback.
 */
internal class InteractiveSwipeDeckView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private var accentColor: Int = ContextCompat.getColor(context, R.color.urlads_affiliate_playstore_accent_end)
    private var onIndexChanged: (currentIndex: Int, totalCount: Int) -> Unit = { _, _ -> }
    private val bitmaps = ArrayList<Bitmap>()
    private var currentIndex = 0
    private val backCard: View
    private val frontCard: FrameLayout
    private val frontImage: ImageView
    private val borderOverlay: View
    private var downX = 0f

    fun configure(
        accentColor: Int,
        onIndexChanged: (currentIndex: Int, totalCount: Int) -> Unit
    ) {
        this.accentColor = accentColor
        this.onIndexChanged = onIndexChanged
        val dp = { v: Float -> AffiliateUiPrimitives.dpToPx(context, v) }
        borderOverlay.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(20f).toFloat()
            setColor(0x00000000)
            setStroke(dp(1.5f), accentColor)
        }
    }

    init {
        val dp = { v: Float -> AffiliateUiPrimitives.dpToPx(context, v) }
        val radiusPx = dp(20f).toFloat()
        val cardSurface = ContextCompat.getColor(context, R.color.urlads_affiliate_card_surface)
        val frameBorder = ContextCompat.getColor(context, R.color.urlads_affiliate_frame_border)

        backCard = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = radiusPx
                setColor(cardSurface)
                setStroke(dp(1f), frameBorder)
            }
            alpha = 0.55f
            scaleX = 0.93f
            scaleY = 0.93f
            translationY = dp(12f).toFloat()
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }
        addView(backCard)

        frontCard = object : FrameLayout(context) {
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
            elevation = dp(14f).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = radiusPx
                setColor(cardSurface)
            }
            outlineProvider = AffiliateUiPrimitives.roundedOutlineProvider(radiusPx)
            clipToOutline = true
            isClickable = true
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }

        frontImage = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }
        frontCard.addView(frontImage)

        borderOverlay = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = radiusPx
                setColor(0x00000000)
                setStroke(dp(1.5f), accentColor)
            }
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }
        frontCard.addView(borderOverlay)
        addView(frontCard)
    }

    fun setScreenshots(images: List<Bitmap>) {
        bitmaps.clear()
        bitmaps.addAll(images)
        currentIndex = 0
        if (bitmaps.isNotEmpty()) {
            frontImage.setImageBitmap(bitmaps[0])
            onIndexChanged(1, bitmaps.size)
        }
    }

    fun advanceNext(direction: Int = 1) {
        if (bitmaps.size <= 1) {
            frontCard.animate().scaleX(0.96f).scaleY(0.96f).setDuration(100L).withEndAction {
                frontCard.animate().scaleX(1f).scaleY(1f).setDuration(140L).start()
            }.start()
            return
        }
        currentIndex = (currentIndex + direction + bitmaps.size) % bitmaps.size
        val slideOut = if (direction >= 0) -width * 0.22f else width * 0.22f
        frontCard.animate().cancel()
        frontCard.animate()
            .translationX(slideOut)
            .rotation(if (direction >= 0) -4f else 4f)
            .alpha(0.35f)
            .setDuration(130L)
            .withEndAction {
                val nextBitmap = bitmaps.getOrNull(currentIndex) ?: return@withEndAction
                frontImage.setImageBitmap(nextBitmap)
                frontCard.translationX = -slideOut * 0.5f
                frontCard.rotation = 0f
                frontCard.animate()
                    .translationX(0f)
                    .alpha(1f)
                    .setDuration(200L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
            .start()
        onIndexChanged(currentIndex + 1, bitmaps.size)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                downX = event.x
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = (event.x - downX).coerceIn(-180f, 180f)
                frontCard.translationX = dx * 0.65f
                frontCard.rotation = dx * 0.03f
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val dx = event.x - downX
                frontCard.animate().translationX(0f).rotation(0f).setDuration(140L).start()
                if (abs(dx) > AffiliateUiPrimitives.dpToPx(context, 36f)) {
                    advanceNext(if (dx < 0f) 1 else -1)
                } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                    advanceNext(1)
                    performClick()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    fun release() {
        frontCard.animate().cancel()
        frontImage.setImageDrawable(null)
        bitmaps.clear()
    }

    override fun onDetachedFromWindow() {
        release()
        super.onDetachedFromWindow()
    }
}

/**
 * Interactive tap-to-burst particle canvas for Social playable ad #1 (`PLAYABLE_LIKE_BURST`).
 * Spawns animated rising reaction icons (`❤️`, `🔥`, `⚡`, `✨`) wherever the user taps.
 */
internal class ReactionBurstCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var symbols: List<String> = listOf("❤️", "🔥", "✨")
    private var goal: Int = 5
    private var onTapCount: (count: Int, goal: Int) -> Unit = { _, _ -> }

    fun configure(
        symbols: List<String>,
        goal: Int = 5,
        onTapCount: (count: Int, goal: Int) -> Unit
    ) {
        this.symbols = symbols.ifEmpty { listOf("❤️", "🔥", "✨") }
        this.goal = goal
        this.onTapCount = onTapCount
    }

    private data class Particle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var alpha: Float,
        var scale: Float,
        val symbol: String
    )

    private val particles = ArrayList<Particle>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val baseTextSize = AffiliateUiPrimitives.dpToPx(context, 28f).toFloat()
    private val rng = Random(System.nanoTime())
    private var tapCount = 0
    private var animator: ValueAnimator? = null

    init {
        isClickable = true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            spawnBurst(event.x, event.y)
            tapCount++
            onTapCount(tapCount, goal)
            performClick()
            return true
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun spawnBurst(x: Float, y: Float) {
        val count = 5
        val overflow = (particles.size + count) - MAX_PARTICLES
        if (overflow > 0) {
            val toDrop = minOf(overflow, particles.size)
            repeat(toDrop) { particles.removeAt(0) }
        }
        for (i in 0 until count) {
            particles.add(
                Particle(
                    x = x + rng.nextFloat() * 36f - 18f,
                    y = y + rng.nextFloat() * 20f - 10f,
                    vx = (rng.nextFloat() - 0.5f) * 6f,
                    vy = -(7f + rng.nextFloat() * 6f),
                    alpha = 1f,
                    scale = 0.85f + rng.nextFloat() * 0.55f,
                    symbol = symbols[rng.nextInt(symbols.size)]
                )
            )
        }
        ensureAnimatorRunning()
    }

    private fun ensureAnimatorRunning() {
        if (animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1600L
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                val iter = particles.iterator()
                while (iter.hasNext()) {
                    val p = iter.next()
                    p.x += p.vx
                    p.y += p.vy
                    p.vy *= 0.985f
                    p.alpha -= 0.022f
                    if (p.alpha <= 0f) {
                        iter.remove()
                    }
                }
                invalidate()
                if (particles.isEmpty()) {
                    cancel()
                }
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (p in particles) {
            paint.textSize = baseTextSize * p.scale
            paint.alpha = (p.alpha.coerceIn(0f, 1f) * 255).toInt()
            canvas.drawText(p.symbol, p.x, p.y, paint)
        }
    }

    fun release() {
        animator?.cancel()
        animator = null
        particles.clear()
    }

    override fun onDetachedFromWindow() {
        release()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val MAX_PARTICLES = 60
    }
}
