from pathlib import Path
import re
source = Path(__file__).resolve().parents[1] / "source"
java = next(source.rglob("DiveTheme.kt"))
root = java.parents[5]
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
