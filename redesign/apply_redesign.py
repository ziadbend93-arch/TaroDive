from pathlib import Path
import re
source = Path(__file__).resolve().parents[1] / "source"
java = next(source.rglob("DiveTheme.kt"))
root = java.parents[6]
s = java.read_text()
palette = """object DivePalette {
    // TaroDive identity: graphite, mineral slate, muted teal and warm paper.
    const val INK = 0xFF202832.toInt()
    const val DETAIL = 0xFF59666D.toInt()
    const val MUTED = 0xFF7B8588.toInt()
    const val HAIRLINE = 0x18252D38
    const val SKY_TOP = 0xFFE7E6DF.toInt()
    const val SKY_CALM_TOP = 0xFFECEBE5.toInt()
    const val SKY_SHEET = 0xFFE7E6DF.toInt()
    const val CARD_FILL = 0xFFF7F6F1.toInt()
    const val FIELD_FILL = 0xFFF0EFE9.toInt()
    const val SKY_BLUE = 0xFF527C82.toInt()
    const val SKY_START = 0xFF527C82.toInt()
    const val SKY_DEEP = 0xFF426970.toInt()
    const val SKY_CYAN = 0xFF8FAEAA.toInt()
    const val SUN_GOLD = 0xFFC5A879.toInt()
    const val SUN_GLOW = 0xFFDCD2BC.toInt()
    const val CORAL = 0xFFB97868.toInt()
    const val CORAL_DEEP = 0xFF985E53.toInt()
    const val SEA = 0xFF527C82.toInt()
    const val SEA_LIGHT = 0xFF789B96.toInt()
    enum class Hue(val start: Int, val end: Int) {
        SKY(0xFFDCE7E3.toInt(), 0xFFB9CDC6.toInt()),
        SUN(0xFFE8E1D2.toInt(), 0xFFD5C5A8.toInt()),
        CORAL(0xFFEADBD5.toInt(), 0xFFD5B8AD.toInt()),
        CLOUD(0xFFDCE7E3.toInt(), 0xFFB9CDC6.toInt()),
        TEAL(0xFFD5E4DF.toInt(), 0xFFAFC9C1.toInt()),
    }
}"""
s = re.sub(r"object DivePalette \{.*?\n\}", palette, s, count=1, flags=re.S)
rebuild = """    private fun rebuild(bounds: Rect) {
        val w = bounds.width().toFloat().coerceAtLeast(1f)
        val h = bounds.height().toFloat().coerceAtLeast(1f)
        val r = min(w, h * 0.92f).coerceAtLeast(1f)
        val topColor = if (calm) DivePalette.SKY_CALM_TOP else DivePalette.SKY_TOP
        baseShader = LinearGradient(0f, 0f, 0f, h,
            intArrayOf(topColor, DivePalette.SKY_SHEET), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        bloomAzure = RadialGradient(w * 0.92f, h * 0.06f, r * 0.82f,
            intArrayOf(0x1C789B96, 0x00789B96), null, Shader.TileMode.CLAMP)
        bloomSun = RadialGradient(w * 0.06f, h * 0.84f, r * 0.72f,
            intArrayOf(0x12C5A879, 0x00C5A879), null, Shader.TileMode.CLAMP)
        bloomCyan = null
        bloomCoral = null
        lastW = bounds.width()
        lastH = bounds.height()
        lastCalm = calm
    }"""
s = re.sub(r"    private fun rebuild\(bounds: Rect\) \{.*?\n    \}", rebuild, s, count=1, flags=re.S)
s = re.sub(r"    private fun buildCloudPath\(cx: Float, cy: Float, side: Float\) \{.*?\n    \}", """    private fun buildCloudPath(cx: Float, cy: Float, side: Float) {
        cloudPath.reset()
        cloudPath.addCircle(cx, cy, side * 0.47f, Path.Direction.CW)
    }""", s, count=1, flags=re.S)
repls = {
    "0x45218DFA":"0x24527C82", "0x00218DFA":"0x00527C82", "0x38218DFA":"0x38527C82",
    "0x480D9488":"0x48527C82", "0x330C1E38":"0x24252D38", "0x160C1E38":"0x10252D38",
    "0x1D0C1E38":"0x1D252D38", "0x520C1E38":"0x52252D38",
    "0xFFFFAD33.toInt(), 0xFFF25A3B.toInt()":"0xFFB9C9C2.toInt(), 0xFF527C82.toInt()",
    "0xFFECF6FF.toInt()":"0xFFE6E9E3.toInt()",
    "0xFFB6D9F8.toInt(), 0xFF8CBCEB.toInt()":"0xFF789B96.toInt(), 0xFF527C82.toInt()",
    "0xFFF3F9FF.toInt()":"0xFFF7F6F1.toInt()",
    "intArrayOf(0xFF62D8FF.toInt(), DivePalette.SKY_BLUE, DivePalette.SKY_DEEP, 0xFFFCAB70.toInt())":"intArrayOf(0xFF789B96.toInt(), DivePalette.SKY_BLUE, DivePalette.SKY_DEEP)",
    "intArrayOf(0xFF4CEBD6.toInt(), DivePalette.SEA_LIGHT, DivePalette.SKY_BLUE, DivePalette.SUN_GOLD)":"intArrayOf(0xFF789B96.toInt(), DivePalette.SEA_LIGHT, DivePalette.SKY_BLUE)",
    "0xB8FFE4AD.toInt(), 0x00FFE4AD":"0x44789B96, 0x00789B96",
    "0xD46BE8FF.toInt(), 0x006BE8FF":"0x44789B96, 0x00789B96",
    "0xD8F0654A.toInt() else 0x9EF0654A.toInt(), 0x00F0654A":"0x44789B96 else 0x22789B96, 0x00789B96",
}
for old, new in repls.items():
    s = s.replace(old, new)
java.write_text(s)
styles = root / "app/src/main/res/values/styles.xml"
t = styles.read_text()
for old, new in {"#218DFA":"#527C82","#0D9488":"#789B96","#EFF7FE":"#E7E6DF","#0C1E38":"#202832","#CEEAFF":"#E7E6DF"}.items():
    t = t.replace(old, new)
t = t.replace('<item name="colorOnPrimary">#FFFFFF</item>', '<item name="colorOnPrimary">#F7F6F1</item>\n        <item name="colorTertiary">#C5A879</item>\n        <item name="android:fontFamily">sans</item>')
styles.write_text(t)
(root / "app/src/main/res/drawable/ic_launcher_background_sky.xml").write_text('''<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="#252D38" />
</shape>
''')
mark = '''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:fillColor="#527C82" android:pathData="M54,17 C74.4,17 91,33.6 91,54 C91,74.4 74.4,91 54,91 C33.6,91 17,74.4 17,54 C17,33.6 33.6,17 54,17 Z" />
    <path android:fillColor="#F7F6F1" android:pathData="M29,38 L79,38 L79,47 L60,47 L60,76 L49,76 L49,47 L29,47 Z" />
    <path android:fillColor="#C5A879" android:pathData="M68,58 L82,68 L68,78 L68,69 L57,69 L57,60 L68,60 Z" />
</vector>
'''
(root / "app/src/main/res/drawable/ic_tarodive_mark.xml").write_text(mark)
for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
    p = root / "app/src/main/res/mipmap-anydpi-v26" / name
    p.write_text(p.read_text().replace("@drawable/ic_launcher_foreground", "@drawable/ic_tarodive_mark"))


# ---- Full TaroDive reference-screen implementation ----
import base64
from PIL import Image, ImageFilter

PROJECT = next(Path("source").rglob("app/src/main/java/app/phonedive/DiveTheme.kt")).parents[6]
MAIN = PROJECT / "app/src/main/java/app/phonedive/MainActivity.kt"
THEME = PROJECT / "app/src/main/java/app/phonedive/DiveTheme.kt"
RES = PROJECT / "app/src/main/res"

# The original artwork is stored losslessly as base64 in the redesign branch.
logo_b64 = Path("redesign/assets/tarodive-logo.jpg.b64").read_text().strip()
logo_path = Path("redesign/assets/tarodive-logo.jpg")
logo_path.parent.mkdir(parents=True, exist_ok=True)
logo_path.write_bytes(base64.b64decode(logo_b64))
logo = Image.open(logo_path).convert("RGB")
# Keep the entire approved artwork for the launcher icon.
for folder, size in [("mipmap-mdpi",48),("mipmap-hdpi",72),("mipmap-xhdpi",96),
                     ("mipmap-xxhdpi",144),("mipmap-xxxhdpi",192)]:
    dest = RES / folder
    dest.mkdir(parents=True, exist_ok=True)
    icon = logo.resize((size,size), Image.Resampling.LANCZOS)
    icon.save(dest / "ic_launcher.png", optimize=True)
    icon.save(dest / "ic_launcher_round.png", optimize=True)

# Isolate the glass TaroDive mark from the artwork for use in the app header,
# permission/setup emblem, adaptive icon foreground and pointer.
mark = logo.crop((210,205,825,810)).convert("RGBA")
pix = mark.load()
for y in range(mark.height):
    for x in range(mark.width):
        r,g,b,a = pix[x,y]
        hi,lo = max(r,g,b),min(r,g,b)
        sat = (hi-lo)/max(hi,1)
        # The mark is the bright, low-saturation glass object; suppress the neon backdrop.
        alpha = max(0,min(255,int((hi-135)*2.7))) if sat < 0.34 else 0
        # preserve soft glass edges and translucent inner facets
        pix[x,y] = (r,g,b,alpha)
mark = mark.filter(ImageFilter.GaussianBlur(0.35))
mark.save(RES / "drawable-nodpi/ic_launcher_foreground.png", optimize=True)
mark.resize((256,256), Image.Resampling.LANCZOS).save(RES / "drawable-nodpi/ic_cursor_glider.png", optimize=True)

# TaroDive's dark aurora palette and glass surfaces, matching the reference screenshots.
palette = r'''object DivePalette {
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
}'''
s = THEME.read_text()
s = re.sub(r'object DivePalette \{.*?\n\}', palette, s, count=1, flags=re.S)
# Make the status/navigation glyphs white over the dark aurora.
s = s.replace('val flags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or\n                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS',
              'val flags = 0')
# Replace the original airplane painter with the glass TaroDive mark style.
painter = r'''internal object DiveGliderPainter {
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
}'''
s = re.sub(r'internal object DiveGliderPainter \{.*?\n\}', painter, s, count=1, flags=re.S)
# Replace the cloud with the circular glass orb and animated listening waveform from the reference.
cloud = r'''class DiveCloudView(context: Context) : View(context) {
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
}'''
s = re.sub(r'class DiveCloudView\(context: Context\) : View\(context\) \{.*\Z', cloud + "\n", s, count=1, flags=re.S)
THEME.write_text(s)

# Update the launcher adaptive icon to use the isolated, original glass mark.
for name in ("ic_launcher.xml","ic_launcher_round.xml"):
    p = RES / "mipmap-anydpi-v26" / name
    if p.exists():
        p.write_text('''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background_sky" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
''')
(RES / "drawable/ic_launcher_background_sky.xml").write_text('''<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <gradient android:angle="135" android:startColor="#21133A" android:centerColor="#49306A" android:endColor="#16485E" />
</shape>
''')
# Listening icon: clean five-bar waveform inside a circle, matching the hero orb.
(RES / "drawable/ic_mic.xml").write_text('''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">
    <path android:fillColor="#00FFFFFF" android:strokeColor="#FFFFFFFF" android:strokeWidth="1.7" android:pathData="M12,2.8 A9.2,9.2 0,1 0,12.01 2.8" />
    <path android:fillColor="#FFFFFFFF" android:pathData="M5.7,11.2 C5.7,10.4 6.9,10.4 6.9,11.2 L6.9,13 C6.9,13.8 5.7,13.8 5.7,13 Z M8.8,8.5 C8.8,7.4 10.1,7.4 10.1,8.5 L10.1,15.5 C10.1,16.6 8.8,16.6 8.8,15.5 Z M11.4,5.8 C11.4,4.6 12.8,4.6 12.8,5.8 L12.8,18.2 C12.8,19.4 11.4,19.4 11.4,18.2 Z M14.2,8.5 C14.2,7.4 15.5,7.4 15.5,8.5 L15.5,15.5 C15.5,16.6 14.2,16.6 14.2,15.5 Z M17.1,11.2 C17.1,10.4 18.3,10.4 18.3,11.2 L18.3,13 C18.3,13.8 17.1,13.8 17.1,13 Z" />
</vector>
''')
# The quick-send control and the large listening orb now share the same cool glass identity.
main = MAIN.read_text()
main = main.replace('heroStage.addView(heroCloud, LinearLayout.LayoutParams(dp(184f), dp(184f))',
                    'heroStage.addView(heroCloud, LinearLayout.LayoutParams(dp(148f), dp(148f))')
MAIN.write_text(main)

# Dark Material theme for system-owned permission and dialog surfaces.
styles = RES / "values/styles.xml"
st = styles.read_text()
for old,new in {
    "#218DFA":"#9A6BFF","#FFFFFF":"#F7F3FF","#0D9488":"#57D4DB",
    "#EFF7FE":"#302E48","#0C1E38":"#F7F3FF","#CEEAFF":"#17102F",
}.items(): st = st.replace(old,new)
st = st.replace('<item name="android:windowLightStatusBar">true</item>','<item name="android:windowLightStatusBar">false</item>')
st = st.replace('<item name="android:windowLightNavigationBar">true</item>','<item name="android:windowLightNavigationBar">false</item>')
st = st.replace('<item name="colorSurface">#302E48</item>','<item name="colorSurface">#302E48</item>\n        <item name="colorOnSurface">#F7F3FF</item>\n        <item name="android:windowBackground">#17102F</item>')
styles.write_text(st)


# Final pass: ensure the page canvas itself matches the purple/pink/cyan aurora reference.
s = THEME.read_text()
aurora_rebuild = r'''    private fun rebuild(bounds: Rect) {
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
    }'''
s = re.sub(r'    private fun rebuild\(bounds: Rect\) \{.*?\n    \}', aurora_rebuild, s, count=1, flags=re.S)
s = s.replace('w.insetsController?.setSystemBarsAppearance(flags, flags)',
              'w.insetsController?.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS)')
THEME.write_text(s)

# Keep Android-owned dialogs and permission-related windows on the same dark palette.
(RES / "values/styles.xml").write_text('''<resources>
    <style name="Theme.PhoneDive" parent="Theme.Material3.Light.NoActionBar">
        <item name="colorPrimary">#9A6BFF</item>
        <item name="colorOnPrimary">#F7F3FF</item>
        <item name="colorSecondary">#57D4DB</item>
        <item name="colorTertiary">#E0B6D0</item>
        <item name="colorSurface">#302E48</item>
        <item name="colorOnSurface">#F7F3FF</item>
        <item name="android:windowBackground">#17102F</item>
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowLightStatusBar">false</item>
        <item name="android:windowLightNavigationBar">false</item>
    </style>
    <style name="Theme.PhoneDive.Dialog" parent="Theme.Material3.Dark.Dialog">
        <item name="android:windowBackground">@android:color/transparent</item>
        <item name="android:windowIsTranslucent">true</item>
        <item name="android:windowNoTitle">true</item>
    </style>
</resources>
''')
