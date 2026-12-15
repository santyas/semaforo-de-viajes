package ar.viajes.semaforo.core.rules

import kotlin.math.roundToInt

/** Opciones de los desplegables de Reglas. */
val PICKUP_KM_OPTIONS: List<Double> = (1..12).map { it * 0.5 }
val PICKUP_MIN_OPTIONS: List<Int> = (1..20).toList()
val TRIP_KM_OPTIONS: List<Double> = listOf(10.0, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0)
val RATING_OPTIONS: List<Double> = (90..100).map { it * 5 / 100.0 }
val TRIPS_OPTIONS: List<Int> = listOf(0, 5, 10, 20, 30, 50, 100)
val MARGIN_OPTIONS: List<Int> = listOf(0, 5, 10, 15, 20, 25)

private const val MAX_ARS_DIGITS = 9

/** 18000 → "18.000". */
fun formatArs(value: Long): String = value.toString().reversed().chunked(3).joinToString(".").reversed()

/** Lo que se tipea en un campo de pesos: solo dígitos, sin ceros a la izquierda, a lo sumo 9. */
fun arsDigits(text: String): String {
    val digits = text.filter { it.isDigit() }.trimStart('0')
    return if (digits.isEmpty() && text.any { it == '0' }) "0" else digits.take(MAX_ARS_DIGITS)
}

/** 0.5 → "0,5", 3.0 → "3", 4.85 → "4,85" (hasta dos decimales). */
fun formatDecimalEs(value: Double): String {
    val cents = (value * 100).roundToInt()
    val whole = cents / 100
    val decimals = (cents % 100).toString().padStart(2, '0').trimEnd('0')
    return if (decimals.isEmpty()) "$whole" else "$whole,$decimals"
}

/** Las opciones más el valor guardado, si no estaba, en orden. */
fun <T : Comparable<T>> withCurrent(options: List<T>, current: T?): List<T> =
    if (current == null || current in options) options else (options + current).sorted()

/** Puntaje como lo muestra la app de viajes: siempre dos decimales, con coma. 4.8 → "4,80". */
fun formatRating(value: Double): String {
    val cents = (value * 100).roundToInt()
    return "${cents / 100},${(cents % 100).toString().padStart(2, '0')}"
}
