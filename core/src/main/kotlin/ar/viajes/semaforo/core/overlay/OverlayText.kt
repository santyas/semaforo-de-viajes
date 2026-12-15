package ar.viajes.semaforo.core.overlay

import ar.viajes.semaforo.core.rules.Light
import ar.viajes.semaforo.core.session.OverlayCommand
import java.util.Locale
import kotlin.math.abs

enum class OverlayMode { PAUSED, NOT_CONFIGURED, WATCHING, VERDICT }

/** Lo que muestra el globito. Nunca incluye "ARS", "min (" ni "km)" para no confundir al OCR. */
data class OverlayContent(
    val mode: OverlayMode,
    val light: Light?,
    val title: String,
    val lines: List<String>,
    /** Un renglón por motivo, para la vista expandida. */
    val details: List<String> = emptyList(),
)

fun formatThousands(n: Long): String {
    val digits = abs(n).toString().reversed().chunked(3).joinToString(".").reversed()
    return if (n < 0) "-$digits" else digits
}

fun overlayContent(command: OverlayCommand?, paused: Boolean, configured: Boolean): OverlayContent = when {
    paused -> OverlayContent(OverlayMode.PAUSED, null, "Pausado", emptyList())
    !configured -> OverlayContent(OverlayMode.NOT_CONFIGURED, null, "Configurá tus mínimos", emptyList())
    command is OverlayCommand.ShowVerdict -> verdictContent(command)
    else -> OverlayContent(OverlayMode.WATCHING, null, "Mirando ofertas", emptyList())
}

private fun verdictContent(cmd: OverlayCommand.ShowVerdict): OverlayContent {
    val o = cmd.offer
    val v = cmd.verdict
    val title = if (v.light == Light.GREEN) "Conviene" else v.main?.short ?: "?"
    val money = "${o.arsPerKm?.let(::formatThousands) ?: "?"}/km · ${o.arsPerHour?.let(::formatThousands) ?: "?"}/h"
    val rating = o.rating?.let { String.format(Locale.forLanguageTag("es-AR"), "%.2f", it) } ?: "?"
    val passenger = "★$rating (${o.ratingCount ?: "?"})" + v.info.joinToString("") { " · $it" }
    val lines = buildList {
        add(money)
        add(passenger)
        cmd.reoffer?.let {
            val sign = if (it.deltaArs >= 0) "+" else "−"
            add("Volvió, $sign${formatThousands(abs(it.deltaArs))}")
        }
    }
    val details = v.reasons.map { "${if (it.light == Light.RED) "Rojo" else "Amarillo"}: ${it.short}" }
    return OverlayContent(OverlayMode.VERDICT, v.light, title, lines, details)
}
