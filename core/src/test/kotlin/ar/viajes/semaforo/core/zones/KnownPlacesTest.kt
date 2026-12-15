package ar.viajes.semaforo.core.zones

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KnownPlacesTest {
    @Test fun lists() {
        assertEquals(48, CABA_BARRIOS.size)
        assertEquals(24, GBA_PARTIDOS.size)
    }

    @Test fun suggestions() {
        assertEquals("Núñez", suggestPlaces("nun").first())
        assertEquals("Vicente López", suggestPlaces("vicente").first())
        assertEquals("Villa Devoto", suggestPlaces("devoto").first())
    }

    /** La app de viajes escribe "Monserrat" (grafía oficial); antes daba "zona no resuelta". */
    @Test fun monserratComoLoEscribeLaApp() {
        assertTrue(isKnownPlace("Monserrat"))
        assertEquals(canonicalPlace("Montserrat"), canonicalPlace("Monserrat"))
    }

    @Test fun sanMartinAlias() = assertEquals(canonicalPlace("General San Martín"), canonicalPlace("San Martin"))
}
