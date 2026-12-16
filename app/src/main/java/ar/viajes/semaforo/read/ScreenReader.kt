package ar.viajes.semaforo.read

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.os.Build
import android.view.Display
import ar.viajes.semaforo.core.model.OcrLine
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume

/** Captura la pantalla (solo en memoria) y la convierte en líneas de texto con ML Kit. */
class ScreenReader : AutoCloseable {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun recognize(bitmap: Bitmap): List<OcrLine> {
        val text = recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
        return text.textBlocks.flatMap { it.lines }.map {
            OcrLine(it.text, it.boundingBox?.top ?: 0, it.boundingBox?.left ?: 0)
        }
    }

    /** Libera el modelo de ML Kit; se llama cuando el servicio se destruye. */
    override fun close() = recognizer.close()

    /**
     * Captura la ventana de la app de viajes (API 34+, excluye nuestro overlay) o, si no se puede, la pantalla completa.
     * Devuelve null si Android rechaza la captura (p. ej. demasiado seguido).
     */
    suspend fun capture(service: AccessibilityService, targetWindowId: Int?): Bitmap? =
        suspendCancellableCoroutine { cont ->
            val callback = object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                    val buffer = result.hardwareBuffer
                    val hardware = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                    val bitmap = hardware?.copy(Bitmap.Config.ARGB_8888, false)
                    // La copia es lo único que se usa: la memoria gráfica de la captura se libera ya, no cuando pase el GC.
                    hardware?.recycle()
                    buffer.close()
                    // Si la lectura se canceló mientras tanto, la copia se libera acá.
                    cont.resume(bitmap) { _, unused, _ -> unused?.recycle() }
                }

                override fun onFailure(errorCode: Int) = cont.resume(null)
            }
            if (Build.VERSION.SDK_INT >= 34 && targetWindowId != null) {
                service.takeScreenshotOfWindow(targetWindowId, service.mainExecutor, callback)
            } else {
                service.takeScreenshot(Display.DEFAULT_DISPLAY, service.mainExecutor, callback)
            }
        }
}
