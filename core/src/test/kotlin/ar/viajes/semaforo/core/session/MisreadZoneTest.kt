package ar.viajes.semaforo.core.session

import ar.viajes.semaforo.core.model.Leg
import ar.viajes.semaforo.core.model.Offer
import ar.viajes.semaforo.core.parse.ParseResult
import ar.viajes.semaforo.core.parse.parseOffer
import ar.viajes.semaforo.core.rules.Light
import ar.viajes.semaforo.core.rules.NamedZone
import ar.viajes.semaforo.core.rules.RuleConfig
import ar.viajes.semaforo.core.rules.ZoneCategory
import ar.viajes.semaforo.core.rules.defaultBands
import ar.viajes.semaforo.core.rules.evaluate
import ar.viajes.semaforo.core.testing.realOcrFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** En vivo: una relectura suelta daba "Nuñez ll" y el globo mostraba "Zona no resuelta" por un segundo. */
class MisreadZoneTest {
    private val config = RuleConfig(
        bands = defaultBands(1000, 10_000),
        zones = listOf(NamedZone("Recoleta", ZoneCategory.AVOID))
    )
    private val session = OfferSession({ o, u -> evaluate(o, u, config, 12 * 60) }, ReofferTracker())
    private val offer = assertIs<ParseResult.Ok>(parseOffer(realOcrFixture("pixel7a-4577"))).offer
    private val badOrigin = offer.copy(pickup = offer.pickup?.at("Nuñez ll"))
    private val badDestination = offer.copy(trip = offer.trip?.at("Belgrano ll"))

    private fun Leg.at(barrio: String) = copy(place = place.copy(raw = "Calle, CABA - $barrio", barrio = barrio))
    private fun read(offer: Offer, second: Int) = session.onRead(ParseResult.Ok(offer, emptySet()), second * 1_000L)
    private fun shown(offer: Offer, second: Int) = assertIs<OverlayCommand.ShowVerdict>(read(offer, second).first)

    @Test fun misreadOriginKeepsTheGoodRead() {
        assertEquals(Light.GREEN, shown(offer, 0).verdict.light)
        assertEquals(null to Next.READ_AGAIN_IN_1S, read(badOrigin, 1))
        assertEquals(null to Next.READ_AGAIN_IN_1S, read(offer, 2))
    }

    @Test fun misreadDestinationKeepsTheGoodRead() {
        assertEquals(Light.GREEN, shown(offer, 0).verdict.light)
        assertEquals(null to Next.READ_AGAIN_IN_1S, read(badDestination, 1))
    }

    @Test fun goodReadReplacesAMisreadOne() {
        assertEquals(Light.YELLOW, shown(badOrigin, 0).verdict.light)
        assertEquals(Light.GREEN, shown(offer, 1).verdict.light)
    }

    /** Otro viaje al mismo precio no hereda la zona del anterior: ahí el aviso tiene que salir. */
    @Test fun anotherTripAtTheSamePriceStillWarns() {
        shown(offer, 0)
        val another = badDestination.copy(trip = badDestination.trip?.copy(km = 2.9))
        assertEquals(Light.YELLOW, shown(another, 1).verdict.light)
    }

    /** Si además cambió el puntaje, puede ser otro pasajero: tampoco se hereda nada. */
    @Test fun anotherPassengerStillWarns() {
        shown(offer, 0)
        assertEquals(Light.YELLOW, shown(badOrigin.copy(ratingCount = 403), 1).verdict.light)
    }

    /** El origen y el destino irreconocibles a la vez ya no permiten afirmar que es el mismo viaje. */
    @Test fun bothPlacesMisreadStillWarns() {
        shown(offer, 0)
        assertEquals(Light.YELLOW, shown(badOrigin.copy(trip = badDestination.trip), 1).verdict.light)
    }
}
