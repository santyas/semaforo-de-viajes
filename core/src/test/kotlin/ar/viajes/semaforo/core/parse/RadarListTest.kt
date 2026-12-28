package ar.viajes.semaforo.core.parse

import ar.viajes.semaforo.core.model.Field
import ar.viajes.semaforo.core.testing.TEST_TARGET
import ar.viajes.semaforo.core.testing.toOcrLines
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La lista "Radar de viajes" muestra varias tarjetas juntas: los datos de una nunca completan los de otra. */
class RadarListTest {
    private val firstCard = listOf(
        "AcmeX", "3.590 ARS", "898 ARS/km est.", "★ 4,60 (36)",
        "3 min (0.6 km)", "Núñez, CABA - Nuñez", "11 min (3.4 km)", "Húsares 100, CABA - Belgrano", "Me interesa"
    )
    private val secondCard = listOf(
        "Acme Priority", "6.411 ARS", "689 ARS/km est.", "★ 4,86 (172)",
        "4 min (0.7 km)", "Quesada, CABA - Nuñez", "20 min (8.6 km)", "Gorriti 100, CABA - Palermo", "Me interesa"
    )

    private fun readList(vararg cards: List<String>) =
        parseOffer(cards.toList().flatten().toOcrLines(), TEST_TARGET) as ParseResult.Ok

    @Test fun inAListTheFirstCardNeverBorrowsTheTripOfTheNext() {
        val read = readList(firstCard - "11 min (3.4 km)", secondCard)
        assertEquals(3590L, read.offer.priceArs)
        assertNull(read.offer.trip)
        assertTrue(Field.TRIP in read.unreadable)
    }

    @Test fun inAListTheFirstCardNeverBorrowsTheRatingOfTheNext() {
        val read = readList(firstCard - "★ 4,60 (36)", secondCard)
        assertNull(read.offer.rating)
        assertTrue(Field.RATING in read.unreadable)
    }

    @Test fun inAListACardWithoutItsButtonIsSkippedWhole() {
        val read = readList(firstCard - "Me interesa", secondCard)
        assertEquals(6411L, read.offer.priceArs)
        assertEquals(4, read.offer.pickup?.minutes)
        assertEquals(20, read.offer.trip?.minutes)
    }

    @Test fun inAListACardNeverBorrowsTheProductOfThePrevious() {
        val read = readList(firstCard - "Me interesa", secondCard - "Acme Priority")
        assertEquals("", read.offer.productLabel)
    }
}
