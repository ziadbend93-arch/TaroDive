package app.tarodive

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.LinearGradient
import android.graphics.Canvas
import android.graphics.SweepGradient
import android.graphics.Matrix
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Minimal, clear pill states — IDLE and WAKE collapse into a sleek 44dp orb with zero text clutter. */
enum class AgentState(val color: Int, val labelRes: Int) {
    IDLE(0xFF666B85.toInt(), 0),
    WAKE(0xFF8D79D7.toInt(), 0),
    LISTENING(0xFF6E55C9.toInt(), R.string.state_listening),
    FOLLOW_UP(0xFF3E9FB4.toInt(), R.string.state_follow_up),
    HEARING(0xFF4DBBD0.toInt(), R.string.state_listening),
    FINISHING(0xFF4DBBD0.toInt(), R.string.state_processing),
    THINKING(0xFFD9649A.toInt(), R.string.state_thinking),
    ACTING(0xFF28707F.toInt(), R.string.state_acting),
    WAITING(0xFFB85F83.toInt(), R.string.state_confirm),
    RECORDING(0xFFC4456B.toInt(), R.string.state_recording),
    DONE(0xFF28707F.toInt(), R.string.state_done),
}

/**
 * Accessibility overlay suite (zero "draw over other apps" permission needed):
 * 1. Full-screen touch-transparent Canvas: expressive edge-flipping cursor, tap ripples, rings, boxes, arrows,
 *    contrast-rimmed vector ink strokes, status bubble, and silky-smooth non-resizing capsule pill.
 * 2. Fixed-size Pill Touch Target: tap to talk/stop, swipe-left for inline Command/Mode bar, drag vertically, long-press to end.
 * 3. Smart Anchored Movable Answer Card with Follow-up, Copy & Neural Speak.
 * 4. Inline Quick Command & Mic Mode Bar (type or switch Smart PTT / Live / Silent over any app).
 * 5. Risky-Action Confirm Card with Yes/No buttons.
 */
class Overlay(private val svc: AgentService) {
    private val wm = svc.getSystemService(WindowManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val density = svc.resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    private val canvasView = CanvasView(svc)
    private val pill = PillView(svc)
    private var shown = false
    private var pillParams: WindowManager.LayoutParams? = null
    private var confirmCard: View? = null
    private var confirmAnimator: ValueAnimator? = null
    private var confirmTick: Runnable? = null
    private var answerCard: View? = null
    private var commandBar: View? = null
    private var endPill: View? = null

    fun show() {
        DivePalette.use(svc)
        if (shown) return
        shown = true
        dismissEndPill()
        canvasView.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        pill.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        val full = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            setFitInsetsTypes(0)
            title = "TaroDive canvas"
        }
        wm.addView(canvasView, full)
        val (_, h) = svc.screen.size()
        pillParams = WindowManager.LayoutParams(
            dp(DROP_W).toInt(), dp(DROP_H).toInt(), WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = 0
            y = (h * 0.55f).toInt()
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            setFitInsetsTypes(0)
            title = "TaroDive pill"
        }
        wm.addView(pill, pillParams)
    }

    fun hide() {
        if (!shown) return
        shown = false
        runCatching { wm.removeView(canvasView) }
        runCatching { wm.removeView(pill) }
        hideConfirm()
        hideAnswer()
        hideCommandBar()
        canvasView.reset()
    }

    /** Non-interactive 5-second session-end pill that outlives VoiceService (Joyride pattern). */
    fun showEndPill(message: String, durationMs: Long = 5_000L) = main.post {
        hide()
        dismissEndPill()
        if (!svc.isDeviceInteractiveAndUnlocked()) return@post
        val notice = TextView(svc).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            background = GradientDrawable().apply {
                setColor(DivePalette.OVERLAY_FILL)
                cornerRadius = dp(24f)
                setStroke(maxOf(1, dp(1f).toInt()), 0x406E55C9)
            }
            text = message
            textSize = 13.5f
            setTextColor(DivePalette.INK)
            setPadding(dp(16f).toInt(), dp(8f).toInt(), dp(16f).toInt(), dp(8f).toInt())
            gravity = Gravity.CENTER
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(42f).toInt()
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            title = "TaroDive session end"
        }
        runCatching {
            wm.addView(notice, lp)
            endPill = notice
            notice.postDelayed({ if (endPill === notice) dismissEndPill() }, durationMs)
        }.onFailure { L.w(AgentService.TAG, "end message not shown: ${it.message}") }
    }

    private fun dismissEndPill() {
        val view = endPill ?: return
        endPill = null
        runCatching { if (view.parent != null) wm.removeViewImmediate(view) }
    }

    // ---- Smart Anchored Movable Answer Card (ported from Freedive AnswerPlacement + AnswerOverlay) ----

    @SuppressLint("ClickableViewAccessibility")
    private var answerInput: EditText? = null

    fun showAnswer(text: String, anchorBounds: Rect? = null, onFollowUp: (String) -> Unit) = main.post {
        DivePalette.use(svc)
        hideAnswerNow()
        val uiRes = Strings.of(svc, svc.prefs)
        val uiRtl = Strings.isRtl(svc.prefs.appLanguage)
        val textRtl = Words.hasArabic(text)
        val (sw, sh) = svc.screen.size()
        val box = LinearLayout(svc).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            orientation = LinearLayout.VERTICAL
            val pad = dp(14f).toInt()
            setPadding(pad, dp(10f).toInt(), pad, pad)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                DivePalette.GLASS
            ).apply {
                setStroke(dp(1.2f).toInt(), 0x887FE4F2.toInt())
                cornerRadius = dp(24f)
            }
            layoutDirection = if (uiRtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }

        // Minimal draggable header with hairline grab pill + Copy / Speak / Close.
        val header = LinearLayout(svc).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val grab = View(svc).apply {
            background = GradientDrawable().apply { setColor(0x406E55C9); cornerRadius = dp(3f) }
        }
        val grabWrap = LinearLayout(svc).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(grab, LinearLayout.LayoutParams(dp(34f).toInt(), dp(4f).toInt()))
            layoutParams = LinearLayout.LayoutParams(0, dp(24f).toInt(), 1f)
        }
        fun smallBtn(label: String, onClick: () -> Unit) = TextView(svc).apply {
            this.text = label
            textSize = 12f
            setTextColor(DivePalette.DETAIL)
            setPadding(dp(10f).toInt(), dp(5f).toInt(), dp(10f).toInt(), dp(5f).toInt())
            background = GradientDrawable().apply { setColor(0x146E55C9); cornerRadius = dp(10f) }
            setOnClickListener { it.diveTick(); onClick() }
        }
        header.addView(grabWrap)
        header.addView(smallBtn(uiRes.getString(R.string.btn_copy)) {
            svc.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("TaroDive", text))
            Toast.makeText(svc, uiRes.getString(R.string.toast_copied), Toast.LENGTH_SHORT).show()
        })
        header.addView(View(svc), LinearLayout.LayoutParams(dp(6f).toInt(), 1))
        header.addView(smallBtn(uiRes.getString(R.string.btn_speak)) { svc.voice.say(text, force = true) })
        header.addView(View(svc), LinearLayout.LayoutParams(dp(6f).toInt(), 1))
        header.addView(smallBtn("✕") { hideAnswer() })
        box.addView(header)

        // Scrollable answer body.
        val scroll = ScrollView(svc).apply {
            isVerticalScrollBarEnabled = true
            addView(TextView(svc).apply {
                this.text = text
                textSize = 16f
                setTextColor(DivePalette.INK)
                setLineSpacing(dp(3f), 1f)
                setPadding(0, dp(8f).toInt(), 0, dp(8f).toInt())
                textDirection = if (textRtl) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
            })
        }
        box.addView(scroll, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(4f).toInt()
        })

        // Inline follow-up row.
        val followRow = LinearLayout(svc).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val input = EditText(svc).apply {
            answerInput = this
            hint = uiRes.getString(R.string.hint_follow_up)
            setHintTextColor(DivePalette.MUTED)
            setTextColor(DivePalette.INK)
            textSize = 14f
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEND
            setPadding(dp(12f).toInt(), dp(8f).toInt(), dp(12f).toInt(), dp(8f).toInt())
            background = GradientDrawable().apply { setColor(DivePalette.FIELD_SOLID); cornerRadius = dp(12f) }
        }
        val sendBtn = TextView(svc).apply {
            this.text = uiRes.getString(R.string.btn_send)
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(dp(14f).toInt(), dp(9f).toInt(), dp(14f).toInt(), dp(9f).toInt())
            background = GradientDrawable().apply { setColor(DivePalette.SKY_BLUE); cornerRadius = dp(14f) }
            setOnClickListener {
                val q = input.text.toString().trim()
                if (q.isNotEmpty()) { hideAnswer(); onFollowUp(q) }
            }
        }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) { sendBtn.performClick(); true } else false
        }
        followRow.addView(input, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8f).toInt() })
        followRow.addView(sendBtn)
        box.addView(followRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6f).toInt() })

        // Smart placement: avoid covering the anchored element AND avoid colliding with the right-edge pill!
        val placeAtTop = anchorBounds == null || anchorBounds.centerY() > sh / 2
        val params = WindowManager.LayoutParams(
            (sw * 0.92f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = if (placeAtTop) dp(72f).toInt() else (sh * 0.70f).toInt()
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
            title = "TaroDive answer"
        }

        // Drag header to reposition anywhere vertically.
        var startY = 0; var downY = 0f
        header.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downY = ev.rawY; startY = params.y; true }
                MotionEvent.ACTION_MOVE -> {
                    params.y = (startY + (ev.rawY - downY)).toInt().coerceIn(dp(40f).toInt(), sh - dp(160f).toInt())
                    runCatching { wm.updateViewLayout(box, params) }
                    true
                }
                else -> false
            }
        }
        runCatching { wm.addView(box, params); answerCard = box; box.diveEnter() }
    }

    private fun hideAnswerNow() {
        answerCard?.let { runCatching { wm.removeView(it) } }
        answerCard = null
        answerInput = null
    }

    fun hideAnswer() = main.post { hideAnswerNow() }

    /** Closes the card when its reply ends, unless the user types a follow-up in it. */
    fun hideSpokenAnswer() = main.post {
        val typing = answerInput?.let { it.hasFocus() || it.text.isNotEmpty() } == true
        if (!typing) hideAnswerNow()
    }

    /** The card takes the focus from the app below it. Returns true when a card was open. */
    suspend fun closeAnswer(): Boolean = withContext(Dispatchers.Main) {
        val open = answerCard != null
        hideAnswerNow()
        open
    }

    // ---- Inline Command & Mic-Mode Bar (swipe pill left OR tap pill in Silent Type mode) ----

    fun toggleCommandBar() = main.post { if (commandBar != null) hideCommandBarNow() else showCommandBarNow() }
    fun showCommandBar() = main.post { showCommandBarNow() }
    fun hideCommandBar() = main.post { hideCommandBarNow() }

    private fun hideCommandBarNow() {
        commandBar?.let { runCatching { wm.removeView(it) } }
        commandBar = null
    }

    private fun showCommandBarNow() {
        DivePalette.use(svc)
        hideCommandBarNow()
        val uiRes = Strings.of(svc, svc.prefs)
        val uiRtl = Strings.isRtl(svc.prefs.appLanguage)
        val (sw, _) = svc.screen.size()
        val box = LinearLayout(svc).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            orientation = LinearLayout.VERTICAL
            val pad = dp(14f).toInt()
            setPadding(pad, dp(12f).toInt(), pad, pad)
            background = GradientDrawable().apply {
                setColor(DivePalette.OVERLAY_FILL)
                setStroke(dp(1f).toInt(), 0x406E55C9)
                cornerRadius = dp(22f)
            }
            layoutDirection = if (uiRtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }

        // Row 1: 1-Tap Mic Mode Switcher (Smart PTT / Hands-Free Live / Silent Type) + Clear + Close.
        val modes = LinearLayout(svc).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        fun modeChip(id: String, label: String): TextView {
            val active = svc.prefs.micMode == id
            return TextView(svc).apply {
                text = label; textSize = 12f
                setTypeface(typeface, if (active) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (active) Color.WHITE else DivePalette.DETAIL)
                setPadding(dp(10f).toInt(), dp(6f).toInt(), dp(10f).toInt(), dp(6f).toInt())
                background = GradientDrawable().apply {
                    setColor(if (active) DivePalette.SKY_BLUE else DivePalette.FIELD_SOLID)
                    cornerRadius = dp(14f)
                }
                setOnClickListener {
                    svc.prefs.micMode = id
                    svc.applySettings()
                    hideCommandBarNow()
                    agentText(when (id) {
                        "smart" -> uiRes.getString(R.string.overlay_mode_smart)
                        "wake" -> uiRes.getString(R.string.overlay_mode_wake)
                        "live" -> uiRes.getString(R.string.overlay_mode_live)
                        else -> uiRes.getString(R.string.overlay_mode_type)
                    }, 1600)
                }
            }
        }
        modes.addView(modeChip("smart", uiRes.getString(R.string.overlay_chip_smart)))
        modes.addView(View(svc), LinearLayout.LayoutParams(dp(5f).toInt(), 1))
        modes.addView(modeChip("wake", uiRes.getString(R.string.overlay_chip_wake)))
        modes.addView(View(svc), LinearLayout.LayoutParams(dp(5f).toInt(), 1))
        modes.addView(modeChip("live", uiRes.getString(R.string.overlay_chip_live)))
        modes.addView(View(svc), LinearLayout.LayoutParams(dp(5f).toInt(), 1))
        modes.addView(modeChip("type", uiRes.getString(R.string.overlay_chip_type)))
        modes.addView(View(svc), LinearLayout.LayoutParams(0, 1, 1f))
        modes.addView(TextView(svc).apply {
            text = "✕"; textSize = 15f; setTextColor(DivePalette.MUTED); setPadding(dp(8f).toInt(), dp(4f).toInt(), dp(4f).toInt(), dp(4f).toInt())
            setOnClickListener { hideCommandBarNow() }
        })
        box.addView(modes)

        // Row 2: Type any command over any app.
        val row = LinearLayout(svc).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val input = EditText(svc).apply {
            hint = uiRes.getString(R.string.hint_type_command)
            setHintTextColor(DivePalette.MUTED)
            setTextColor(DivePalette.INK)
            textSize = 15f
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_GO
            setPadding(dp(12f).toInt(), dp(10f).toInt(), dp(12f).toInt(), dp(10f).toInt())
            background = GradientDrawable().apply { setColor(DivePalette.FIELD_SOLID); cornerRadius = dp(14f) }
        }
        val goBtn = TextView(svc).apply {
            text = uiRes.getString(R.string.btn_run)
            textSize = 14f; setTypeface(typeface, Typeface.BOLD); setTextColor(Color.WHITE)
            setPadding(dp(16f).toInt(), dp(10f).toInt(), dp(16f).toInt(), dp(10f).toInt())
            background = GradientDrawable().apply { setColor(DivePalette.SKY_DEEP); cornerRadius = dp(14f) }
            setOnClickListener {
                val cmd = input.text.toString().trim()
                hideCommandBarNow()
                if (cmd.isNotEmpty()) svc.agent.handle(cmd)
            }
        }
        input.setOnEditorActionListener { _, id, _ ->
            if (id == EditorInfo.IME_ACTION_GO || id == EditorInfo.IME_ACTION_DONE) { goBtn.performClick(); true } else false
        }
        row.addView(input, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(8f).toInt() })
        row.addView(goBtn)
        box.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10f).toInt() })

        val params = WindowManager.LayoutParams(
            (sw * 0.94f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(90f).toInt()
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
            title = "TaroDive command bar"
        }
        runCatching { wm.addView(box, params); commandBar = box; box.diveEnter(); input.requestFocus() }
    }

    // ---- Confirm Card (6s auto-proceed countdown or manual explicit confirm for passwords) ----

    fun showConfirm(question: String, yes: String, no: String, autoProceedSec: Int = 6) = main.post {
        DivePalette.use(svc)
        hideConfirmNow()
        val uiRes = Strings.of(svc, svc.prefs)
        val rtl = Words.hasArabic(question) || Strings.isRtl(svc.prefs.appLanguage)
        val isAuto = autoProceedSec > 0
        val box = LinearLayout(svc).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            orientation = LinearLayout.VERTICAL
            val pad = dp(16f).toInt(); setPadding(pad, pad, pad, dp(12f).toInt())
            background = GradientDrawable().apply {
                setColor(DivePalette.OVERLAY_FILL)
                setStroke(dp(1.5f).toInt(), if (isAuto) 0xCC9B6BB7.toInt() else 0xAAB85F83.toInt())
                cornerRadius = dp(22f)
            }
            layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        box.addView(TextView(svc).apply {
            text = question; textSize = 17f; setTypeface(typeface, Typeface.BOLD); setTextColor(DivePalette.INK)
            textDirection = if (rtl) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
        })
        val subtitle = TextView(svc).apply {
            text = if (isAuto) uiRes.getString(R.string.confirm_countdown_fmt, autoProceedSec)
                   else uiRes.getString(R.string.confirm_say_yes_no)
            textSize = 12.5f; setTextColor(if (isAuto) 0xFF7A4F96.toInt() else DivePalette.MUTED)
            textDirection = if (rtl) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
            setPadding(0, dp(4f).toInt(), 0, 0)
        }
        box.addView(subtitle)

        var progressFill: View? = null
        if (isAuto) {
            val track = LinearLayout(svc).apply {
                background = GradientDrawable().apply { setColor(DivePalette.FIELD_SOLID); cornerRadius = dp(4f) }
            }
            val fill = View(svc).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(DivePalette.SKY_BLUE, DivePalette.CORAL)
                ).apply { cornerRadius = dp(4f) }
            }
            track.addView(fill, LinearLayout.LayoutParams(0, dp(6f).toInt(), 1f))
            box.addView(track, LinearLayout.LayoutParams(-1, dp(6f).toInt()).apply { topMargin = dp(10f).toInt() })
            progressFill = fill
        }

        val row = LinearLayout(svc).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END }
        fun button(label: String, color: Int, answer: Boolean) = Button(svc).apply {
            text = label; isAllCaps = false; textSize = 14.5f; setTypeface(typeface, Typeface.BOLD); setTextColor(Color.WHITE)
            background = GradientDrawable().apply { setColor(color); cornerRadius = dp(14f) }
            setOnClickListener { it.diveTick(); hideConfirm(); svc.agent.confirmTapped(answer) }
        }
        val cancelLabel = if (isAuto) uiRes.getString(R.string.btn_cancel) else no
        val proceedLabel = if (isAuto) uiRes.getString(R.string.confirm_proceed_now) else yes
        row.addView(
            button(cancelLabel, 0xFFC4456B.toInt(), false),
            LinearLayout.LayoutParams(0, dp(44f).toInt(), 1f).apply { marginEnd = dp(10f).toInt() }
        )
        row.addView(
            button(proceedLabel, if (isAuto) DivePalette.SKY_DEEP else DivePalette.SKY_BLUE, true),
            LinearLayout.LayoutParams(0, dp(44f).toInt(), 1f)
        )
        box.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12f).toInt() })
        val p = WindowManager.LayoutParams(
            (svc.screen.size().first * 0.9f).toInt(), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; y = dp(120f).toInt(); title = "TaroDive confirm" }
        runCatching { wm.addView(box, p); confirmCard = box; box.diveEnter() }

        if (isAuto) {
            val totalMs = autoProceedSec * 1000L
            val startedAt = SystemClock.uptimeMillis()
            val anim = ValueAnimator.ofFloat(1f, 0f).apply {
                duration = totalMs
                interpolator = android.view.animation.LinearInterpolator()
                addUpdateListener { va ->
                    val frac = (va.animatedValue as Float).coerceIn(0f, 1f)
                    progressFill?.let { f ->
                        val lp = f.layoutParams as? LinearLayout.LayoutParams ?: return@let
                        lp.weight = frac.coerceAtLeast(0.001f)
                        f.layoutParams = lp
                        (f.parent as? LinearLayout)?.weightSum = 1f
                    }
                }
                start()
            }
            confirmAnimator = anim
            val tick = object : Runnable {
                override fun run() {
                    if (confirmCard == null) return
                    val leftMs = totalMs - (SystemClock.uptimeMillis() - startedAt)
                    val secLeft = ((leftMs + 999L) / 1000L).toInt().coerceAtLeast(0)
                    subtitle.text = uiRes.getString(R.string.confirm_countdown_fmt, secLeft)
                    if (leftMs > 0L) main.postDelayed(this, 250L)
                }
            }
            confirmTick = tick
            main.postDelayed(tick, 250L)
        }
    }

    private fun hideConfirmNow() {
        confirmAnimator?.cancel(); confirmAnimator = null
        confirmTick?.let { main.removeCallbacks(it) }; confirmTick = null
        confirmCard?.let { runCatching { wm.removeView(it) } }; confirmCard = null
    }

    fun hideConfirm() = main.post { hideConfirmNow() }

    suspend fun <T> hiddenWhile(block: suspend () -> T): T {
        if (!shown) return block()
        canvasView.visibility = View.INVISIBLE
        pill.visibility = View.INVISIBLE
        delay(34)
        try { return block() } finally {
            canvasView.visibility = View.VISIBLE
            pill.visibility = View.VISIBLE
        }
    }

    suspend fun passThrough(on: Boolean, x: Float = -1f, y: Float = -1f) {
        withContext(Dispatchers.Main) {
            val p = pillParams ?: return@withContext
            if (!shown) return@withContext
            p.flags = if (on) p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            val margin = dp(16f)
            val at = IntArray(2).also(pill::getLocationOnScreen)
            if (on && x >= at[0] - margin && x <= at[0] + pill.width + margin && y >= at[1] - margin && y <= at[1] + pill.height + margin) {
                val h = svc.screen.size().second
                val shift = (pill.height + dp(56f)).toInt()
                p.y = if (p.y + shift + pill.height < h - dp(80f)) p.y + shift else p.y - shift
            }
            runCatching { wm.updateViewLayout(pill, p) }
            canvasView.invalidate()
        }
        if (on) delay(34)
    }

    // ---- State & Visual Dispatch ----

    private var lastChange = 0L
    private var pending: AgentState? = null
    private val applyPending = Runnable { pending?.let { pending = null; lastChange = SystemClock.uptimeMillis(); pill.show(it, pendingDetail) }; pendingDetail = null }
    private var pendingDetail: String? = null

    fun state(s: AgentState) = main.post {
        if ((pending ?: pill.state) == s) return@post
        pending = s
        main.removeCallbacks(applyPending)
        val wait = lastChange + MIN_DWELL_MS - SystemClock.uptimeMillis()
        if (wait <= 0) applyPending.run() else main.postDelayed(applyPending, wait)
    }
    val state get() = pending ?: pill.state

    fun detail(text: String?) = main.post {
        if (pending == null) pill.show(pill.state, text?.take(34)) else pendingDetail = text?.take(34)
    }
    /** Says what runs now: short on the pill, and for a few seconds in the bubble, because many actions take less than a second. */
    fun action(text: String?) {
        detail(text)
        if (text != null && !svc.prefs.silentMode) agentText(text, 2500)
    }
    fun level(rms: Float) = main.post {
        val level = ((rms + 2f) / 12f).coerceIn(0f, 1f)
        DiveLevel.set(level)
        pill.target = level; canvasView.invalidate()
    }
    /** Lights up the element that the next action uses. Without [bounds] it lights a spot around the point. */
    fun cursorTo(x: Float, y: Float, press: Boolean = false, bounds: Rect? = null) = main.post { canvasView.focus(x, y, press, bounds) }
    /** A band of light that crosses the screen with a swipe. */
    fun sweep(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long) = main.post { canvasView.sweep(x1, y1, x2, y2, ms) }
    fun mark(x: Float, y: Float, label: String?) = main.post { canvasView.mark(x, y, label) }
    fun box(rect: Rect, label: String?) = main.post { canvasView.box(rect, label) }
    fun arrow(x1: Float, y1: Float, x2: Float, y2: Float, label: String?) = main.post { canvasView.arrow(x1, y1, x2, y2, label) }
    fun inkStroke(colorName: String, widthDp: Float, pts: FloatArray) = main.post { canvasView.ink(colorName, widthDp, pts) }
    fun clearMarks() = main.post { canvasView.clearMarks() }
    fun userText(text: String) = main.post { canvasView.bubble(text, user = true, holdMs = 3600) }
    fun agentText(text: String, holdMs: Long = 5500) = main.post { canvasView.bubble(text, user = false, holdMs = holdMs) }

    // ---- Full-Screen Canvas (Expressive Pointer, Boxes, Arrows, Vector Ink, Status Capsule) ----

    private data class ArrowMark(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val label: String?)
    private data class BoxMark(val rect: Rect, val label: String?)
    private data class InkMark(val path: Path, val color: Int, val widthPx: Float)

    private inner class CanvasView(context: Context) : View(context) {
        private val focusRect = RectF()
        private var focusAt = 0L
        private var focusPress = false
        private var sweepFrom = floatArrayOf(0f, 0f)
        private var sweepTo = floatArrayOf(0f, 0f)
        private var sweepAt = 0L
        private var sweepMs = 0L
        private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val band = Paint()
        private val marks = ArrayList<Triple<Float, Float, String?>>()
        private val boxes = ArrayList<BoxMark>()
        private val arrows = ArrayList<ArrowMark>()
        private val inks = ArrayList<InkMark>()
        private var bubbleText: String? = null
        private var bubbleUser = false
        private var bubbleUntil = 0L
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = dp(15f) }
        private val offset = IntArray(2)
        private val pillAt = IntArray(2)

        fun reset() {
            focusAt = 0L; sweepAt = 0L; marks.clear()
            boxes.clear(); arrows.clear(); inks.clear(); bubbleText = null
        }

        fun focus(x: Float, y: Float, press: Boolean, bounds: Rect?) {
            if (bounds != null && !bounds.isEmpty && bounds.height() < dp(220f)) {
                focusRect.set(bounds)
                focusRect.inset(-dp(6f), -dp(6f))
            } else {
                focusRect.set(x - dp(34f), y - dp(34f), x + dp(34f), y + dp(34f))
            }
            focusPress = press
            focusAt = SystemClock.uptimeMillis()
            invalidate()
        }

        fun sweep(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long) {
            sweepFrom = floatArrayOf(x1, y1); sweepTo = floatArrayOf(x2, y2)
            sweepMs = ms.coerceAtLeast(260L)
            sweepAt = SystemClock.uptimeMillis()
            invalidate()
        }

        /** Returns true while the light still moves. */
        private fun drawSweep(canvas: Canvas, now: Long): Boolean {
            if (sweepAt == 0L) return false
            val age = now - sweepAt
            if (age > sweepMs + SWEEP_FADE_MS) { sweepAt = 0L; return false }
            val k = (age / sweepMs.toFloat()).coerceIn(0f, 1f)
            val eased = if (k < .5f) 4 * k * k * k else 1 - (-2 * k + 2).let { it * it * it } / 2
            val dx = sweepTo[0] - sweepFrom[0]; val dy = sweepTo[1] - sweepFrom[1]
            val vertical = abs(dy) >= abs(dx)
            val back = if (vertical) (if (dy <= 0) 1f else -1f) else (if (dx <= 0) 1f else -1f)
            val head = if (vertical) sweepFrom[1] + dy * eased else sweepFrom[0] + dx * eased
            val start = head - back * dp(56f); val end = head + back * dp(130f)
            val colors = intArrayOf(0x0000F5A0, 0xAA00F5A0.toInt(), 0x7700D9F5, 0x447B61FF, 0x007B61FF)
            val stops = floatArrayOf(0f, .3f, .55f, .8f, 1f)
            band.shader = if (vertical) LinearGradient(0f, start, 0f, end, colors, stops, Shader.TileMode.CLAMP)
                else LinearGradient(start, 0f, end, 0f, colors, stops, Shader.TileMode.CLAMP)
            val fade = if (age <= sweepMs) 1f else 1f - (age - sweepMs) / SWEEP_FADE_MS.toFloat()
            band.alpha = (255 * fade).toInt().coerceIn(0, 255)
            val low = minOf(start, end); val high = maxOf(start, end)
            val screenW = offset[0] + width.toFloat(); val screenH = offset[1] + height.toFloat()
            if (vertical) canvas.drawRect(0f, low, screenW, high, band) else canvas.drawRect(low, 0f, high, screenH, band)
            fill.color = 0xFF00F5A0.toInt(); fill.alpha = (235 * fade).toInt()
            fill.setShadowLayer(dp(10f), 0f, 0f, 0xFF00F5A0.toInt())
            if (vertical) canvas.drawRect(screenW * .1f, head - dp(1f), screenW * .9f, head + dp(1f), fill)
            else canvas.drawRect(head - dp(1f), screenH * .1f, head + dp(1f), screenH * .9f, fill)
            fill.clearShadowLayer(); fill.alpha = 255
            return true
        }

        /** The element lights up with a turning rim, and gives way when it is pressed. */
        private fun drawFocus(canvas: Canvas, now: Long): Boolean {
            if (focusAt == 0L) return false
            val age = now - focusAt
            if (age > FOCUS_MS) { focusAt = 0L; return false }
            val alpha = minOf(1f, age / 120f, (FOCUS_MS - age) / 260f).coerceIn(0f, 1f)
            val press = if (focusPress && age < 420) sin(age / 420.0 * Math.PI).toFloat() else 0f
            val rect = RectF(focusRect)
            rect.inset(rect.width() * .04f * press, rect.height() * .04f * press)
            val corner = minOf(dp(26f), rect.height() / 2)
            val sweep = SweepGradient(rect.centerX(), rect.centerY(), AURORA, null)
            sweep.setLocalMatrix(Matrix().apply { setRotate(age * .23f, rect.centerX(), rect.centerY()) })
            glow.shader = sweep
            glow.alpha = (255 * alpha).toInt()
            glow.strokeWidth = dp(3f) + dp(5f) * press
            glow.setShadowLayer(dp(12f) + dp(18f) * press, 0f, 0f, Color.argb((230 * alpha).toInt(), 0, 217, 245))
            canvas.drawRoundRect(rect, corner, corner, glow)
            glow.clearShadowLayer(); glow.shader = null
            if (focusPress && age in 150L..750L) {
                val q = (age - 150) / 600f
                val out = RectF(focusRect); out.inset(-dp(40f) * q, -dp(30f) * q)
                glow.color = 0xFF00F5A0.toInt(); glow.alpha = (220 * (1 - q)).toInt(); glow.strokeWidth = dp(2f)
                canvas.drawRoundRect(out, corner + dp(24f) * q, corner + dp(24f) * q, glow)
            }
            return true
        }

        fun mark(x: Float, y: Float, label: String?) { marks += Triple(x, y, label); invalidate() }
        fun box(rect: Rect, label: String?) { boxes += BoxMark(Rect(rect), label); invalidate() }
        fun arrow(x1: Float, y1: Float, x2: Float, y2: Float, label: String?) { arrows += ArrowMark(x1, y1, x2, y2, label); invalidate() }

        fun ink(colorName: String, widthDp: Float, pts: FloatArray) {
            val path = Path().apply {
                moveTo(pts[0], pts[1])
                var i = 2
                while (i + 1 < pts.size) { lineTo(pts[i], pts[i + 1]); i += 2 }
            }
            inks += InkMark(path, parseInkColor(colorName), dp(widthDp))
            invalidate()
        }

        fun clearMarks() { marks.clear(); boxes.clear(); arrows.clear(); inks.clear(); invalidate() }

        fun bubble(s: String, user: Boolean, holdMs: Long) {
            bubbleText = s; bubbleUser = user; bubbleUntil = SystemClock.uptimeMillis() + holdMs; invalidate()
        }

        private fun parseInkColor(name: String): Int = when (name.lowercase()) {
            "red" -> 0xFFFF383C.toInt()
            "orange" -> 0xFFFF8D28.toInt()
            "yellow", "gold" -> 0xFFFFCC00.toInt()
            "green" -> 0xFF34C759.toInt()
            "cyan", "sky" -> 0xFF00C0E8.toInt()
            "purple", "violet" -> 0xFFCB30E0.toInt()
            "pink" -> 0xFFFF2D55.toInt()
            "white" -> Color.WHITE
            "black", "ink" -> 0xFF161522.toInt()
            else -> 0xFF0088FF.toInt()
        }

        override fun onDraw(canvas: Canvas) {
            getLocationOnScreen(offset)
            canvas.translate(-offset[0].toFloat(), -offset[1].toFloat())
            val now = SystemClock.uptimeMillis()
            var again = false

            // 1. Vector Ink Strokes with Contrast Rim (Vector ink — legible on both light & dark apps!)
            for (ink in inks) {
                stroke.color = if (Color.luminance(ink.color) > 0.55f) 0x99000000.toInt() else 0xCAFFFFFF.toInt()
                stroke.strokeWidth = ink.widthPx + dp(2f)
                canvas.drawPath(ink.path, stroke)
                stroke.color = ink.color
                stroke.strokeWidth = ink.widthPx
                canvas.drawPath(ink.path, stroke)
            }

            // 2. Highlight Boxes
            for (b in boxes) {
                val rf = RectF(b.rect)
                fill.color = 0x226E55C9; canvas.drawRoundRect(rf, dp(12f), dp(12f), fill)
                stroke.color = DivePalette.SKY_BLUE; stroke.strokeWidth = dp(3f)
                canvas.drawRoundRect(rf, dp(12f), dp(12f), stroke)
                b.label?.takeIf { it.isNotBlank() }?.let { pillLabel(canvas, it, rf.centerX(), rf.top - dp(16f)) }
            }

            // 3. Directional Arrows
            for (a in arrows) {
                val angle = atan2((a.y2 - a.y1).toDouble(), (a.x2 - a.x1).toDouble())
                val head = dp(16f)
                val p = Path().apply {
                    moveTo(a.x1, a.y1); lineTo(a.x2, a.y2)
                    moveTo(a.x2, a.y2)
                    lineTo((a.x2 - head * cos(angle - 0.5)).toFloat(), (a.y2 - head * sin(angle - 0.5)).toFloat())
                    moveTo(a.x2, a.y2)
                    lineTo((a.x2 - head * cos(angle + 0.5)).toFloat(), (a.y2 - head * sin(angle + 0.5)).toFloat())
                }
                stroke.color = 0xBB000000.toInt(); stroke.strokeWidth = dp(6f); canvas.drawPath(p, stroke)
                stroke.color = 0xFFFFC83D.toInt(); stroke.strokeWidth = dp(3.5f); canvas.drawPath(p, stroke)
                a.label?.takeIf { it.isNotBlank() }?.let { pillLabel(canvas, it, (a.x1 + a.x2) / 2f, (a.y1 + a.y2) / 2f - dp(18f)) }
            }

            // 4. Target Rings
            for (m in marks) {
                stroke.color = 0xAA000000.toInt(); stroke.strokeWidth = dp(6f)
                canvas.drawCircle(m.first, m.second, dp(34f), stroke)
                stroke.color = 0xFFFFC83D.toInt(); stroke.strokeWidth = dp(3.5f)
                canvas.drawCircle(m.first, m.second, dp(34f), stroke)
                m.third?.takeIf { it.isNotBlank() }?.let { pillLabel(canvas, it, m.first, m.second + dp(52f)) }
            }

            // 5. The screen reacts: a light band for a swipe, a lit element for a tap.
            if (drawSweep(canvas, now)) again = true
            if (drawFocus(canvas, now)) again = true

            // 7. The living drop, and the words that come out of it.
            var dropTop = height * 0.55f
            var status = ""
            if (shown && pill.width > 0) {
                pill.getLocationOnScreen(pillAt)
                dropTop = pillAt[1].toFloat()
                pill.drawInto(canvas, pillAt[0].toFloat(), dropTop)
                status = pill.statusText()
            }
            val spoken = bubbleText?.takeIf { now < bubbleUntil }
            val b = spoken ?: status.takeIf { it.isNotEmpty() }
            if (b != null) {
                val left = dp(if (shown) 88f else 16f)
                val padX = dp(16f); val padY = dp(12f)
                val maxW = (width - left - dp(20f) - padX * 2).toInt().coerceAtLeast(1)
                text.color = Color.WHITE
                text.textSize = dp(16f)
                val layout = StaticLayout.Builder.obtain(b, 0, b.length, text, maxW)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).setMaxLines(4)
                    .setLineSpacing(0f, 1.15f)
                    .setEllipsize(TextUtils.TruncateAt.END).build()
                var lw = 0f
                for (i in 0 until layout.lineCount) lw = maxOf(lw, layout.getLineWidth(i))
                val boxH = layout.height + padY * 2
                val top = (dropTop + dp(DROP_H) / 2 - boxH / 2).coerceIn(dp(40f), (height - boxH - dp(20f)).coerceAtLeast(dp(40f)))
                val box = RectF(left, top, left + lw + padX * 2, top + boxH)
                val r = dp(26f); val tail = dp(8f)
                val shape = Path().apply { addRoundRect(box, floatArrayOf(r, r, r, r, r, r, tail, tail), Path.Direction.CW) }
                fill.color = 0xE616123C.toInt()
                fill.setShadowLayer(dp(12f), 0f, dp(4f), 0x66140A3C)
                canvas.drawPath(shape, fill)
                fill.clearShadowLayer()
                stroke.color = 0x66FFFFFF; stroke.strokeWidth = dp(1f)
                canvas.drawPath(shape, stroke)
                canvas.save()
                val shift = if (layout.getParagraphDirection(0) == Layout.DIR_RIGHT_TO_LEFT) maxW - lw else 0f
                canvas.translate(left + padX - shift, top + padY)
                layout.draw(canvas)
                canvas.restore()
                text.textSize = dp(15f)
                if (spoken != null) postInvalidateDelayed(bubbleUntil - now)
            }
            if (again) postInvalidateOnAnimation()
        }

        private fun pillLabel(canvas: Canvas, s: String, x: Float, y: Float) {
            val w = text.measureText(s)
            val pad = dp(9f)
            val clampedX = x.coerceIn(w / 2 + pad + dp(8f), width - w / 2 - pad - dp(8f))
            val clampedY = y.coerceIn(dp(60f), height - dp(40f))
            fill.color = DivePalette.OVERLAY_FILL
            canvas.drawRoundRect(RectF(clampedX - w / 2 - pad, clampedY - dp(14f), clampedX + w / 2 + pad, clampedY + dp(10f)), dp(12f), dp(12f), fill)
            text.color = DivePalette.INK
            canvas.drawText(s, clampedX - w / 2, clampedY + dp(4f), text)
        }
    }

    // ---- Capsule Pill Controller (Tap = Talk/Stop, Swipe Left = Command & Mic-Mode Bar, Drag Y = Move, Long = End) ----

    private inner class PillView(context: Context) : View(context) {
        var state = AgentState.IDLE
            private set
        private var detail: String? = null
        var target = 0f
        private var level = 0f
        private var from = AgentState.IDLE
        private var tState = 0L
        private var fromColor = AgentState.IDLE.color
        private val evaluator = ArgbEvaluator()
        private val ease = DecelerateInterpolator(1.6f)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = dp(2.4f); strokeCap = Paint.Cap.ROUND }
        private var downX = 0f; private var downY = 0f; private var startY = 0; private var downAt = 0L
        private var dragged = false; private var swipedLeft = false
        private val longPress = Runnable { if (!dragged && !swipedLeft) svc.endSession("pill long press") }

        private fun textOf(st: AgentState, d: String?): String {
            if (st.labelRes == 0) return ""
            val base = Strings.of(svc, svc.prefs).getString(st.labelRes)
            if (base.isEmpty()) return ""
            return d?.let { "$base · $it" } ?: base
        }
        /** What the bubble says about the state. Quiet states say nothing. */
        fun statusText(): String =
            if (state == AgentState.IDLE || state == AgentState.WAKE || state == AgentState.DONE) "" else textOf(state, detail)

        fun show(st: AgentState, d: String?) {
            val kept = if (st == AgentState.ACTING || st == AgentState.RECORDING) d else null
            if (st == state && kept == detail) return
            if (st != state) {
                fromColor = evaluator.evaluate(ease.getInterpolation(progress(tState)), fromColor, state.color) as Int
                from = state
                tState = SystemClock.uptimeMillis()
            }
            state = st; detail = kept
            canvasView.postInvalidateOnAnimation()
        }

        override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
            super.onLayout(changed, left, top, right, bottom)
            canvasView.invalidate()
        }

        private fun progress(start: Long = tState) = if (start == 0L) 1f else ((SystemClock.uptimeMillis() - start) / ANIM_MS.toFloat()).coerceIn(0f, 1f)

        /** The eight corner radii of the drop, as parts of its size. The three shapes follow each other. */
        private val shapes = arrayOf(
            floatArrayOf(.58f, .52f, .42f, .48f, .45f, .52f, .55f, .48f),
            floatArrayOf(.40f, .45f, .60f, .60f, .62f, .40f, .38f, .55f),
            floatArrayOf(.55f, .62f, .45f, .42f, .38f, .58f, .62f, .38f),
        )
        private val blob = Path()
        private val radii = FloatArray(8)

        fun drawInto(canvas: Canvas, x: Float, y: Float) {
            val now = SystemClock.uptimeMillis()
            val active = state != AgentState.IDLE && state != AgentState.DONE && state != AgentState.WAKE
            val es = ease.getInterpolation(progress(tState))
            val color = evaluator.evaluate(es, fromColor, state.color) as Int
            level += (target - level) * 0.25f
            val grow = 1f + (if (active) level * .12f else 0f)
            val w = dp(96f) * grow; val h = dp(104f) * grow
            val body = RectF(x + dp(10f) - w / 2, y + dp(DROP_H) / 2 - h / 2, x + dp(10f) + w / 2, y + dp(DROP_H) / 2 + h / 2)

            val phase = if (active) (now % 6000) / 2000f else 0f
            val a = shapes[phase.toInt() % 3]; val b = shapes[(phase.toInt() + 1) % 3]
            val m = (phase - phase.toInt()).let { it * it * (3 - 2 * it) }
            for (i in 0 until 8) radii[i] = (a[i] + (b[i] - a[i]) * m) * (if (i % 2 == 0) w else h)
            blob.reset()
            blob.addRoundRect(body, radii, Path.Direction.CW)

            paint.color = 0xB34B3C9E.toInt()
            paint.setShadowLayer(dp(16f), 0f, dp(6f), 0x801E0A50.toInt())
            canvas.drawPath(blob, paint)
            paint.clearShadowLayer()
            // Glass: white light, violet, then cyan, at 150 degrees.
            paint.color = Color.BLACK
            paint.shader = LinearGradient(body.left, body.top, body.right, body.bottom,
                intArrayOf(0xB3FFFFFF.toInt(), 0x739678FF, 0x8C50DCF0.toInt()), floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP)
            canvas.drawPath(blob, paint)
            paint.shader = RadialGradient(body.centerX(), body.centerY(), maxOf(w, h) / 2,
                intArrayOf(0x00FFFFFF, 0x00FFFFFF, 0xA6FFFFFF.toInt()), floatArrayOf(0f, .62f, 1f), Shader.TileMode.CLAMP)
            canvas.drawPath(blob, paint)
            paint.shader = null
            if (active) { ring.color = color; ring.alpha = 200; ring.strokeWidth = dp(2f); canvas.drawPath(blob, ring); ring.alpha = 255 }

            val cx = x + dp(24f); val cy = y + dp(DROP_H) / 2
            if (state == AgentState.LISTENING || state == AgentState.HEARING || state == AgentState.FOLLOW_UP) {
                val heights = floatArrayOf(26f, 38f, 22f)
                paint.color = Color.WHITE
                for (i in 0..2) {
                    val beat = .35f + .65f * abs(sin((now + i * 200) / 286.0)).toFloat()
                    val half = dp(heights[i]) * (beat + level * .3f).coerceAtMost(1.1f) / 2
                    val bx = cx + (i - 1) * dp(10f)
                    canvas.drawRoundRect(RectF(bx - dp(2.5f), cy - half, bx + dp(2.5f), cy + half), dp(3f), dp(3f), paint)
                }
            } else {
                if (es < 1f && from != state) drawIcon(canvas, from, cx, cy, ((1f - es) * 255).toInt())
                drawIcon(canvas, state, cx, cy, if (from == state) 255 else (es * 255).toInt())
            }

            if (active) {
                // The small drop that leaves the big one and comes back.
                val t = (1 - cos((now % 2400) / 2400.0 * 2 * Math.PI).toFloat()) / 2
                val rad = dp(12f) * (1f - .2f * t)
                val dx = x + dp(70f) + dp(7f) * t
                paint.color = 0x99B9A8FF.toInt()
                canvas.drawCircle(dx, cy + dp(16f), rad, paint)
                ring.color = 0xCCFFFFFF.toInt(); ring.strokeWidth = dp(1.4f)
                canvas.drawCircle(dx, cy + dp(16f), rad - dp(1f), ring)
            }
            paint.alpha = 255; ring.alpha = 255
            if (active || progress(tState) < 1f) canvasView.postInvalidateOnAnimation()
        }

        private fun drawIcon(canvas: Canvas, st: AgentState, cx: Float, cy: Float, alpha: Int) {
            if (alpha <= 0) return
            paint.color = Color.WHITE; paint.alpha = alpha
            ring.color = Color.WHITE; ring.alpha = alpha
            when (st) {
                AgentState.WAKE -> {
                    // Subtle breathing indigo mic icon — signals "Hey Jarvis" is armed offline.
                    val pulse = 0.65f + 0.35f * sin(SystemClock.uptimeMillis() / 550.0).toFloat()
                    paint.alpha = (alpha * pulse).toInt()
                    canvas.drawRoundRect(RectF(cx - dp(3.6f), cy - dp(8f), cx + dp(3.6f), cy + dp(2f)), dp(3.6f), dp(3.6f), paint)
                    ring.alpha = (alpha * pulse).toInt()
                    canvas.drawArc(RectF(cx - dp(6.8f), cy - dp(3.5f), cx + dp(6.8f), cy + dp(5.5f)), 10f, 160f, false, ring)
                    canvas.drawLine(cx, cy + dp(5.5f), cx, cy + dp(9f), ring)
                }
                AgentState.LISTENING, AgentState.FOLLOW_UP, AgentState.HEARING -> {
                    val bw = dp(3.4f); val gap = dp(3.4f)
                    val live = if (st == AgentState.HEARING) level else level * 0.35f
                    val t = SystemClock.uptimeMillis() / 220.0
                    for (i in -1..1) {
                        val idle = if (st != AgentState.HEARING) dp(1.5f) * (1f + sin(t + i).toFloat()) else 0f
                        val hgt = dp(7f) + idle + dp(14f) * live * (if (i == 0) 1f else 0.65f)
                        val x = cx + i * (bw + gap)
                        canvas.drawRoundRect(RectF(x - bw / 2, cy - hgt / 2, x + bw / 2, cy + hgt / 2), bw, bw, paint)
                    }
                }
                AgentState.IDLE -> {
                    canvas.drawRoundRect(RectF(cx - dp(3.8f), cy - dp(8.5f), cx + dp(3.8f), cy + dp(2.5f)), dp(3.8f), dp(3.8f), paint)
                    canvas.drawLine(cx - dp(8.5f), cy - dp(8.5f), cx + dp(8.5f), cy + dp(8.5f), ring)
                }
                AgentState.FINISHING -> {
                    val step = (SystemClock.uptimeMillis() / 240) % 3
                    for (i in -1..1) {
                        paint.alpha = if (i + 1 == step.toInt()) alpha else alpha / 3
                        canvas.drawCircle(cx + i * dp(6.8f), cy, dp(2.5f), paint)
                    }
                    paint.alpha = alpha
                }
                AgentState.DONE -> {
                    val p = Path().apply { moveTo(cx - dp(6.5f), cy); lineTo(cx - dp(1.8f), cy + dp(4.8f)); lineTo(cx + dp(7.5f), cy - dp(5.8f)) }
                    canvas.drawPath(p, ring)
                }
                AgentState.THINKING -> {
                    val a = (SystemClock.uptimeMillis() % 1500) / 1500f * 360f
                    canvas.drawArc(RectF(cx - dp(8.5f), cy - dp(8.5f), cx + dp(8.5f), cy + dp(8.5f)), a, 260f, false, ring)
                }
                AgentState.WAITING -> {
                    // Live reacting mic waves inside red confirm orb so the user clearly sees hands-free voice is open!
                    val bw = dp(3.2f); val gap = dp(3.2f)
                    val t = SystemClock.uptimeMillis() / 220.0
                    for (i in -1..1) {
                        val idle = dp(1.5f) * (1f + sin(t + i).toFloat())
                        val hgt = dp(6.5f) + idle + dp(13f) * level * (if (i == 0) 1f else 0.65f)
                        val x = cx + i * (bw + gap)
                        canvas.drawRoundRect(RectF(x - bw / 2, cy - hgt / 2, x + bw / 2, cy + hgt / 2), bw, bw, paint)
                    }
                }
                AgentState.ACTING -> {
                    val sz = dp(6.2f) + dp(1.1f) * sin(SystemClock.uptimeMillis() / 180.0).toFloat()
                    canvas.drawRoundRect(RectF(cx - sz, cy - sz, cx + sz, cy + sz), dp(2.4f), dp(2.4f), paint)
                }
                AgentState.RECORDING -> {
                    val r = dp(6.5f) + dp(1.5f) * sin(SystemClock.uptimeMillis() / 200.0).toFloat()
                    canvas.drawCircle(cx, cy, r, paint)
                }
            }
            paint.alpha = 255; ring.alpha = 255
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_OUTSIDE -> { svc.agent.userTouched(); return false }
                MotionEvent.ACTION_DOWN -> {
                    if (SystemClock.uptimeMillis() < svc.ownTouchUntil) return false
                    downX = e.rawX; downY = e.rawY; startY = pillParams?.y ?: 0; downAt = SystemClock.uptimeMillis()
                    dragged = false; swipedLeft = false
                    postDelayed(longPress, 950)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = abs(e.rawY - downY)
                    if (!dragged && dx > dp(34f) && dx > dy * 1.4f) {
                        swipedLeft = true
                        removeCallbacks(longPress)
                    } else if (!swipedLeft && dy > dp(10f)) {
                        dragged = true
                        removeCallbacks(longPress)
                        pillParams?.let {
                            it.y = (startY + (e.rawY - downY)).toInt()
                            wm.updateViewLayout(this, it)
                            canvasView.invalidate()
                        }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    removeCallbacks(longPress)
                    when {
                        swipedLeft -> toggleCommandBar()
                        !dragged && SystemClock.uptimeMillis() - downAt < 950 -> svc.agent.pillTapped()
                    }
                }
                MotionEvent.ACTION_CANCEL -> removeCallbacks(longPress)
            }
            return true
        }
    }

    private companion object {
        const val PILL_H = 44f
        const val DROP_W = 62f
        const val DROP_H = 112f
        const val SWEEP_FADE_MS = 450L
        const val FOCUS_MS = 1100L
        val AURORA = intArrayOf(0xFF00F5A0.toInt(), 0xFF00D9F5.toInt(), 0xFF7B61FF.toInt(), 0xFF00D9F5.toInt(), 0xFF00F5A0.toInt())
        const val ANIM_MS = 240L
        const val MIN_DWELL_MS = 280L
    }
}
