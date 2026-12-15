package ar.viajes.semaforo.core.model

/**
 * La app de viajes que se observa. No está escrita en el código: la app la recibe al compilar
 * (ver README) y los tests usan una ficticia.
 *
 * @property packageName paquete de Android de la app.
 * @property brand marca con la que empieza el nombre de cada producto en la tarjeta ("<marca>X", "<marca> Priority").
 * @property mapViewName id (sin el paquete) de la vista del mapa, que queda visible cuando la tarjeta oculta el texto.
 */
data class TargetApp(val packageName: String, val brand: String, val mapViewName: String = "rxmap") {
    val mapViewId: String get() = "$packageName:id/$mapViewName"

    /** El nombre del producto en la tarjeta: la marca seguida de una palabra ("<marca>X", "<marca> Priority"). */
    val productPattern: Regex = Regex("""(?i)${Regex.escape(brand)}\s?[a-z]+""")
}
