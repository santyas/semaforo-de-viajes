package ar.viajes.semaforo.core.parse

import ar.viajes.semaforo.core.model.Dispatch
import ar.viajes.semaforo.core.model.Product
import ar.viajes.semaforo.core.testing.realOcrFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Lecturas reales de ML Kit sobre las capturas: íconos pegados al texto y etiquetas del mapa mezcladas. */
class RealOcrTest {
    private fun ok(name: String): ParseResult.Ok {
        val r = parseOffer(realOcrFixture(name))
        assertIs<ParseResult.Ok>(r, name)
        assertTrue(r.unreadable.isEmpty(), "$name unreadable=${r.unreadable}")
        return r
    }

    @Test fun pixel0MapNoiseDoesNotLeakIntoAddress() {
        val o = ok("pixel-0").offer
        assertEquals(Product.STANDARD, o.product)
        assertEquals(14980L, o.priceArs)
        assertEquals("Amenábar, CABA - Nuñez", o.pickup?.place?.raw)
        assertEquals("Junín 1120, Ciudad Madero, La Matanza", o.trip?.place?.raw)
        assertEquals("La Matanza", o.trip?.place?.partido)
        assertTrue(o.verified)
    }

    @Test fun pixel1IconGluedToProduct() {
        val o = ok("pixel-1").offer
        assertEquals(Product.PRIORITY, o.product)
        assertEquals(2115L, o.includedBonusArs)
        assertEquals("Barrio Obrero, Lima y Salta, Ingeniero Budge, Lomas de Zamora", o.trip?.place?.raw)
        assertTrue(o.longTripChip)
    }

    @Test fun telBIconGluedToLegHeader() {
        val o = ok("telb-5705").offer
        assertEquals(Dispatch.SHARED, o.dispatch)
        assertEquals(1902L, o.arsPerKmShown)
        assertEquals(4.98, o.rating)
        assertEquals(14, o.trip?.minutes)
        assertEquals(2.5, o.trip?.km)
        assertEquals("Marcelo Torcuato de Alvear 1450, CABA - Recoleta", o.trip?.place?.raw)
        assertEquals("Recoleta", o.trip?.place?.barrio)
    }
}

/** Lecturas en vivo del Pixel 7a (Android 17) durante la prueba del 14/12. */
class LiveOcrTest {
    private fun offer(name: String) = (parseOffer(realOcrFixture(name)) as ParseResult.Ok).offer

    @Test fun iconGluedToTripHeaderKeepsAddress() {
        val o = offer("pixel7a-13485-icono-destino")
        assertEquals(33, o.trip?.minutes)
        assertEquals("San Isidro", o.trip?.place?.partido)
        assertEquals("Nuñez", o.pickup?.place?.barrio)
    }

    @Test fun ocrSpacingAndIlConfusionKeepSameKey() =
        assertEquals(offer("pixel7a-13485").key, offer("pixel7a-13485-icono-destino").key)
}

class LiveOcrHoursTest {
    @Test fun hourReadAsLetterL() {
        val o = (parseOffer(realOcrFixture("pixel7a-29241-1h18")) as ParseResult.Ok).offer
        assertEquals(78, o.trip?.minutes)
        assertEquals(39.0, o.trip?.km)
        assertEquals("Quilmes", o.trip?.place?.partido)
    }

    @Test fun impossibleSpeedIsUnreadable() {
        // Si se perdiera la hora: 39 km en 18 min = 130 km/h → no se puede confiar en el tramo.
        val lines = realOcrFixture("pixel7a-29241-1h18").map {
            if (it.text.startsWith("lh l8")) it.copy(text = "h 18 min (39.0 km)") else it
        }
        val r = parseOffer(lines) as ParseResult.Ok
        assertTrue(ar.viajes.semaforo.core.model.Field.TRIP in r.unreadable)
    }
}

class LivePickupTest {
    private val name = "pixel7a-5813-km-con-l"

    @Test fun kmWithLetterL() {
        val o = (parseOffer(realOcrFixture(name)) as ParseResult.Ok).offer
        assertEquals(5, o.pickup?.minutes)
        assertEquals(1.1, o.pickup?.km)
        assertEquals("Nuñez", o.pickup?.place?.barrio)
        assertEquals(16, o.trip?.minutes)
        assertEquals("Vicente Lopez", o.trip?.place?.partido)
    }

    @Test fun unreadablePickupHeaderDoesNotShiftTripIntoPickup() {
        val lines = realOcrFixture(name).map { if (it.text.startsWith("5 min")) it.copy(text = "5 min (?.? km)") else it }
        val r = parseOffer(lines) as ParseResult.Ok
        assertTrue(ar.viajes.semaforo.core.model.Field.PICKUP in r.unreadable)
        assertEquals(null, r.offer.pickup)
        assertEquals(16, r.offer.trip?.minutes)
    }
}

class LivePickupTrailingLTest {
    @Test fun kmWithTrailingL() {
        val r = parseOffer(realOcrFixture("pixel7a-7098-recogida")) as ParseResult.Ok
        assertTrue(r.unreadable.isEmpty(), "${r.unreadable}")
        assertEquals(6, r.offer.pickup?.minutes)
        assertEquals("Nuñez", r.offer.pickup?.place?.barrio)
        assertEquals(20, r.offer.trip?.minutes)
        assertEquals("Villa Urquiza", r.offer.trip?.place?.barrio)
    }
}

class LivePickupDotCommaTest {
    @Test fun kmWithDotAndComma() {
        val r = parseOffer(realOcrFixture("pixel7a-4577-km-punto-coma")) as ParseResult.Ok
        assertTrue(r.unreadable.isEmpty(), "${r.unreadable}")
        assertEquals(3, r.offer.pickup?.minutes)
        assertEquals(0.4, r.offer.pickup?.km)
        assertEquals(11, r.offer.trip?.minutes)
        assertEquals(2.5, r.offer.trip?.km)
    }
}

class LivePriceTest {
    private fun ok(name: String) = parseOffer(realOcrFixture(name)).also { assertIs<ParseResult.Ok>(it, name) } as ParseResult.Ok

    @Test fun priceWithLetterL() {
        val r = ok("pixel7a-11488-precio-con-l")
        assertEquals(11488L, r.offer.priceArs)
        assertEquals(1222L, r.offer.arsPerKmShown)
        assertEquals(4.93, r.offer.rating)
        assertEquals(1378, r.offer.ratingCount)
        assertEquals("Recoleta", r.offer.trip?.place?.barrio)
    }

    @Test fun priceWithoutThousandsDotAndRatingWithoutComma() {
        val r = ok("pixel7a-7098-sin-punto")
        assertEquals(7098L, r.offer.priceArs)
        assertEquals(1314L, r.offer.arsPerKmShown)
        assertEquals(4.92, r.offer.rating)
        assertEquals(391, r.offer.ratingCount)
    }
}

class LiveStopTest {
    @Test fun intermediateStopIsNotPartOfAddress() {
        val r = parseOffer(realOcrFixture("pixel7a-12398-una-parada")) as ParseResult.Ok
        assertEquals("Avenida Congreso, CABA - Nuñez", r.offer.pickup?.place?.raw)
        assertEquals("Nuñez", r.offer.pickup?.place?.barrio)
        assertEquals(1, r.offer.extraStops)
        assertEquals(40, r.offer.trip?.minutes)
    }
}
