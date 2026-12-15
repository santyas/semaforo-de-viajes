package ar.viajes.semaforo.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

/** La ✕ que aparece abajo mientras se arrastra el globito; soltarlo encima lo cierra. */
internal class CloseTarget(
    context: Context,
    private val wm: WindowManager,
    private val dp: (Int) -> Int,
) {
    private val circle = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(IDLE)
        setStroke(dp(2), STROKE)
    }
    private val view = TextView(context).apply {
        text = "✕"
        textSize = 26f
        setTextColor(STROKE)
        gravity = Gravity.CENTER
        background = circle
    }
    private val params = WindowManager.LayoutParams(
        dp(SIZE_DP), dp(SIZE_DP),
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        y = dp(BOTTOM_DP)
    }
    private var shown = false
    private var over = false

    fun show() {
        if (shown) return
        over = false
        setOver(false)
        runCatching { wm.addView(view, params) }.onSuccess { shown = true }
    }

    fun hide() {
        if (shown) runCatching { wm.removeView(view) }
        shown = false
        over = false
    }

    /** Actualiza el resaltado; devuelve true justo cuando el dedo entra en la ✕. */
    fun track(rawX: Float, rawY: Float): Boolean {
        val now = isOver(rawX, rawY)
        if (now == over) return false
        over = now
        setOver(now)
        return now
    }

    fun isOver(rawX: Float, rawY: Float): Boolean {
        if (!shown || view.width == 0) return false
        val loc = IntArray(2).also(view::getLocationOnScreen)
        val cx = loc[0] + view.width / 2f
        val cy = loc[1] + view.height / 2f
        val r = dp(CATCH_RADIUS_DP).toFloat()
        val dx = rawX - cx
        val dy = rawY - cy
        return dx * dx + dy * dy <= r * r
    }

    private fun setOver(over: Boolean) {
        circle.setColor(if (over) ACTIVE else IDLE)
        view.animate().scaleX(if (over) 1.25f else 1f).scaleY(if (over) 1.25f else 1f).setDuration(120).start()
    }

    private companion object {
        const val SIZE_DP = 64
        const val BOTTOM_DP = 72
        const val CATCH_RADIUS_DP = 72
        const val IDLE = 0xCC121212.toInt()
        const val ACTIVE = 0xFFE74C3C.toInt()
        const val STROKE = 0xFFEDEDED.toInt()
    }
}
