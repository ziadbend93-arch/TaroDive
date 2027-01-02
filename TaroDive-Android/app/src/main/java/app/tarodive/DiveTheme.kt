package app.tarodive

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowInsetsController
import android.view.animation.LinearInterpolator
import kotlin.math.min
import kotlin.math.sin

/**
 * TaroDive pearl design system: pearl canvas, glass cards, sapphire actions.
 */
object DivePalette {
    /** The pearl theme is light in both phone modes. */
    const val dark = false

    const val INK = 0xFF131A2A.toInt()
    const val DETAIL = 0xFF33405E.toInt()
    const val MUTED = 0xFF4D5870.toInt()
    const val HAIRLINE = 0x241F2F57
    const val SKY_TOP = 0xFFEEF0F4.toInt()
    const val SKY_CALM_TOP = 0xFFF2F3F7.toInt()
    const val SKY_SHEET = 0xFFEEF0F4.toInt()
    const val CARD_FILL = 0xD9FFFFFF.toInt()
    const val FIELD_FILL = 0xEBFFFFFF.toInt()
    const val FIELD_SOLID = 0xFFE3E8F3.toInt()
    const val SURFACE = 0xFFFFFFFF.toInt()
    /** Translucent gradient of the floating surfaces. [INK] stays readable on it. */
    val GLASS: IntArray get() = intArrayOf(0xF5FFFFFF.toInt(), 0xEBEEF1F9.toInt(), 0xF2E4EAF7.toInt())
    const val OVERLAY_FILL = 0xF7FFFFFF.toInt()
    const val EDGE = 0xFFFFFFFF.toInt()
    const val SKY_BLUE = 0xFF2C4678.toInt()
    const val SKY_START = 0xFF3B5488.toInt()
    const val SKY_DEEP = 0xFF1F2F57.toInt()
    const val SKY_CYAN = 0xFF8AA0D6.toInt()
    const val SUN_GOLD = 0xFFB9C4E4.toInt()
    const val SUN_GLOW = 0xFFC7D3F2.toInt()
    const val CORAL = 0xFFB4566A.toInt()
    const val CORAL_DEEP = 0xFF8C2638.toInt()
    const val SEA = 0xFF5C7CB8.toInt()
    const val SEA_LIGHT = 0xFF8AA0D6.toInt()
    enum class Hue(val start: Int, val end: Int) {
        SKY(0xFF5C7CB8.toInt(), 0xFF2C4678.toInt()),
        SUN(0xFF8AA0D6.toInt(), 0xFF5C6B9A.toInt()),
        CORAL(0xFF7F8FC0.toInt(), 0xFF3B5488.toInt()),
        CLOUD(0xFF6C8CC4.toInt(), 0xFF1F2F57.toInt()),
        TEAL(0xFF8AA0D6.toInt(), 0xFF3B5488.toInt()),
    }
}

/** Configures transparent sunlit edge-to-edge bars with dark status/navigation glyphs. */
fun applyLightEdgeToEdge(activity: Activity) {
    val w = activity.window ?: return
    // Ensure PhoneWindow installs its DecorView before accessing insetsController (avoids NPE before setContentView).
    val decor = w.decorView
    @Suppress("DEPRECATION")
    w.statusBarColor = Color.TRANSPARENT
    @Suppress("DEPRECATION")
    w.navigationBarColor = Color.TRANSPARENT
    w.isNavigationBarContrastEnforced = false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT < 35) w.setDecorFitsSystemWindows(false)
        decor.post {
            try {
                val bars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                w.insetsController?.setSystemBarsAppearance(bars, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS)
            } catch (_: Throwable) {
            }
        }
    }
}

/** Applies airy blue-navy tinted shadow styling on API 28+ so frosted cards float cleanly on the sky. */
fun View.applySkyElevation(elevationDp: Float, spotTint: Int = 0x24252D38) {
    val d = resources.displayMetrics.density
    elevation = elevationDp * d
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        outlineAmbientShadowColor = 0x10252D38
        outlineSpotShadowColor = spotTint
    }
}

fun diveCardDrawable(d: Float, radiusDp: Float = 24f, strokeColor: Int = DivePalette.EDGE, fillColor: Int = DivePalette.CARD_FILL): GradientDrawable =
    GradientDrawable().apply {
        setColor(fillColor)
        cornerRadius = radiusDp * d
        setStroke((1f * d).toInt().coerceAtLeast(1), strokeColor)
    }

fun diveFieldDrawable(d: Float, radiusDp: Float = 16f, strokeColor: Int = DivePalette.HAIRLINE): GradientDrawable =
    GradientDrawable().apply {
        setColor(DivePalette.FIELD_FILL)
        cornerRadius = radiusDp * d
        setStroke((1f * d).toInt().coerceAtLeast(1), strokeColor)
    }

fun diveGradientPill(d: Float, startColor: Int, endColor: Int, radiusDp: Float = 999f, strokeColor: Int = 0x45FFFFFF): GradientDrawable =
    GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(startColor, endColor)).apply {
        cornerRadius = radiusDp * d
        if (strokeColor != 0) setStroke((1f * d).toInt().coerceAtLeast(1), strokeColor)
    }

fun diveQuietPill(d: Float, radiusDp: Float = 999f): GradientDrawable =
    GradientDrawable().apply {
        setColor(DivePalette.FIELD_FILL)
        cornerRadius = radiusDp * d
        setStroke((1f * d).toInt().coerceAtLeast(1), 0x1D252D38)
    }

fun diveBadgeDrawable(d: Float, hue: DivePalette.Hue, radiusDp: Float = 11f): GradientDrawable =
    GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(hue.start, hue.end)).apply {
        cornerRadius = radiusDp * d
    }

/** Full-bleed pearl background with soft sapphire light. */
class DiveSkyDrawable(var calm: Boolean = false) : Drawable() {
    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bloomPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var lastW = 0
    private var lastH = 0
    private var lastCalm = calm

    private var baseShader: Shader? = null
    private var bloomAzure: Shader? = null
    private var bloomSun: Shader? = null
    private var bloomCyan: Shader? = null
    private var bloomCoral: Shader? = null

    private fun rebuild(bounds: Rect) {
        val w = bounds.width().toFloat().coerceAtLeast(1f)
        val h = bounds.height().toFloat().coerceAtLeast(1f)
        val r = min(w, h * 1.12f).coerceAtLeast(1f)
        baseShader = LinearGradient(0f, 0f, w * .22f, h,
            intArrayOf(0xFFF6F7FA.toInt(), 0xFFEEF0F4.toInt(), 0xFFE9ECF4.toInt()),
            floatArrayOf(0f, .48f, 1f), Shader.TileMode.CLAMP)
        val calmMul = if (calm) .68f else 1f
        fun glowColor(rgb: Int, alpha: Float): Int =
            ((alpha * calmMul * 255f).toInt().coerceIn(0, 255) shl 24) or (rgb and 0x00FFFFFF)
        bloomAzure = RadialGradient(w * .02f, h * .08f, r * .9f,
            intArrayOf(glowColor(0x8AA0D6, .45f), 0x008AA0D6), null, Shader.TileMode.CLAMP)
        bloomSun = RadialGradient(w * 1.0f, h * .40f, r * .95f,
            intArrayOf(glowColor(0xBEC8E6, .65f), 0x00BEC8E6), null, Shader.TileMode.CLAMP)
        bloomCyan = RadialGradient(w * .2f, h * 1.0f, r * .9f,
            intArrayOf(glowColor(0x96AFD7, .38f), 0x0096AFD7), null, Shader.TileMode.CLAMP)
        bloomCoral = RadialGradient(w * .8f, h * .02f, r * .6f,
            intArrayOf(glowColor(0xFFFFFF, .7f), 0x00FFFFFF), null, Shader.TileMode.CLAMP)
        lastW = bounds.width()
        lastH = bounds.height()
        lastCalm = calm
    }

    fun setCalmMode(next: Boolean) {
        if (calm != next) {
            calm = next
            invalidateSelf()
        }
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.width() <= 0 || b.height() <= 0) return
        if (b.width() != lastW || b.height() != lastH || calm != lastCalm) rebuild(b)
        val bf = b.left.toFloat()
        val tf = b.top.toFloat()
        val rf = b.right.toFloat()
        val btm = b.bottom.toFloat()

        basePaint.shader = baseShader
        canvas.drawRect(bf, tf, rf, btm, basePaint)

        for (shader in arrayOf(bloomAzure, bloomSun, bloomCyan, bloomCoral)) {
            bloomPaint.shader = shader
            canvas.drawRect(bf, tf, rf, btm, bloomPaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        basePaint.alpha = alpha
        bloomPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        basePaint.colorFilter = colorFilter
        bloomPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}

/** Header emblem: the TaroDive glass logo. */
class DiveGliderView(context: Context) : View(context) {
    private val logo = android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.ic_logo_glass)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    override fun onDraw(canvas: Canvas) {
        val side = min(width, height).toFloat()
        if (side <= 0f) return
        val left = (width - side) / 2f
        val top = (height - side) / 2f
        logo?.let { canvas.drawBitmap(it, null, android.graphics.RectF(left, top, left + side, top + side), paint) }
    }
}

/**
 * Hero emblem: the living glass drop, with a microphone at rest, voice bars while live and a mark on
 * alert. The class name is kept for existing callers.
 */
class DiveCloudView(context: Context) : View(context) {
    var live: Boolean = false
        set(value) { if (field != value) { field = value; invalidate() } }
    var alert: Boolean = false
        set(value) { if (field != value) { field = value; invalidate() } }
    private var animator: ValueAnimator? = null
    private var smooth = 0f
    private val mic = context.getDrawable(R.drawable.ic_mic)!!.mutate().apply { setTint(DivePalette.SKY_DEEP) }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val blob = Path()
    private val radii = FloatArray(8)
    // Corner radii as parts of width and height: top-left, top-right, bottom-right, bottom-left.
    private val shapes = arrayOf(
        floatArrayOf(.58f, .52f, .42f, .48f, .45f, .52f, .55f, .48f),
        floatArrayOf(.40f, .45f, .60f, .60f, .62f, .40f, .38f, .55f),
        floatArrayOf(.55f, .62f, .45f, .42f, .38f, .58f, .62f, .38f),
    )

    override fun onAttachedToWindow() { super.onAttachedToWindow(); startMotion() }
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) startMotion() else stopMotion()
    }
    private fun startMotion() {
        if (!ValueAnimator.areAnimatorsEnabled() || visibility != VISIBLE || animator != null) return
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1000L; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
            addUpdateListener { postInvalidateOnAnimation() }; start()
        }
    }
    private fun stopMotion() { animator?.cancel(); animator = null }
    override fun onDetachedFromWindow() { stopMotion(); super.onDetachedFromWindow() }

    override fun onDraw(canvas: Canvas) {
        val side = min(width, height).toFloat()
        if (side <= 0f) return
        val now = if (animator != null) android.os.SystemClock.uptimeMillis() else 0L
        smooth += (DiveLevel.current() - smooth) * .25f
        val w = side * .78f * (1f + .08f * smooth)
        val h = w * 1.05f
        val cx = width / 2f
        val cy = height / 2f
        val body = android.graphics.RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)

        // Two spheres of light behind the glass.
        fun orb(x: Float, y: Float, r: Float) {
            paint.shader = LinearGradient(x - r, y - r, x + r, y + r,
                0xFFD6E2FF.toInt(), 0xFF5C7CB8.toInt(), Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, r, paint)
        }
        orb(cx + w * .40f, cy - h * .34f, w * .20f)
        orb(cx - w * .42f, cy + h * .34f, w * .15f)

        val phase = (now % (if (live) 4000L else 7000L)) / (if (live) 4000f else 7000f) * 3f
        val a = shapes[phase.toInt() % 3]
        val b = shapes[(phase.toInt() + 1) % 3]
        val m = (phase - phase.toInt()).let { it * it * (3 - 2 * it) }
        for (i in 0 until 8) radii[i] = (a[i] + (b[i] - a[i]) * m) * (if (i % 2 == 0) w else h)
        blob.reset()
        blob.addRoundRect(body, radii, Path.Direction.CW)

        paint.shader = null
        paint.color = 0x80FFFFFF.toInt()
        paint.setShadowLayer(side * .08f, 0f, side * .05f, 0x401F2F57)
        canvas.drawPath(blob, paint)
        paint.clearShadowLayer()
        paint.color = Color.BLACK
        paint.shader = LinearGradient(body.left, body.top, body.right, body.bottom,
            intArrayOf(0xD9FFFFFF.toInt(), 0x33FFFFFF, 0x738AA0D6, 0x8C1F2F57.toInt()),
            floatArrayOf(0f, .38f, .68f, 1f), Shader.TileMode.CLAMP)
        canvas.drawPath(blob, paint)
        paint.shader = RadialGradient(cx, cy, w * .55f,
            intArrayOf(0x00FFFFFF, 0x00FFFFFF, 0x99FFFFFF.toInt()), floatArrayOf(0f, .66f, 1f), Shader.TileMode.CLAMP)
        canvas.drawPath(blob, paint)
        paint.shader = null
        line.color = 0xE6FFFFFF.toInt()
        line.strokeWidth = side * .008f
        canvas.drawPath(blob, line)
        // The highlight on the glass.
        canvas.save()
        canvas.rotate(-28f, cx - w * .18f, cy - h * .30f)
        paint.color = 0xCCFFFFFF.toInt()
        canvas.drawOval(cx - w * .34f, cy - h * .36f, cx - w * .02f, cy - h * .24f, paint)
        canvas.restore()

        paint.color = DivePalette.SKY_DEEP
        if (alert) {
            line.color = DivePalette.CORAL_DEEP
            line.strokeWidth = side * .04f
            canvas.drawLine(cx, cy - w * .18f, cx, cy + w * .06f, line)
            paint.color = DivePalette.CORAL_DEEP
            canvas.drawCircle(cx, cy + w * .18f, side * .025f, paint)
        } else if (live) {
            val heights = floatArrayOf(.18f, .32f, .46f, .28f, .16f)
            line.color = DivePalette.SKY_DEEP
            line.strokeWidth = side * .035f
            for (i in heights.indices) {
                val beat = .7f + .75f * smooth + .2f * sin(now / 160.0 + i * .9).toFloat()
                val half = w / 2 * heights[i] * beat
                val x = cx + (i - 2) * w * .09f
                canvas.drawLine(x, cy - half, x, cy + half, line)
            }
        } else {
            val half = (w * .16f).toInt()
            mic.setBounds(cx.toInt() - half, cy.toInt() - half, cx.toInt() + half, cy.toInt() + half)
            mic.draw(canvas)
        }
    }
}

/** The latest microphone level, 0 to 1. The overlay writes it and the hero emblem reads it. */
object DiveLevel {
    @Volatile private var value = 0f
    @Volatile private var at = 0L
    fun set(level: Float) { value = level; at = android.os.SystemClock.uptimeMillis() }
    fun current(): Float = if (android.os.SystemClock.uptimeMillis() - at < 300L) value else 0f
}

/** Short fade and slide for a card that just appeared. */
fun View.diveEnter() {
    if (!ValueAnimator.areAnimatorsEnabled()) return
    alpha = 0f
    translationY = 14f * resources.displayMetrics.density
    animate().alpha(1f).translationY(0f).setDuration(220L)
        .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
}

fun View.diveTick() { performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
