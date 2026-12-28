package ar.viajes.semaforo.overlay

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.edit
import ar.viajes.semaforo.core.overlay.OverlayContent
import ar.viajes.semaforo.core.overlay.TextLine
import ar.viajes.semaforo.core.rules.Light

/** Globito flotante del semáforo, dibujado como ventana de accesibilidad (la app de viajes no lo puede ocultar). */
class SemaforoOverlay(private val service: AccessibilityService, private val prefs: SharedPreferences) {
    var onTogglePause: () -> Unit = {}
    var onClose: () -> Unit = {}

    private val wm = service.getSystemService(WindowManager::class.java)
    private val density = service.resources.displayMetrics.density
    private fun dp(v: Int) = (v * density).toInt()

    private val background = GradientDrawable().apply {
        cornerRadius = dp(24).toFloat()
        setColor(BACKGROUND)
    }
    private val title = text(16f, bold = true)
    private val body = text(13f, bold = false)
    private val root = LinearLayout(service).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(10), dp(16), dp(10))
        background = this@SemaforoOverlay.background
        addView(title)
        addView(body)
    }
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = prefs.getInt(KEY_X, service.resources.displayMetrics.widthPixels - dp(220))
        y = prefs.getInt(KEY_Y, dp(120))
    }

    private val closeTarget = CloseTarget(service, wm, ::dp)

    private var content: OverlayContent? = null
    private var expanded = false
    private var shown = false

    private var touchInstalled = false

    fun show() {
        if (shown) return
        if (!touchInstalled) installTouch().also { touchInstalled = true }
        wm.addView(root, params)
        shown = true
    }

    fun render(content: OverlayContent) {
        this.content = content
        title.text = content.title
        val lines = if (expanded) content.expanded else content.collapsed
        body.text = colored(lines)
        body.visibility = if (lines.isEmpty()) View.GONE else View.VISIBLE
        val accent = content.light?.let(::colorOf) ?: MUTED
        background.setStroke(dp(3), accent)
        title.setTextColor(accent)
    }

    private fun colored(lines: List<TextLine>) = SpannableStringBuilder().apply {
        lines.forEachIndexed { i, line ->
            if (i > 0) append("\n")
            for (part in line.parts) {
                val light = part.light
                if (light == null) {
                    append(part.text)
                } else {
                    append(part.text, ForegroundColorSpan(colorOf(light)), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
    }

    private fun colorOf(light: Light) = when (light) {
        Light.GREEN -> GREEN
        Light.YELLOW -> YELLOW
        Light.RED -> RED
    }

    fun remove() {
        closeTarget.hide()
        if (shown) runCatching { wm.removeView(root) }
        shown = false
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun installTouch() {
        var startX = 0
        var startY = 0
        var downRawX = 0f
        var downRawY = 0f
        val gestures = GestureDetector(
            service,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapUp(e: MotionEvent): Boolean {
                    expanded = !expanded
                    content?.let(::render)
                    return true
                }

                override fun onLongPress(e: MotionEvent) = onTogglePause()
            }
        )
        val slop = ViewConfiguration.get(service).scaledTouchSlop
        var dragging = false
        root.setOnTouchListener { _, e ->
            gestures.onTouchEvent(e)
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    downRawX = e.rawX
                    downRawY = e.rawY
                    dragging = false
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downRawX
                    val dy = e.rawY - downRawY
                    if (!dragging && dx * dx + dy * dy > slop * slop) {
                        dragging = true
                        closeTarget.show()
                    }
                    params.x = startX + dx.toInt()
                    params.y = startY + dy.toInt()
                    wm.updateViewLayout(root, params)
                    if (dragging && closeTarget.track(e.rawX, e.rawY)) {
                        root.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    }
                }

                MotionEvent.ACTION_UP -> {
                    val close = dragging && closeTarget.isOver(e.rawX, e.rawY)
                    closeTarget.hide()
                    if (close) {
                        // Vuelve a su lugar para la próxima vez que se muestre.
                        params.x = startX
                        params.y = startY
                        onClose()
                    } else {
                        prefs.edit {
                            putInt(KEY_X, params.x)
                            putInt(KEY_Y, params.y)
                        }
                    }
                }

                MotionEvent.ACTION_CANCEL -> closeTarget.hide()
            }
            true
        }
    }

    private fun text(size: Float, bold: Boolean) = TextView(service).apply {
        textSize = size
        setTextColor(TEXT)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private companion object {
        const val KEY_X = "overlay_x"
        const val KEY_Y = "overlay_y"
        const val BACKGROUND = 0xFF121212.toInt()
        const val TEXT = 0xFFEDEDED.toInt()
        const val MUTED = 0xFF9E9E9E.toInt()
        const val GREEN = 0xFF2ECC71.toInt()
        const val YELLOW = 0xFFF5C518.toInt()
        const val RED = 0xFFE74C3C.toInt()
    }
}
