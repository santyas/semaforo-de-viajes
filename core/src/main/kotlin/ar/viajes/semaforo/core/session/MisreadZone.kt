package ar.viajes.semaforo.core.session

import ar.viajes.semaforo.core.model.Leg
import ar.viajes.semaforo.core.parse.ParseResult
import ar.viajes.semaforo.core.rules.Criterion
import ar.viajes.semaforo.core.rules.Light
import ar.viajes.semaforo.core.rules.Verdict

/**
 * La tarjeta en pantalla tenía sus dos zonas reconocidas y esta lectura del mismo viaje perdió una (el OCR leyó
 * "Nuñez ll"). Tiene que coincidir todo lo demás: con cualquier otra diferencia puede ser otro viaje.
 */
internal fun misreadZone(previous: OverlayCommand.ShowVerdict, read: ParseResult.Ok, verdict: Verdict): Boolean {
    val before = previous.offer
    val now = read.offer
    val lost = unresolvedZones(verdict).singleOrNull() ?: return false
    val otherPlaceMatches = if (lost == Criterion.ORIGIN_ZONE) {
        before.key.substringAfter("→") == now.key.substringAfter("→")
    } else {
        before.key.substringBefore("→") == now.key.substringBefore("→")
    }
    return otherPlaceMatches &&
        unresolvedZones(previous.verdict).isEmpty() &&
        before.priceArs == now.priceArs &&
        before.rating == now.rating &&
        before.ratingCount == now.ratingCount &&
        sameDistance(before.pickup, now.pickup) &&
        sameDistance(before.trip, now.trip)
}

/** En las zonas, el único motivo amarillo es que el lugar no se reconoció. */
private fun unresolvedZones(verdict: Verdict): List<Criterion> = verdict.reasons
    .filter { it.light == Light.YELLOW && it.criterion in setOf(Criterion.ORIGIN_ZONE, Criterion.DEST_ZONE) }
    .map { it.criterion }

private fun sameDistance(a: Leg?, b: Leg?): Boolean = a != null && b != null && a.minutes == b.minutes && a.km == b.km
