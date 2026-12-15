package ar.viajes.semaforo.core.rules

import kotlinx.serialization.Serializable

enum class Light { GREEN, YELLOW, RED }

/** Franja horaria desde [startMinute] (minuto del día) hasta el inicio de la siguiente. */
@Serializable
data class Band(val name: String, val startMinute: Int, val minArsPerKm: Long, val minArsPerHour: Long)

/** Horario de vigencia [fromMinute, toMinute); puede cruzar la medianoche. */
@Serializable
data class Schedule(val fromMinute: Int, val toMinute: Int) {
    fun contains(minute: Int): Boolean =
        if (fromMinute <= toMinute) minute in fromMinute until toMinute
        else minute >= fromMinute || minute < toMinute
}

@Serializable
enum class ZoneCategory { PREFERRED, NEUTRAL, AVOID }

/** Zona por nombre de barrio, localidad o partido. */
@Serializable
data class NamedZone(val name: String, val category: ZoneCategory, val schedule: Schedule? = null)

@Serializable
data class RuleConfig(
    val bands: List<Band>,
    val maxPickupKm: Double = 3.0,
    val maxPickupMinutes: Int = 8,
    val maxTripKm: Double? = null,
    val minFareArs: Long? = null,
    val minPassengerTrips: Int = 20,
    val minPassengerRating: Double = 4.8,
    val yellowMarginPct: Int = 10,
    val zones: List<NamedZone> = emptyList(),
    val originMustBePreferred: Boolean = false,
)

fun defaultBands(minArsPerKm: Long, minArsPerHour: Long): List<Band> = listOf(
    Band("Madrugada", 0, minArsPerKm, minArsPerHour),
    Band("Día", 360, minArsPerKm, minArsPerHour),
    Band("Noche", 1200, minArsPerKm, minArsPerHour),
)

/** La franja vigente: la última que empezó; antes de la primera, la última del día anterior. */
fun bandAt(bands: List<Band>, minuteOfDay: Int): Band {
    val sorted = bands.sortedBy { it.startMinute }
    return sorted.lastOrNull { it.startMinute <= minuteOfDay } ?: sorted.last()
}
