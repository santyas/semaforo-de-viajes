package ar.viajes.semaforo.core.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InputsTest {
    @Test fun pesosConPuntosDeMiles() {
        assertEquals("18.000", formatArs(18000))
        assertEquals("950", formatArs(950))
        assertEquals("1.234.567", formatArs(1234567))
        assertEquals("0", formatArs(0))
    }

    @Test fun soloDigitosDePesos() {
        assertEquals("1200", arsDigits("$ 1.2a00"))
        assertEquals("7", arsDigits("007"))
        assertEquals("0", arsDigits("0"))
        assertEquals("123456789", arsDigits("1234567890123"))
        assertEquals("", arsDigits(""))
    }

    @Test fun decimalesConComa() {
        assertEquals("0,5", formatDecimalEs(0.5))
        assertEquals("3", formatDecimalEs(3.0))
        assertEquals("4,8", formatDecimalEs(4.8))
        assertEquals("4,85", formatDecimalEs(4.85))
    }

    @Test fun puntajeSiempreConDosDecimales() {
        assertEquals("4,80", formatRating(4.8))
        assertEquals("4,50", formatRating(4.5))
        assertEquals("4,85", formatRating(4.85))
        assertEquals("5,00", formatRating(5.0))
    }

    @Test fun valorGuardadoFueraDeLaLista() {
        assertEquals(listOf(1.0, 1.5, 2.0), withCurrent(listOf(1.0, 2.0), 1.5))
        assertEquals(listOf(1.0), withCurrent(listOf(1.0), 1.0))
        assertEquals(listOf(1.0), withCurrent(listOf(1.0), null))
        assertEquals(listOf(4.5, 4.83, 4.85), withCurrent(listOf(4.5, 4.85), 4.83))
    }

    @Test fun opciones() {
        assertEquals(4.5, RATING_OPTIONS.first())
        assertEquals(5.0, RATING_OPTIONS.last())
        assertEquals(11, RATING_OPTIONS.size)
        assertTrue(4.85 in RATING_OPTIONS)
        assertTrue(4.8 in RATING_OPTIONS)
        assertEquals(12, PICKUP_KM_OPTIONS.size)
        assertEquals(0.5, PICKUP_KM_OPTIONS.first())
        assertEquals(6.0, PICKUP_KM_OPTIONS.last())
        assertEquals((1..20).toList(), PICKUP_MIN_OPTIONS)
        assertEquals(listOf(10.0, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0), TRIP_KM_OPTIONS)
        assertEquals(listOf(0, 5, 10, 20, 30, 50, 100), TRIPS_OPTIONS)
        assertEquals(listOf(0, 5, 10, 15, 20, 25), MARGIN_OPTIONS)
    }
}
