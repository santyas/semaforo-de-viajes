package ar.viajes.semaforo.core.session

import ar.viajes.semaforo.core.model.TargetApp

/** Lo que el servicio de accesibilidad ve de una ventana. */
data class WindowSnapshot(
    val packageName: String?,
    val nodeCount: Int,
    val textCount: Int,
    val viewIds: Set<String>,
    val texts: List<String>,
)

/** NOT_TARGET: la app de viajes no está en pantalla. */
enum class ScreenState { NOT_TARGET, OFFER_HIDDEN, READABLE }

/**
 * Hasta cuántos textos puede haber a la vista con una tarjeta en pantalla. Medido en el Pixel el 2026-12-28:
 * 0 con la tarjeta sola, 2 con el cartel "Radar de viajes" encima; las pantallas sin oferta mostraban 13 o más.
 */
internal const val MAX_TEXTS_WITH_OFFER = 4

/**
 * La app de viajes oculta los textos de su pantalla mientras muestra una oferta: queda el mapa casi sin textos.
 * Eso es la señal de que puede haber una tarjeta en pantalla. Si no la hay, solo se gasta una lectura:
 * el veredicto sale siempre de lo que se lee en la tarjeta, nunca de esta señal.
 */
fun classify(windows: List<WindowSnapshot>, target: TargetApp): ScreenState {
    val app = windows.filter { it.packageName == target.packageName }
    return when {
        app.isEmpty() -> ScreenState.NOT_TARGET
        app.any { it.textCount <= MAX_TEXTS_WITH_OFFER && target.mapViewId in it.viewIds } -> ScreenState.OFFER_HIDDEN
        else -> ScreenState.READABLE
    }
}
