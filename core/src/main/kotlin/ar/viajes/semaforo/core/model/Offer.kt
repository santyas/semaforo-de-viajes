package ar.viajes.semaforo.core.model

import ar.viajes.semaforo.core.parse.normalizeName
import kotlin.math.roundToLong

/** Una línea de texto reconocida por OCR, con su posición en pantalla. */
data class OcrLine(val text: String, val top: Int, val left: Int)

/** STANDARD es el producto base de la app ("<marca>X"). */
enum class Product { STANDARD, PRIORITY, OTHER }

/** Exclusiva para el conductor, o compartida ("Me interesa"). */
enum class Dispatch { EXCLUSIVE, SHARED }

data class Leg(val minutes: Int, val km: Double, val place: Place)

/** Datos de la tarjeta que pueden faltar o leerse mal. */
enum class Field { PRICE, ARS_PER_KM, RATING, PICKUP, TRIP }

data class Offer(
    val product: Product,
    val productLabel: String,
    val dispatch: Dispatch,
    val priceArs: Long,
    /** El $/km que muestra la tarjeta, si se leyó. */
    val arsPerKmShown: Long?,
    val includedBonusArs: Long?,
    val rating: Double?,
    val ratingCount: Int?,
    val verified: Boolean,
    val longTripChip: Boolean,
    val pickup: Leg?,
    val trip: Leg?,
    /** Paradas intermedias ("1 destino" entre la recogida y el destino final). */
    val extraStops: Int = 0,
) {
    val totalKm: Double? = if (pickup != null && trip != null) pickup.km + trip.km else null
    val totalMinutes: Int? = if (pickup != null && trip != null) pickup.minutes + trip.minutes else null
    val arsPerKm: Long? = arsPerKmShown ?: totalKm?.takeIf { it > 0 }?.let { (priceArs / it).roundToLong() }
    val arsPerHour: Long? = totalMinutes?.takeIf { it > 0 }?.let { priceArs * 60 / it }
    val bonusPercent: Int? = includedBonusArs?.let { (it * 100 / priceArs).toInt() }
    /** Identidad del viaje: direcciones sin espacios ni signos, y l/i unificadas (el OCR las confunde). */
    val key: String = keyOf(pickup?.place?.raw) + "→" + keyOf(trip?.place?.raw)
}

private fun keyOf(raw: String?): String =
    normalizeName(raw.orEmpty()).replace('l', 'i').filter { it.isLetterOrDigit() }
