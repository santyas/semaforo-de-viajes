package ar.viajes.probe

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Sonda descartable. Cuando la app de viajes muestra algo que parece una oferta,
 * vuelca el árbol de accesibilidad de todas las ventanas a JSON y saca una
 * captura de pantalla, para comparar qué texto es legible.
 *
 * Tocar el globito "SONDA" fuerza una captura (por si el texto no es legible
 * y la detección automática nunca dispara).
 */
class OfferProbeService : AccessibilityService() {

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private var lastSignature: String? = null
    private var lastStructure: String? = null
    private var lastStructCaptureAt = 0L
    private var badge: TextView? = null
    private var captures = 0

    private val snapshotRunnable = Runnable { snapshot(forced = false) }

    override fun onServiceConnected() {
        captures = Storage.capturesDir(this).listFiles { f -> f.name.endsWith(".json") }?.size ?: 0
        showBadge()
        Storage.appendEvent(this, "SERVICE_CONNECTED sdk=${Build.VERSION.SDK_INT} model=${Build.MODEL}")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString()
        val isTarget = pkg?.startsWith(TARGET_PREFIX) == true
        val windowsChanged = event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED
        if (!isTarget && !windowsChanged) return

        if (isTarget) logEvent(event)

        // Debounce: la tarjeta anima (cuenta regresiva) y dispara muchos eventos.
        main.removeCallbacks(snapshotRunnable)
        main.postDelayed(snapshotRunnable, DEBOUNCE_MS)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        badge?.let { runCatching { (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(it) } }
        io.shutdown()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- snapshot

    private fun snapshot(forced: Boolean) {
        val texts = mutableListOf<String>()
        val winArray = JSONArray()
        var sawTarget = false

        val structure = StringBuilder()
        val wins: List<AccessibilityWindowInfo> = runCatching { windows }.getOrDefault(emptyList())
        for (w in wins) {
            val root = w.root
            val pkg = root?.packageName?.toString()
            val isTargetWin = pkg?.startsWith(TARGET_PREFIX) == true ||
                w.title?.toString()?.contains(BuildConfig.TARGET_BRAND, ignoreCase = true) == true
            if (isTargetWin) sawTarget = true
            val b = Rect().also { w.getBoundsInScreen(it) }
            val count = intArrayOf(0)
            val textsBefore = texts.size
            val tree = root?.let { dump(it, 0, texts, count) }
            if (isTargetWin) {
                // Firma "estructural": detecta la tarjeta aunque la app oculte el texto.
                // Solo ventanas nuevas o un árbol que de golpe queda casi vacío (texto oculto).
                val hidden = root == null || count[0] < HIDDEN_MAX_NODES || texts.size == textsBefore
                structure.append(w.id).append('/').append(windowTypeName(w.type)).append('/')
                    .append(w.title).append('/').append(if (hidden) "OCULTO" else "ok").append(';')
            }
            winArray.put(JSONObject().apply {
                put("windowId", w.id)
                put("type", windowTypeName(w.type))
                put("layer", w.layer)
                put("title", w.title?.toString())
                put("active", w.isActive)
                put("focused", w.isFocused)
                put("package", pkg)
                put("bounds", b.flattenToString())
                put("rootNull", root == null)
                put("nodeCount", count[0])
                put("tree", tree)
            })
        }

        // Respaldo si getWindows() vino vacío
        if (wins.isEmpty()) {
            rootInActiveWindow?.let { root ->
                if (root.packageName?.toString()?.startsWith(TARGET_PREFIX) == true) sawTarget = true
                winArray.put(JSONObject().apply {
                    put("type", "rootInActiveWindow")
                    put("package", root.packageName?.toString())
                    put("tree", dump(root, 0, texts, intArrayOf(0)))
                })
            }
        }

        var reason = "manual"
        if (!forced) {
            if (!sawTarget || captures >= MAX_CAPTURES) return
            val now = System.currentTimeMillis()
            val all = texts.joinToString(" | ")
            val signature = texts.filterNot { COUNTDOWN.matches(it) }.sorted().joinToString("\u0001")
            val structSig = structure.toString()
            reason = when {
                TRIGGER.containsMatchIn(all) && signature != lastSignature -> "texto"
                structSig != lastStructure && now - lastStructCaptureAt > STRUCT_MIN_GAP_MS -> "estructura"
                else -> null
            } ?: return
            lastSignature = signature
            lastStructure = structSig
            if (reason == "estructura") lastStructCaptureAt = now
        }

        val base = "offer-" + SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date()) + "-" + reason
        val json = JSONObject().apply {
            put("capturedAt", System.currentTimeMillis())
            put("forced", forced)
            put("reason", reason)
            put("sdk", Build.VERSION.SDK_INT)
            put("allTexts", JSONArray(texts))
            put("windows", winArray)
        }
        val dir = Storage.capturesDir(this)
        io.execute { File(dir, "$base.json").writeText(json.toString(2)) }
        takeScreen(File(dir, "$base.jpg"))

        captures++
        updateBadge(flash = true)
        Storage.appendEvent(this, "CAPTURE $base reason=$reason texts=${texts.size}")
    }

    private fun dump(
        node: AccessibilityNodeInfo,
        depth: Int,
        texts: MutableList<String>,
        counter: IntArray,
    ): JSONObject {
        counter[0]++
        val b = Rect().also { node.getBoundsInScreen(it) }
        val o = JSONObject()
        o.put("cls", node.className?.toString())
        node.viewIdResourceName?.let { o.put("id", it) }
        node.text?.toString()?.takeIf { it.isNotBlank() }?.let { o.put("text", it); texts.add(it) }
        node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { o.put("desc", it); texts.add(it) }
        node.hintText?.toString()?.takeIf { it.isNotBlank() }?.let { o.put("hint", it) }
        if (Build.VERSION.SDK_INT >= 30) {
            node.stateDescription?.toString()?.takeIf { it.isNotBlank() }?.let { o.put("state", it) }
        }
        o.put("b", b.flattenToString())
        if (!node.isVisibleToUser) o.put("invisible", true)
        if (node.isClickable) o.put("click", true)
        if (node.childCount > 0 && depth < MAX_DEPTH && counter[0] < MAX_NODES) {
            val kids = JSONArray()
            for (i in 0 until node.childCount) {
                val c = node.getChild(i) ?: continue
                kids.put(dump(c, depth + 1, texts, counter))
            }
            o.put("kids", kids)
        } else if (node.childCount > 0) {
            o.put("truncatedKids", node.childCount)
        }
        return o
    }

    private fun takeScreen(out: File) {
        if (Build.VERSION.SDK_INT < 30) return
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(result: ScreenshotResult) {
                val hw = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                val bmp = hw?.copy(Bitmap.Config.ARGB_8888, false)
                result.hardwareBuffer.close()
                if (bmp != null) io.execute {
                    out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 80, it) }
                    bmp.recycle()
                }
            }

            override fun onFailure(errorCode: Int) {
                Storage.appendEvent(this@OfferProbeService, "SCREENSHOT_FAIL code=$errorCode ${out.name}")
            }
        })
    }

    // ------------------------------------------------------------------ events

    private fun logEvent(e: AccessibilityEvent) {
        val line = buildString {
            append(AccessibilityEvent.eventTypeToString(e.eventType))
            append(" win=").append(e.windowId)
            append(" cls=").append(e.className)
            if (e.text.isNotEmpty()) append(" text=").append(e.text.joinToString(" / "))
            e.contentDescription?.let { append(" desc=").append(it) }
            if (e.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
                append(" changes=").append(e.contentChangeTypes)
            }
        }
        Storage.appendEvent(this, line)
    }

    // ------------------------------------------------------------------- badge

    private fun showBadge() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val tv = TextView(this).apply {
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 12f
            setPadding(24, 12, 24, 12)
            background = GradientDrawable().apply {
                cornerRadius = 40f
                setColor(0xCC333333.toInt())
            }
            setOnClickListener { snapshot(forced = true) }
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 24
            y = 260
        }
        wm.addView(tv, lp)
        badge = tv
        updateBadge(flash = false)
    }

    private fun updateBadge(flash: Boolean) {
        val tv = badge ?: return
        tv.text = "SONDA · $captures"
        if (flash) {
            (tv.background as GradientDrawable).setColor(0xEE1E8E3E.toInt())
            main.postDelayed({ (tv.background as GradientDrawable).setColor(0xCC333333.toInt()) }, 1200)
        }
    }

    companion object {
        /** Todas las ventanas de la app (p. ej. "com.empresa" de "com.empresa.driver"). */
        private val TARGET_PREFIX = BuildConfig.TARGET_PACKAGE.substringBeforeLast('.')
        private const val DEBOUNCE_MS = 350L
        private const val MAX_DEPTH = 80
        private const val MAX_NODES = 4000
        private const val MAX_CAPTURES = 300
        private const val HIDDEN_MAX_NODES = 15
        private const val STRUCT_MIN_GAP_MS = 1500L
        private val TRIGGER = Regex("/km|Aceptar|Me interesa|Exclusivo|incluido", RegexOption.IGNORE_CASE)
        private val COUNTDOWN = Regex("""^\d{1,2}(\s?s(eg)?)?$""")

        private fun windowTypeName(t: Int) = when (t) {
            AccessibilityWindowInfo.TYPE_APPLICATION -> "APPLICATION"
            AccessibilityWindowInfo.TYPE_INPUT_METHOD -> "INPUT_METHOD"
            AccessibilityWindowInfo.TYPE_SYSTEM -> "SYSTEM"
            AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY -> "ACCESSIBILITY_OVERLAY"
            AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER -> "SPLIT_SCREEN_DIVIDER"
            5 -> "MAGNIFICATION_OVERLAY"
            else -> "TYPE_$t"
        }
    }
}
