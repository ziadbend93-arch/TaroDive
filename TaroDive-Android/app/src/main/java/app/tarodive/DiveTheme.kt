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
    // TaroDive identity: exact aurora-glass palette from the supplied reference screens.
    const val INK = 0xFF1D2038.toInt()
    const val DETAIL = 0xFF454A66.toInt()
    const val MUTED = 0xFF666B85.toInt()
    const val HAIRLINE = 0x266E55C9
    const val SKY_TOP = 0xFFFAFAFD.toInt()
    const val SKY_CALM_TOP = 0xFFF7F7FC.toInt()
    const val SKY_SHEET = 0xFFF5F6FB.toInt()
    const val CARD_FILL = 0xCCFFFFFF.toInt()
    const val FIELD_FILL = 0xE6FFFFFF.toInt()
    const val SKY_BLUE = 0xFF6E55C9.toInt()
    const val SKY_START = 0xFF6E55C9.toInt()
    const val SKY_DEEP = 0xFF28707F.toInt()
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
                w.insetsController?.setSystemBarsAppearance(WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS)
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

fun diveCardDrawable(d: Float, radiusDp: Float = 24f, strokeColor: Int = Color.WHITE, fillColor: Int = DivePalette.CARD_FILL): GradientDrawable =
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
            intArrayOf(0xFFFAFAFD.toInt(),0xFFF6F3FE.toInt(),0xFFF2FAFC.toInt()),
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
        if (alert) {
            wave.strokeWidth = side*.075f
            canvas.drawLine(cx,cy-r*.27f,cx,cy+r*.10f,wave)
            canvas.drawCircle(cx,cy+r*.34f,side*.04f,dot)
        } else if (live) {
            wave.strokeWidth = side*.075f
            val heights = floatArrayOf(.16f,.28f,.43f,.31f,.17f)
            val gap = side*.105f
            for (i in heights.indices) {
                val mod = 1f + .16f*sin((phase*2.0+i*.72).toDouble()).toFloat()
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
