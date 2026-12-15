package ar.viajes.semaforo.core.rules

import ar.viajes.semaforo.core.model.Dispatch
import ar.viajes.semaforo.core.model.Field
import ar.viajes.semaforo.core.model.Offer
import ar.viajes.semaforo.core.model.Place
import ar.viajes.semaforo.core.model.Product
import ar.viajes.semaforo.core.model.names
import ar.viajes.semaforo.core.zones.canonicalPlace
import ar.viajes.semaforo.core.zones.isKnownPlace

/** Orden de prioridad del motivo principal. */
enum class Criterion { READ, PASSENGER, ORIGIN_ZONE, DEST_ZONE, PICKUP, ARS_PER_KM, ARS_PER_HOUR, MIN_FARE, LONG_TRIP }

data class Reason(val criterion: Criterion, val light: Light, val short: String)

data class Verdict(val light: Light, val main: Reason?, val reasons: List<Reason>, val info: List<String>)

fun evaluate(offer: Offer, unreadable: Set<Field>, config: RuleConfig, minuteOfDay: Int): Verdict {
    val reasons = mutableListOf<Reason>()
    fun red(c: Criterion, s: String) = reasons.add(Reason(c, Light.RED, s))
    fun yellow(c: Criterion, s: String) = reasons.add(Reason(c, Light.YELLOW, s))

    if (unreadable.isNotEmpty()) yellow(Criterion.READ, "lectura dudosa")

    val rating = offer.rating
    val count = offer.ratingCount
    if (rating != null && count != null) {
        if (count < config.minPassengerTrips) red(Criterion.PASSENGER, "pasajero nuevo")
        else if (rating < config.minPassengerRating) red(Criterion.PASSENGER, "puntaje bajo")
    }

    // Sin zonas configuradas no importa dónde es; con zonas, un lugar mal leído nunca deja pasar un verde.
    val zonesMatter = config.zones.isNotEmpty() || config.originMustBePreferred
    fun unresolved(place: Place) = zonesMatter && place.names().none { n ->
        isKnownPlace(n) || config.zones.any { canonicalPlace(it.name) == canonicalPlace(n) }
    }

    offer.pickup?.let { leg ->
        val category = zoneCategory(leg.place, config.zones, minuteOfDay)
        when {
            category == ZoneCategory.AVOID -> red(Criterion.ORIGIN_ZONE, "zona a evitar (origen)")
            unresolved(leg.place) -> yellow(Criterion.ORIGIN_ZONE, "zona no resuelta")
            config.originMustBePreferred && category != ZoneCategory.PREFERRED -> red(Criterion.ORIGIN_ZONE, "fuera de tus zonas")
        }
        if (leg.km > config.maxPickupKm || leg.minutes > config.maxPickupMinutes) red(Criterion.PICKUP, "lejos del pasajero")
    }

    val destCategory = offer.trip?.let { zoneCategory(it.place, config.zones, minuteOfDay) }
    if (destCategory == ZoneCategory.AVOID) red(Criterion.DEST_ZONE, "zona a evitar (destino)")
    else if (offer.trip?.let { unresolved(it.place) } == true) yellow(Criterion.DEST_ZONE, "zona no resuelta")

    val band = bandAt(config.bands, minuteOfDay)
    checkMinimum(offer.arsPerKm, band.minArsPerKm, config.yellowMarginPct)?.let {
        reasons.add(Reason(Criterion.ARS_PER_KM, it, if (it == Light.RED) "$/km bajo" else "$/km justo"))
    }
    checkMinimum(offer.arsPerHour, band.minArsPerHour, config.yellowMarginPct)?.let {
        reasons.add(Reason(Criterion.ARS_PER_HOUR, it, if (it == Light.RED) "$/h bajo" else "$/h justo"))
    }
    config.minFareArs?.let { if (offer.priceArs < it) red(Criterion.MIN_FARE, "monto bajo") }
    val tripKm = offer.trip?.km
    if (config.maxTripKm != null && tripKm != null && tripKm > config.maxTripKm) yellow(Criterion.LONG_TRIP, "viaje largo")

    reasons.sortBy { it.criterion.ordinal }
    val light = reasons.maxOfOrNull { it.light } ?: Light.GREEN
    val main = reasons.firstOrNull { it.light == Light.RED } ?: reasons.firstOrNull { it.light == Light.YELLOW }

    val info = buildList {
        if (offer.product == Product.PRIORITY) add("Priority")
        if (offer.dispatch == Dispatch.SHARED) add("Me interesa")
        if (offer.verified) add("Verificado")
        if (offer.extraStops > 0) add(if (offer.extraStops == 1) "1 parada" else "${offer.extraStops} paradas")
        offer.bonusPercent?.let { add("Dinámica $it%") }
        if (destCategory == ZoneCategory.PREFERRED) add("Destino preferido")
    }
    return Verdict(light, main, reasons, info)
}

/** Rojo si no llega al mínimo, amarillo si lo supera por menos del margen, nulo si está bien o falta el dato. */
private fun checkMinimum(value: Long?, minimum: Long, marginPct: Int): Light? = when {
    value == null -> null
    value < minimum -> Light.RED
    value * 100 < minimum * (100 + marginPct) -> Light.YELLOW
    else -> null
}

/** Categoría más restrictiva entre las zonas vigentes que coinciden con el lugar; nula si ninguna. */
internal fun zoneCategory(place: Place, zones: List<NamedZone>, minuteOfDay: Int): ZoneCategory? {
    val names = place.names().map(::canonicalPlace).toSet()
    return zones
        .filter { canonicalPlace(it.name) in names && (it.schedule?.contains(minuteOfDay) ?: true) }
        .maxOfOrNull { it.category }
}
