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
 * La app de viajes oculta todo su texto mientras muestra una oferta: queda solo el mapa sin ningún texto.
 * Eso es la señal de que hay una tarjeta en pantalla.
 */
fun classify(windows: List<WindowSnapshot>, target: TargetApp): ScreenState {
    val app = windows.filter { it.packageName == target.packageName }
    return when {
        app.isEmpty() -> ScreenState.NOT_TARGET
        app.any { it.textCount == 0 && target.mapViewId in it.viewIds } -> ScreenState.OFFER_HIDDEN
        else -> ScreenState.READABLE
    }
}
