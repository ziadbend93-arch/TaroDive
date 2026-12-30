package app.phonedive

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
 * PhoneDive Sky & Origami design system for Android.
 * Applies Mobile Dive's dreamy sky gradient canvas, floating 6-lobe glass cloud,
 * frosted cloud-white cards, and capsule buttons — recolored from PhoneDive's own App Icon
 * (sky blue #218DFA -> cyan #4CC2F9, sunlit golden glow #FFE4AD, origami amber-coral #F5AD3D -> #F0654A).
 */
object DivePalette {
    // TaroDive identity: exact aurora-glass palette from the supplied reference screens.
    const val INK = 0xFFF7F3FF.toInt()
    const val DETAIL = 0xFFD0C9DF.toInt()
    const val MUTED = 0xFFA9A1BC.toInt()
    const val HAIRLINE = 0x42FFFFFF
    const val SKY_TOP = 0xFF17102F.toInt()
    const val SKY_CALM_TOP = 0xFF1B1233.toInt()
    const val SKY_SHEET = 0xFF101A34.toInt()
    const val CARD_FILL = 0xB832304B.toInt()
    const val FIELD_FILL = 0xB52B2D49.toInt()
    const val SKY_BLUE = 0xFF9A6BFF.toInt()
    const val SKY_START = 0xFF9A5BCE.toInt()
    const val SKY_DEEP = 0xFF42B9D0.toInt()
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
                w.insetsController?.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS)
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

/**
 * Full-bleed atmospheric sky canvas matching Mobile Dive's FlightSky architecture,
 * colored from PhoneDive's own App Icon (azure zenith, warm sunlight halo, lower cyan mist, whisper of coral).
 */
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
            intArrayOf(0xFF17102F.toInt(),0xFF24143F.toInt(),0xFF101A34.toInt()),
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

/** Shared Origami Paper Glider vector painter (directly matching PhoneDive's App Icon). */
internal object DiveGliderPainter {
    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
    }
    fun draw(canvas: Canvas, left: Float, top: Float, size: Float, outlined: Boolean = false) {
        fun x(v: Float) = left + size * v
        fun y(v: Float) = top + size * v
        paint.shader = RadialGradient(x(.48f),y(.32f),size*.82f,
            intArrayOf(0xFFFDFBFF.toInt(),0xFFB9D8F5.toInt(),0xFF8B79D8.toInt()),
            null,Shader.TileMode.CLAMP)
        path.reset()
        path.moveTo(x(.08f),y(.42f)); path.lineTo(x(.91f),y(.70f))
        path.lineTo(x(.43f),y(.91f)); path.quadTo(x(.36f),y(.93f),x(.32f),y(.84f))
        path.close(); canvas.drawPath(path,paint)
        paint.shader = LinearGradient(x(.40f),y(.46f),x(.91f),y(.70f),
            0xFFE9F8FF.toInt(),0xFF64C9DD.toInt(),Shader.TileMode.CLAMP)
        path.reset(); path.moveTo(x(.40f),y(.46f)); path.lineTo(x(.91f),y(.70f))
        path.lineTo(x(.32f),y(.59f)); path.close(); canvas.drawPath(path,paint)
        paint.shader = LinearGradient(x(.49f),y(.13f),x(.90f),y(.70f),
            0xFFFFFFFF.toInt(),0xFFB9D9F4.toInt(),Shader.TileMode.CLAMP)
        path.reset(); path.moveTo(x(.49f),y(.13f)); path.lineTo(x(.91f),y(.70f))
        path.lineTo(x(.39f),y(.47f)); path.close(); canvas.drawPath(path,paint)
        paint.shader = null
        if (outlined) {
            edge.color = 0xC9FFFFFF.toInt(); edge.strokeWidth = (size*.025f).coerceAtLeast(1.2f)
            canvas.drawPath(path,edge)
        }
    }
}

/** Crisp vector header wordmark emblem showing PhoneDive's Origami Glider. */
class DiveGliderView(context: Context) : View(context) {
    override fun onDraw(canvas: Canvas) {
        val side = min(width, height).toFloat()
        if (side <= 0f) return
        DiveGliderPainter.draw(canvas, (width - side) / 2f, (height - side) / 2f, side, outlined = true)
    }
}

/**
 * Floating 6-lobe scalloped glass cloud emblem inspired by Mobile Dive's FlightCloud,
 * rendered in PhoneDive's AppIcon sky-blue, sunlit gold, and coral-amber palette with
 * the Origami Paper Glider floating inside. Gently hovers at rest and spins on tap.
 */
class DiveCloudView(context: Context) : View(context) {
    var live: Boolean = false
        set(value) { if (field != value) { field = value; invalidate() } }
    var alert: Boolean = false
        set(value) { if (field != value) { field = value; invalidate() } }
    private var phase = 0f
    private var spinTurns = 0f
    private var animator: ValueAnimator? = null
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wave = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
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
        fill.shader = RadialGradient(cx-r*.22f,cy-r*.35f,r*1.75f,
            intArrayOf(0xC9FFFFFF.toInt(),0x7A9B9CE8,0x3656C6D8,0x18504C9B),
            floatArrayOf(0f,.24f,.68f,1f),Shader.TileMode.CLAMP)
        canvas.drawCircle(cx,cy,r,fill)
        fill.shader = RadialGradient(cx-r*.32f,cy-r*.42f,r*.64f,
            intArrayOf(0x8FFFFFFF.toInt(),0x00FFFFFF),null,Shader.TileMode.CLAMP)
        canvas.drawCircle(cx,cy,r,fill)
        rim.color = 0x9EFFFFFF.toInt(); rim.strokeWidth = side*.025f
        canvas.drawCircle(cx,cy,r*.985f,rim)
        rim.color = 0x42FFFFFF; rim.strokeWidth = side*.065f
        canvas.drawCircle(cx,cy,r*.92f,rim)
        if (alert) {
            wave.strokeWidth = side*.075f
            canvas.drawLine(cx,cy-r*.27f,cx,cy+r*.10f,wave)
            canvas.drawCircle(cx,cy+r*.34f,side*.025f,fill.apply { color = Color.WHITE; shader = null })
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
            val mark = side*.69f
            canvas.save(); canvas.rotate(-5f,cx,cy)
            DiveGliderPainter.draw(canvas,cx-mark/2f,cy-mark/2f,mark,true)
            canvas.restore()
        }
        canvas.restore()
    }
}
