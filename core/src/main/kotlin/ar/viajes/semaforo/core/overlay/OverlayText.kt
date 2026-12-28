package ar.viajes.semaforo.core.overlay

import ar.viajes.semaforo.core.rules.Criterion
import ar.viajes.semaforo.core.rules.Light
import ar.viajes.semaforo.core.rules.Reason
import ar.viajes.semaforo.core.rules.Verdict
import ar.viajes.semaforo.core.rules.formatDecimalEs
import ar.viajes.semaforo.core.session.OverlayCommand
import java.util.Locale
import kotlin.math.abs

enum class OverlayMode { PAUSED, NOT_CONFIGURED, WATCHING, VERDICT }

/** Un pedazo de renglón; [light] nulo va en el color normal del texto. */
data class Part(val text: String, val light: Light? = null)

data class TextLine(val parts: List<Part>) {
    constructor(text: String, light: Light? = null) : this(listOf(Part(text, light)))

    val text: String get() = parts.joinToString("") { it.text }
}

/** Lo que muestra el globito. Nunca incluye "ARS", "min (" ni "km)" para no confundir al OCR. */
data class OverlayContent(
    val mode: OverlayMode,
    val light: Light?,
    val title: String,
    /** Renglones debajo del título con el globito achicado. */
    val collapsed: List<TextLine> = emptyList(),
    /** Renglones al tocarlo: todos los motivos que no están en el título y los demás datos. */
    val expanded: List<TextLine> = emptyList()
)

fun formatThousands(n: Long): String {
    val digits = abs(n).toString().reversed().chunked(3).joinToString(".").reversed()
    return if (n < 0) "-$digits" else digits
}

fun overlayContent(command: OverlayCommand?, paused: Boolean, configured: Boolean): OverlayContent = when {
    paused -> OverlayContent(OverlayMode.PAUSED, null, "Pausado")
    !configured -> OverlayContent(OverlayMode.NOT_CONFIGURED, null, "Configurá tus mínimos")
    command is OverlayCommand.ShowVerdict -> verdictContent(command)
    else -> OverlayContent(OverlayMode.WATCHING, null, "Mirando ofertas")
}

/** Motivos además del principal que entran en el globito achicado; el resto se cuenta en "+N más". */
private const val MAX_EXTRA_REASONS = 2

/** Los que ya se ven en el color de su número. */
private val NUMBER_CRITERIA = setOf(Criterion.ARS_PER_KM, Criterion.ARS_PER_HOUR)

private fun verdictContent(cmd: OverlayCommand.ShowVerdict): OverlayContent {
    val o = cmd.offer
    val v = cmd.verdict
    val rating = o.rating?.let { String.format(Locale.forLanguageTag("es-AR"), "%.2f", it) } ?: "?"
    fun label(r: Reason): String {
        val text = r.short.replaceFirstChar { it.uppercase() }
        return when (r.criterion) {
            Criterion.PASSENGER -> "$text · ${o.ratingCount ?: "?"} · ★$rating"
            Criterion.LONG_TRIP -> text + o.trip?.let { " · ${formatDecimalEs(it.km)} km" }.orEmpty()
            else -> text
        }
    }

    val money = TextLine(
        listOf(
            number(o.arsPerKm, "/km", v, Criterion.ARS_PER_KM),
            Part(" · "),
            number(o.arsPerHour, "/h", v, Criterion.ARS_PER_HOUR)
        )
    )
    val others = v.reasons
        .filter { it != v.main && it.criterion !in NUMBER_CRITERIA }
        .sortedByDescending { it.light }
    val collapsed = buildList {
        add(money)
        others.take(MAX_EXTRA_REASONS).forEach { add(TextLine(label(it), it.light)) }
        if (others.size > MAX_EXTRA_REASONS) add(TextLine("+${others.size - MAX_EXTRA_REASONS} más"))
    }
    // El puntaje ya está en el motivo si el problema es el pasajero.
    val passenger = "★$rating (${o.ratingCount ?: "?"})"
        .takeUnless { v.reasons.any { it.criterion == Criterion.PASSENGER } }
    val info = listOfNotNull(passenger) + v.info
    val expanded = buildList {
        add(money)
        others.forEach { add(TextLine(label(it), it.light)) }
        if (info.isNotEmpty()) add(TextLine(info.joinToString(" · ")))
        cmd.reoffer?.let {
            val sign = if (it.deltaArs >= 0) "+" else "−"
            add(TextLine("Volvió, $sign${formatThousands(abs(it.deltaArs))}"))
        }
    }
    val title = if (v.light == Light.GREEN) "Conviene" else v.main?.let(::label) ?: "?"
    return OverlayContent(OverlayMode.VERDICT, v.light, title, collapsed, expanded)
}

/** Un número en el color de su regla. Verde solo si llega cómodo y la lectura no es dudosa; sin dato, sin color. */
private fun number(value: Long?, unit: String, verdict: Verdict, criterion: Criterion): Part {
    if (value == null) return Part("?$unit")
    val doubtful = verdict.reasons.any { it.criterion == Criterion.READ }
    val light = verdict.reasons.firstOrNull { it.criterion == criterion }?.light ?: Light.GREEN.takeUnless { doubtful }
    return Part(formatThousands(value) + unit, light)
}
