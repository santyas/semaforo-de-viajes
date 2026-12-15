package ar.viajes.semaforo.core.parse

import ar.viajes.semaforo.core.model.Dispatch
import ar.viajes.semaforo.core.model.Dispatch.EXCLUSIVE
import ar.viajes.semaforo.core.model.Dispatch.SHARED
import ar.viajes.semaforo.core.model.Field
import ar.viajes.semaforo.core.model.Jurisdiction
import ar.viajes.semaforo.core.model.Offer
import ar.viajes.semaforo.core.model.Product
import ar.viajes.semaforo.core.model.Product.PRIORITY
import ar.viajes.semaforo.core.model.Product.STANDARD
import ar.viajes.semaforo.core.model.TargetApp
import ar.viajes.semaforo.core.testing.ocrFixture
import ar.viajes.semaforo.core.testing.offerFixture
import ar.viajes.semaforo.core.testing.toOcrLines
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfferParserTest {

    private data class Expected(
        val product: Product, val dispatch: Dispatch, val price: Long, val perKm: Long, val bonus: Long?,
        val rating: Double, val count: Int, val verified: Boolean, val longChip: Boolean,
        val pickupMin: Int, val pickupKm: Double, val pickupName: String,
        val tripMin: Int, val tripKm: Double, val tripName: String, val tripPartido: String?,
    )

    private val table = mapOf(
        "pixel-0" to Expected(STANDARD, EXCLUSIVE, 14980, 648, null, 5.00, 9, true, false, 2, 0.3, "Nuñez", 33, 22.8, "Ciudad Madero", "La Matanza"),
        "pixel-1" to Expected(PRIORITY, EXCLUSIVE, 23208, 721, 2115, 5.00, 2, true, true, 2, 0.2, "Nuñez", 48, 32.0, "Ingeniero Budge", "Lomas de Zamora"),
        "pixel-2" to Expected(PRIORITY, EXCLUSIVE, 15404, 2751, 885, 4.96, 130, false, false, 2, 0.5, "Nuñez", 20, 5.1, "Colegiales", null),
        "pixel-3" to Expected(STANDARD, EXCLUSIVE, 13886, 1006, null, 4.95, 180, false, false, 5, 1.1, "Nuñez", 30, 12.7, "Villa Ballester", "San Martin"),
        "pixel-4" to Expected(STANDARD, EXCLUSIVE, 12537, 589, null, 4.79, 56, true, false, 7, 1.8, "Belgrano", 26, 19.5, "Don Torcuato", "Tigre"),
        "pixel-5" to Expected(STANDARD, EXCLUSIVE, 15227, 662, null, 5.00, 9, true, false, 2, 0.3, "Nuñez", 34, 22.7, "Ciudad Madero", "La Matanza"),
        "pixel-6" to Expected(STANDARD, EXCLUSIVE, 23372, 1097, null, 4.94, 369, false, false, 2, 0.3, "Nuñez", 29, 21.0, "Tigre", "Tigre"),
        "telb-3949" to Expected(STANDARD, EXCLUSIVE, 3949, 2078, null, 5.00, 26, false, false, 2, 0.5, "Villa Pueyrredón", 6, 1.4, "Villa Devoto", null),
        "telb-5705" to Expected(STANDARD, SHARED, 5705, 1902, 2115, 4.98, 99, false, false, 4, 0.5, "Balvanera", 14, 2.5, "Recoleta", null),
    )

    @Test fun allFixturesMatchTable() {
        for ((name, e) in table) {
            val result = parseOffer(ocrFixture(name))
            assertIs<ParseResult.Ok>(result, name)
            assertTrue(result.unreadable.isEmpty(), "$name unreadable=${result.unreadable}")
            val o = result.offer
            assertEquals(e.product, o.product, name)
            assertEquals(e.dispatch, o.dispatch, name)
            assertEquals(e.price, o.priceArs, name)
            assertEquals(e.perKm, o.arsPerKmShown, name)
            assertEquals(e.bonus, o.includedBonusArs, name)
            assertEquals(e.rating, o.rating, name)
            assertEquals(e.count, o.ratingCount, name)
            assertEquals(e.verified, o.verified, name)
            assertEquals(e.longChip, o.longTripChip, name)
            assertEquals(e.pickupMin, o.pickup?.minutes, name)
            assertEquals(e.pickupKm, o.pickup?.km, name)
            assertEquals(e.pickupName, o.pickup?.place?.let { it.barrio ?: it.locality }, name)
            assertEquals(e.tripMin, o.trip?.minutes, name)
            assertEquals(e.tripKm, o.trip?.km, name)
            assertEquals(e.tripName, o.trip?.place?.let { it.barrio ?: it.locality }, name)
            assertEquals(e.tripPartido, o.trip?.place?.partido, name)
        }
    }

    @Test fun cabaDestinationsAreCaba() {
        assertEquals(Jurisdiction.CABA, offerFixture("pixel-2").trip?.place?.jurisdiction)
        assertEquals(Jurisdiction.CABA, offerFixture("telb-5705").trip?.place?.jurisdiction)
    }

    @Test fun derivedValues() {
        val p6 = offerFixture("pixel-6")
        assertEquals(21.3, p6.totalKm!!, 1e-9)
        assertEquals(31, p6.totalMinutes)
        assertEquals(45236L, p6.arsPerHour)
        assertEquals(1097L, p6.arsPerKm)
        assertEquals(42010L, offerFixture("pixel-2").arsPerHour)
        assertEquals(29617L, offerFixture("telb-3949").arsPerHour)
        assertEquals(37, offerFixture("telb-5705").bonusPercent)
        assertEquals(offerFixture("pixel-0").key, offerFixture("pixel-5").key)
    }

    @Test fun notAnOfferWithoutButton() {
        val lines = ocrFixture("pixel-0").filterNot { it.text == "Aceptar" }
        assertIs<ParseResult.NotAnOffer>(parseOffer(lines))
    }

    @Test fun notAnOfferHomeScreen() {
        val lines = listOf("+2.385 ARS", "+1.775 ARS", "1-2 min", "Buscando viajes").toOcrLines()
        assertIs<ParseResult.NotAnOffer>(parseOffer(lines))
    }

    @Test fun brokenRatingIsUnreadable() {
        val lines = ocrFixture("pixel-0").map { if (it.text == "5,00 (9)") it.copy(text = "5,00 (9") else it }
        val result = parseOffer(lines)
        assertIs<ParseResult.Ok>(result)
        assertNull(result.offer.rating)
        assertTrue(Field.RATING in result.unreadable)
    }

    /** La marca no está escrita en el parser: sale de la app de viajes configurada. */
    @Test fun productNameComesFromTargetBrand() {
        val zeta = TargetApp(packageName = "com.zeta.driver", brand = "Zeta")
        val card = listOf("ZetaX", "Exclusiva", "13.886 ARS", "1.006 ARS/km est.", "Aceptar").toOcrLines()
        val read = parseOffer(card, zeta)
        assertIs<ParseResult.Ok>(read)
        assertEquals(STANDARD, read.offer.product)
        assertEquals("ZetaX", read.offer.productLabel)

        val other = parseOffer(card, TargetApp(packageName = "com.otra.driver", brand = "Otra"))
        assertIs<ParseResult.Ok>(other)
        assertEquals(Product.OTHER, other.offer.product)
    }
}
