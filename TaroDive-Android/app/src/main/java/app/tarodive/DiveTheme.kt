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
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowInsetsController
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * TaroDive white-glass design system: soft aurora canvas, frosted white cards and capsule buttons.
 */
object DivePalette {
    var dark = false
        private set

    /** Follows the phone's light or dark setting. Call before building views. */
    fun use(context: Context) {
        val mode = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        dark = mode == android.content.res.Configuration.UI_MODE_NIGHT_YES
    }

    val INK: Int get() = if (dark) 0xFFF7F3FF.toInt() else 0xFF1D2038.toInt()
    val DETAIL: Int get() = if (dark) 0xFFD0C9DF.toInt() else 0xFF454A66.toInt()
    val MUTED: Int get() = if (dark) 0xFFA9A1BC.toInt() else 0xFF666B85.toInt()
    val HAIRLINE: Int get() = if (dark) 0x42FFFFFF.toInt() else 0x266E55C9.toInt()
    val SKY_TOP: Int get() = if (dark) 0xFF17102F.toInt() else 0xFFFAFAFD.toInt()
    val SKY_CALM_TOP: Int get() = if (dark) 0xFF1B1233.toInt() else 0xFFF7F7FC.toInt()
    val SKY_SHEET: Int get() = if (dark) 0xFF101A34.toInt() else 0xFFF5F6FB.toInt()
    val CARD_FILL: Int get() = if (dark) 0xB832304B.toInt() else 0xCCFFFFFF.toInt()
    val FIELD_FILL: Int get() = if (dark) 0xB52B2D49.toInt() else 0xE6FFFFFF.toInt()
    val FIELD_SOLID: Int get() = if (dark) 0xFF34324F.toInt() else 0xFFF0EDFA.toInt()
    val SURFACE: Int get() = if (dark) 0xFF262541.toInt() else 0xFFFFFFFF.toInt()
    /** Translucent gradient of the floating surfaces. [INK] stays readable on it in both themes. */
    val GLASS: IntArray get() = if (dark) intArrayOf(0xEB2C2A48.toInt(), 0xDE182338.toInt(), 0xEB1B3344.toInt())
        else intArrayOf(0xF2FFFFFF.toInt(), 0xE6EFEBFF.toInt(), 0xF0E6F7FC.toInt())
    val OVERLAY_FILL: Int get() = if (dark) 0xF71A1830.toInt() else 0xF7FFFFFF.toInt()
    val EDGE: Int get() = if (dark) 0x33FFFFFF.toInt() else 0xFFFFFFFF.toInt()
    val SKY_BLUE: Int get() = if (dark) 0xFF9A6BFF.toInt() else 0xFF6E55C9.toInt()
    val SKY_START: Int get() = if (dark) 0xFF9A5BCE.toInt() else 0xFF6E55C9.toInt()
    val SKY_DEEP: Int get() = if (dark) 0xFF2F93A8.toInt() else 0xFF28707F.toInt()
    const val SKY_CYAN = 0xFF58DCE5.toInt()
    const val SUN_GOLD = 0xFFE0B6D0.toInt()
    const val SUN_GLOW = 0xFFFFB6D7.toInt()
    const val CORAL = 0xFFDA7895.toInt()
    const val CORAL_DEEP = 0xFFB85F83.toInt()
    const val SEA = 0xFF57D4DB.toInt()
    const val SEA_LIGHT = 0xFF72DDE6.toInt()
    enum class Hue(val start: Int, val end: Int) {
        SKY(0xFF8B65D9.toInt(), 0xFF4DBBD0.toInt()),
        SUN(0xFFE9A9C6.toInt(), 0xFFB9A0D8.toInt()),
        CORAL(0xFFE18AA8.toInt(), 0xFF9B6BB7.toInt()),
        CLOUD(0xFF8D79D7.toInt(), 0xFF58C6D5.toInt()),
        TEAL(0xFF63C9D4.toInt(), 0xFF8A77D5.toInt()),
    }
}

/** Configures transparent sunlit edge-to-edge bars with dark status/navigation glyphs. */
fun applyLightEdgeToEdge(activity: Activity) {
    DivePalette.use(activity)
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
                val flags = 0
                val bars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                w.insetsController?.setSystemBarsAppearance(if (DivePalette.dark) 0 else bars, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS)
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

/** Full-bleed soft aurora background. */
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
            if (DivePalette.dark) intArrayOf(0xFF17102F.toInt(),0xFF24143F.toInt(),0xFF101A34.toInt())
            else intArrayOf(0xFFFAFAFD.toInt(),0xFFF6F3FE.toInt(),0xFFF2FAFC.toInt()),
            floatArrayOf(0f,.48f,1f),Shader.TileMode.CLAMP)
        val calmMul = if (calm) .68f else 1f
        fun glowColor(rgb: Int, alpha: Float): Int =
            ((alpha*calmMul*255f).toInt().coerceIn(0,255) shl 24) or (rgb and 0x00FFFFFF)
        bloomAzure = RadialGradient(w*.93f,h*.36f,r*.88f,
            intArrayOf(glowColor(0xF05AAE, .48f),0x00F05AAE),null,Shader.TileMode.CLAMP)
        bloomSun = RadialGradient(w*.03f,h*.64f,r*.82f,
            intArrayOf(glowColor(0x8D4DCE,.40f),0x008D4DCE),null,Shader.TileMode.CLAMP)
        bloomCyan = RadialGradient(w*.94f,h*.76f,r*.78f,
            intArrayOf(glowColor(0x28C9D9,.46f),0x0028C9D9),null,Shader.TileMode.CLAMP)
        bloomCoral = RadialGradient(w*.60f,h*.04f,r*.66f,
            intArrayOf(glowColor(0xFF83B8,.34f),0x00FF83B8),null,Shader.TileMode.CLAMP)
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
        drawWaves(canvas, b)
    }

    private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val wavePath = Path()
    private val tick = Runnable { invalidateSelf() }

    /** Two slow ribbons. The next frame is asked for only while this is drawn, so it stops with the window. */
    private fun drawWaves(canvas: Canvas, b: Rect) {
        val moving = ValueAnimator.areAnimatorsEnabled()
        val t = if (moving) (android.os.SystemClock.uptimeMillis() % 24_000L) / 24_000f * (Math.PI * 2).toFloat() else 0f
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        val strength = if (calm) .5f else 1f
        for (i in 0..1) {
            val y = b.top + h * (.34f + i * .09f)
            val amp = h * .055f
            val shift = t + i * 2.1f
            wavePath.reset()
            wavePath.moveTo(b.left - w * .1f, y + sin(shift) * amp)
            wavePath.cubicTo(
                b.left + w * .28f, y - amp * 2f + cos(shift) * amp,
                b.left + w * .68f, y + amp * 2f + sin(shift + 1f) * amp,
                b.left + w * 1.1f, y - amp + cos(shift + 2f) * amp,
            )
            val rgb = if (i == 0) 0x8B65D9 else 0x4DBBD0
            // Wide faint strokes under a narrow one give a soft edge without a blur filter.
            for ((width, alpha) in arrayOf(.16f to 14, .09f to 18, .03f to 26)) {
                wavePaint.strokeWidth = w * width
                wavePaint.color = ((alpha * strength).toInt() shl 24) or rgb
                canvas.drawPath(wavePath, wavePaint)
            }
        }
        unscheduleSelf(tick)
        if (moving && isVisible) scheduleSelf(tick, android.os.SystemClock.uptimeMillis() + 50L)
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
 * Hero emblem: the logo on a soft glow, with voice bars while live and a mark on alert.
 * Gently hovers at rest and spins on tap. The class name is kept for existing callers.
 */
class DiveCloudView(context: Context) : View(context) {
    private val logo = android.graphics.BitmapFactory.decodeResource(context.resources, R.drawable.ic_logo_glass)
    private val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    var live: Boolean = false
        set(value) { if (field != value) { field = value; invalidate() } }
    var alert: Boolean = false
        set(value) { if (field != value) { field = value; invalidate() } }
    private var phase = 0f
    private var spinTurns = 0f
    private var animator: ValueAnimator? = null
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DivePalette.SKY_BLUE }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wave = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = DivePalette.SKY_BLUE; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
    }
    init {
        isClickable = true
        setOnClickListener { performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); spin() }
    }
    fun spin() {
        if (!animatorsEnabled()) return
        spinTurns += 360f
        animate().rotation(spinTurns).setDuration(680L)
            .setInterpolator(OvershootInterpolator(1.15f)).start()
    }
    private fun animatorsEnabled() = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }.getOrDefault(true)
    override fun onAttachedToWindow() { super.onAttachedToWindow(); startMotion() }
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) startMotion() else stopMotion()
    }
    private fun startMotion() {
        if (!animatorsEnabled() || visibility != VISIBLE || animator != null) return
        animator = ValueAnimator.ofFloat(0f,(Math.PI*2).toFloat()).apply {
            duration = 3000L; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
            addUpdateListener { phase = it.animatedValue as Float; postInvalidateOnAnimation() }; start()
        }
    }
    private fun stopMotion() { animator?.cancel(); animator = null }
    override fun onDetachedFromWindow() { stopMotion(); super.onDetachedFromWindow() }
    private var smooth = 0f
    private val sphere = Paint(Paint.ANTI_ALIAS_FLAG)
    private fun drawSphere(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        sphere.style = Paint.Style.FILL
        sphere.shader = RadialGradient(cx - r * .25f, cy - r * .35f, r * 1.6f,
            intArrayOf(0x40FFFFFF, 0x339A6BFF, 0x5558C6D5, 0x668B65D9),
            floatArrayOf(0f, .35f, .72f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, sphere)
        sphere.shader = RadialGradient(cx - r * .38f, cy - r * .46f, r * .5f,
            intArrayOf(0xB0FFFFFF.toInt(), 0x00FFFFFF), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, sphere)
        sphere.shader = null
        sphere.style = Paint.Style.STROKE
        sphere.strokeWidth = r * .025f
        sphere.color = if (DivePalette.dark) 0x66FFFFFF else 0x806E55C9.toInt()
        canvas.drawCircle(cx, cy, r, sphere)
    }
    override fun onDraw(canvas: Canvas) {
        val side = min(width,height).toFloat() * .82f
        if (side <= 0f) return
        val cx = width/2f; val cy = height/2f
        val r = side/2f
        val pulse = sin(phase.toDouble()).toFloat()
        val bob = pulse * resources.displayMetrics.density * 1.5f
        canvas.save(); canvas.translate(0f,bob)
        glow.shader = RadialGradient(cx,cy,r*1.45f,
            intArrayOf(if (live) 0x5570DCE8 else 0x557C68D8,0x0070DCE8),
            null,Shader.TileMode.CLAMP)
        canvas.drawCircle(cx,cy,r*1.35f,glow)
        smooth += (DiveLevel.current() - smooth) * .25f
        if (live && !alert) drawSphere(canvas, cx, cy, r * (1f + .1f * smooth))
        if (alert) {
            wave.strokeWidth = side*.075f
            canvas.drawLine(cx,cy-r*.27f,cx,cy+r*.10f,wave)
            canvas.drawCircle(cx,cy+r*.34f,side*.04f,dot)
        } else if (live) {
            wave.strokeWidth = side*.075f
            val heights = floatArrayOf(.16f,.28f,.43f,.31f,.17f)
            val gap = side*.105f
            for (i in heights.indices) {
                val mod = .7f + .75f*smooth + .12f*sin((phase*2.0+i*.72).toDouble()).toFloat()
                val h = r*heights[i]*mod
                val x = cx + (i-2)*gap
                canvas.drawLine(x,cy-h,x,cy+h,wave)
            }
        } else {
            val mark = side*.92f
            canvas.save(); canvas.rotate(-5f,cx,cy)
            logo?.let { canvas.drawBitmap(it, null, android.graphics.RectF(cx-mark/2f, cy-mark/2f, cx+mark/2f, cy+mark/2f), logoPaint) }
            canvas.restore()
        }
        canvas.restore()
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
