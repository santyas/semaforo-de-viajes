package ar.viajes.semaforo.core.rules

import ar.viajes.semaforo.core.model.Field
import ar.viajes.semaforo.core.rules.Criterion.DEST_ZONE
import ar.viajes.semaforo.core.rules.Criterion.LONG_TRIP
import ar.viajes.semaforo.core.rules.Criterion.MIN_FARE
import ar.viajes.semaforo.core.rules.Criterion.ORIGIN_ZONE
import ar.viajes.semaforo.core.rules.Criterion.PASSENGER
import ar.viajes.semaforo.core.rules.Light.GREEN
import ar.viajes.semaforo.core.rules.Light.RED
import ar.viajes.semaforo.core.rules.Light.YELLOW
import ar.viajes.semaforo.core.rules.ZoneCategory.AVOID
import ar.viajes.semaforo.core.rules.ZoneCategory.PREFERRED
import ar.viajes.semaforo.core.testing.offerFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EvaluateTest {
    private val c = RuleConfig(bands = defaultBands(1800, 22000))
    private fun at(h: Int, m: Int) = h * 60 + m
    private fun Verdict.has(criterion: Criterion, light: Light, short: String? = null) =
        reasons.any { it.criterion == criterion && it.light == light && (short == null || it.short == short) }

    @Test fun pixel6RedForArsPerKm() {
        val v = evaluate(offerFixture("pixel-6"), emptySet(), c, at(21, 9))
        assertEquals(RED, v.light)
        assertEquals("$/km bajo", v.main?.short)
    }

    @Test fun priorityGreen() {
        val v = evaluate(offerFixture("pixel-2"), emptySet(), c, at(21, 5))
        assertEquals(GREEN, v.light)
        assertNull(v.main)
        assertEquals(listOf("Priority", "Dinámica 5%"), v.info)
    }

    @Test fun telBGreenThenYellowWhenMarginal() {
        val o = offerFixture("telb-3949")
        assertEquals(GREEN, evaluate(o, emptySet(), c, at(7, 8)).light)
        val v = evaluate(o, emptySet(), RuleConfig(bands = defaultBands(1900, 22000)), at(7, 8))
        assertEquals(YELLOW, v.light)
        assertEquals("$/km justo", v.main?.short)
    }

    @Test fun fewTripsRed() {
        val v = evaluate(offerFixture("pixel-0"), emptySet(), c, at(21, 4))
        assertEquals(RED, v.light)
        assertEquals("pasajero nuevo", v.main?.short)
    }

    @Test fun lowRatingRed() =
        assertTrue(evaluate(offerFixture("pixel-4"), emptySet(), c, at(21, 8)).has(PASSENGER, RED, "puntaje bajo"))

    @Test fun unreadableRatingNeverGreen() {
        val o = offerFixture("pixel-2").copy(rating = null, ratingCount = null)
        val v = evaluate(o, setOf(Field.RATING), c, at(21, 5))
        assertEquals(YELLOW, v.light)
        assertEquals("lectura dudosa", v.main?.short)
    }

    @Test fun pickupTooFar() {
        val o = offerFixture("pixel-3").let { it.copy(pickup = it.pickup!!.copy(minutes = 9)) }
        val v = evaluate(o, emptySet(), c, at(21, 5))
        assertEquals(RED, v.light)
        assertEquals("lejos del pasajero", v.main?.short)
    }

    @Test fun avoidDestination() {
        val cfg = c.copy(zones = listOf(NamedZone("Tigre", AVOID)))
        assertTrue(evaluate(offerFixture("pixel-6"), emptySet(), cfg, at(21, 9)).has(DEST_ZONE, RED, "zona a evitar (destino)"))
    }

    @Test fun zoneNameAccentInsensitive() {
        val cfg = c.copy(zones = listOf(NamedZone("Núñez", AVOID)))
        assertTrue(evaluate(offerFixture("pixel-2"), emptySet(), cfg, at(21, 5)).has(ORIGIN_ZONE, RED, "zona a evitar (origen)"))
    }

    @Test fun zoneScheduleWrapsMidnight() {
        val cfg = c.copy(zones = listOf(NamedZone("Nuñez", AVOID, Schedule(1320, 360))))
        val o = offerFixture("pixel-2")
        assertTrue(evaluate(o, emptySet(), cfg, 1410).has(ORIGIN_ZONE, RED))
        assertTrue(evaluate(o, emptySet(), cfg, 1260).reasons.none { it.criterion == ORIGIN_ZONE })
        assertEquals(RED, evaluate(o, emptySet(), cfg, 300).light)
    }

    @Test fun originMustBePreferred() {
        val cfg = c.copy(zones = listOf(NamedZone("Vicente López", PREFERRED)), originMustBePreferred = true)
        val v = evaluate(offerFixture("pixel-2"), emptySet(), cfg, at(21, 5))
        assertEquals(RED, v.light)
        assertEquals("fuera de tus zonas", v.main?.short)
    }

    @Test fun minFare() =
        assertTrue(evaluate(offerFixture("pixel-3"), emptySet(), c.copy(minFareArs = 15000), at(21, 5)).has(MIN_FARE, RED, "monto bajo"))

    @Test fun longTripYellow() =
        assertTrue(evaluate(offerFixture("pixel-0"), emptySet(), c.copy(maxTripKm = 20.0), at(21, 4)).has(LONG_TRIP, YELLOW, "viaje largo"))

    @Test fun bandSelectionWrapsMidnight() {
        val b = defaultBands(1800, 22000)
        assertEquals("Noche", bandAt(b, 1439).name)
        assertEquals("Madrugada", bandAt(b, 0).name)
        assertEquals("Madrugada", bandAt(b, 359).name)
        assertEquals("Día", bandAt(b, 360).name)
        assertEquals("Día", bandAt(b, 1199).name)
        assertEquals("Noche", bandAt(b, 1200).name)
    }
}

class EvaluateAliasTest {
    @Test fun sanMartinAlias() {
        val cfg = RuleConfig(bands = defaultBands(1800, 22000), zones = listOf(NamedZone("General San Martín", AVOID)))
        val v = evaluate(offerFixture("pixel-3"), emptySet(), cfg, 21 * 60)
        assertTrue(v.reasons.any { it.criterion == DEST_ZONE && it.light == RED })
    }
}

class UnresolvedZoneTest {
    private val cfg = RuleConfig(bands = defaultBands(1800, 22000), zones = listOf(NamedZone("Lomas de Zamora", AVOID)))

    /** pixel-1 con el segundo renglón del destino perdido: queda "…, Ingeniero" como partido. */
    private fun truncated() = (ar.viajes.semaforo.core.parse.parseOffer(
        ar.viajes.semaforo.core.testing.ocrFixture("pixel-1").filter { it.text != "Budge, Lomas de Zamora" },
    ) as ar.viajes.semaforo.core.parse.ParseResult.Ok).offer

    @Test fun unresolvedDestinationIsYellowNotSilent() {
        val v = evaluate(truncated(), emptySet(), cfg, 21 * 60)
        assertTrue(v.reasons.any { it.criterion == DEST_ZONE && it.light == YELLOW && it.short == "zona no resuelta" })
    }

    @Test fun noZonesConfiguredNoZoneCheck() {
        val v = evaluate(truncated(), emptySet(), cfg.copy(zones = emptyList()), 21 * 60)
        assertTrue(v.reasons.none { it.short == "zona no resuelta" })
    }

    @Test fun outerPartidoResolves() {
        val o = offerFixture("pixel-0")
        val pilar = o.copy(trip = o.trip!!.copy(place = ar.viajes.semaforo.core.parse.parsePlace("Ruta 8 km 50, Pilar")))
        val v = evaluate(pilar, emptySet(), cfg, 21 * 60)
        assertTrue(v.reasons.none { it.short == "zona no resuelta" })
    }
}

class StopsInfoTest {
    @Test fun stopShownAsInfo() {
        val o = offerFixture("pixel-2").copy(extraStops = 1)
        val v = evaluate(o, emptySet(), RuleConfig(bands = defaultBands(1800, 22000)), 21 * 60)
        assertTrue("1 parada" in v.info)
    }
}
