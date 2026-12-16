package ar.viajes.semaforo.service

import android.accessibilityservice.AccessibilityService
import android.content.pm.ApplicationInfo
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import ar.viajes.semaforo.core.overlay.overlayContent
import ar.viajes.semaforo.core.parse.parseOffer
import ar.viajes.semaforo.core.rules.RuleConfig
import ar.viajes.semaforo.core.rules.evaluate
import ar.viajes.semaforo.core.session.Next
import ar.viajes.semaforo.core.session.OfferSession
import ar.viajes.semaforo.core.session.OverlayCommand
import ar.viajes.semaforo.core.session.ReofferTracker
import ar.viajes.semaforo.core.session.ScreenState
import ar.viajes.semaforo.core.session.WindowSnapshot
import ar.viajes.semaforo.core.session.classify
import ar.viajes.semaforo.core.session.Debounce
import ar.viajes.semaforo.core.parse.ParseResult
import ar.viajes.semaforo.overlay.SemaforoOverlay
import ar.viajes.semaforo.read.ScreenReader
import ar.viajes.semaforo.settings.SettingsRepository
import android.util.Log
import androidx.tracing.trace
import androidx.tracing.traceAsync
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalTime

/** Observa la app de viajes, lee cada oferta y actualiza el semáforo. Nunca toca la pantalla. */
class SemaforoService : AccessibilityService() {

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val reader = ScreenReader()
    private lateinit var overlay: SemaforoOverlay
    private lateinit var session: OfferSession
    private lateinit var repo: SettingsRepository

    private var config: RuleConfig? = null
    private var lastCommand: OverlayCommand? = null
    private var reading = false
    private var readCount = 0
    private val debounce = Debounce(DEBOUNCE_MS, MAX_WAIT_MS)

    /** Los eventos declarados en semaforo_service.xml; en pausa se piden cero. */
    private var listenedEvents = 0

    private val screenCheck = Runnable { checkScreen() }
    private val readAgain = Runnable { read() }

    override fun onServiceConnected() {
        listenedEvents = serviceInfo.eventTypes
        session = OfferSession(
            evaluate = { offer, unreadable ->
                val now = LocalTime.now()
                evaluate(offer, unreadable, requireNotNull(config), now.hour * 60 + now.minute)
            },
            tracker = ReofferTracker()
        )
        repo = SettingsRepository(this)
        overlay = SemaforoOverlay(this, getSharedPreferences("overlay", MODE_PRIVATE)).apply {
            onTogglePause = { scope.launch { repo.setPaused(!session.paused) } }
            onClose = { scope.launch { repo.close() } }
        }
        render()
        scope.launch {
            repo.config.distinctUntilChanged().collect {
                config = it
                render()
            }
        }
        scope.launch { repo.paused.distinctUntilChanged().collect(::setPaused) }
        scope.launch { repo.closed.distinctUntilChanged().collect { if (it) overlay.remove() else overlay.show() } }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val fromTarget = event.packageName?.toString() == TARGET_APP.packageName
        if (!fromTarget && event.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return
        main.removeCallbacks(screenCheck)
        main.postDelayed(screenCheck, debounce.delayFor(System.currentTimeMillis()))
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        scope.cancel()
        reader.close()
        if (::overlay.isInitialized) overlay.remove()
        super.onDestroy()
    }

    private fun setPaused(paused: Boolean) {
        session.paused = paused
        // En pausa Android deja de mandar eventos: con la app de viajes abierta no se hace ningún trabajo.
        serviceInfo = serviceInfo.apply { eventTypes = if (paused) 0 else listenedEvents }
        if (paused) {
            main.removeCallbacks(screenCheck)
            main.removeCallbacks(readAgain)
            lastCommand = null
        }
        render()
    }

    private fun checkScreen() {
        debounce.fired()
        if (config == null || session.paused) return
        val next = trace("Semaforo:pantalla") {
            val windows = snapshotWindows()
            val state = classify(windows, TARGET_APP)
            logScreen(state, windows)
            session.onScreen(state, System.currentTimeMillis())
        }
        if (next == Next.READ_NOW) read()
    }

    private var lastScreenLog: String? = null

    /** Solo en debug: cada cambio de lo que se ve de la app de viajes (estado, si está el mapa, textos), para diagnosticar ofertas no detectadas. */
    private fun logScreen(state: ScreenState, windows: List<WindowSnapshot>) {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        val app = windows.filter { it.packageName == TARGET_APP.packageName }
        val line = "PANTALLA $state " + app.joinToString(" | ") { w ->
            val map = if (w.viewIds.any { it.endsWith("/rxmap") }) "mapa" else "sin-mapa"
            "$map textos=${w.textCount} ${w.texts.take(12)}"
        }
        if (line == lastScreenLog) return
        lastScreenLog = line
        Log.i(TAG, line)
    }

    /** Una lectura a la vez: captura en memoria → OCR → parseo → sesión. */
    private fun read() {
        if (reading || config == null) return
        reading = true
        // Secciones para medir con Perfetto cada tramo de una lectura (ver docs/performance.md).
        val cookie = ++readCount
        scope.launch {
            try {
                traceAsync("Semaforo:lectura", cookie) {
                    val result = try {
                        val bitmap = traceAsync("Semaforo:captura", cookie) {
                            reader.capture(this@SemaforoService, targetWindowId())
                        }
                        val lines = try {
                            traceAsync("Semaforo:ocr", cookie) { bitmap?.let { reader.recognize(it) }.orEmpty() }
                        } finally {
                            bitmap?.recycle()
                        }
                        withContext(Dispatchers.Default) {
                            trace("Semaforo:parseo") { parseOffer(lines, TARGET_APP) }
                        }.also { logRead(lines, it) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // Una lectura fallida (OCR, memoria) cuenta como "sin tarjeta"; el servicio sigue vivo.
                        Log.w(TAG, "lectura fallida", e)
                        ParseResult.NotAnOffer("error: ${e.javaClass.simpleName}")
                    }
                    if (config == null) return@traceAsync
                    val (command, next) = trace("Semaforo:reglas") {
                        session.onRead(result, System.currentTimeMillis())
                    }
                    if (command != null) {
                        lastCommand = command
                        render()
                    }
                    if (next == Next.READ_AGAIN_IN_1S) main.postDelayed(readAgain, REREAD_MS)
                }
            } finally {
                reading = false
            }
        }
    }

    /** Solo en la versión de prueba: texto leído y resultado, para comparar con la tarjeta. Nunca imágenes. */
    private fun logRead(lines: List<ar.viajes.semaforo.core.model.OcrLine>, result: ParseResult) {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        Log.i(TAG, "OCR\n" + lines.joinToString("\n") { "${it.top} ${it.left} ${it.text}" })
        val summary = when (result) {
            is ParseResult.NotAnOffer -> "NO_OFERTA ${result.reason}"

            is ParseResult.Ok -> with(result.offer) {
                val v = config?.let { c ->
                    val now = LocalTime.now()
                    evaluate(this, result.unreadable, c, now.hour * 60 + now.minute)
                }
                "OFERTA $productLabel precio=$priceArs km=$totalKm min=$totalMinutes $/km=$arsPerKm $/h=$arsPerHour " +
                    "puntaje=$rating ($ratingCount) origen=${pickup?.place} destino=${trip?.place} " +
                    "ilegible=${result.unreadable} -> ${v?.light} ${v?.reasons?.joinToString { it.short }}"
            }
        }
        Log.i(TAG, summary)
    }

    private fun render() = trace("Semaforo:globo") {
        overlay.render(overlayContent(lastCommand, session.paused, configured = config != null))
    }

    private companion object {
        const val DEBOUNCE_MS = 250L
        const val MAX_WAIT_MS = 1000L
        const val REREAD_MS = 1000L
        const val TAG = "Semaforo"
    }
}
