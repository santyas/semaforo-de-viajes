package ar.viajes.semaforo.core.parse

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NumbersTest {
    @Test fun arsFormats() {
        assertEquals(15227L, parseArs("15.227 ARS"))
        assertEquals(3949L, parseArs("ARS3,949"))
        assertEquals(2115L, parseArs("+ARS2,115.00 incluido"))
        assertEquals(2115L, parseArs("+2.115,00 ARS incluido para inicio de"))
        assertEquals(885L, parseArs("+885,00 ARS incluido para inicio de"))
        assertEquals(1006L, parseArs("1.006 ARS/km est."))
        assertEquals(648L, parseArs("648 ARS/km est."))
        assertNull(parseArs("Aceptar"))
    }

    @Test fun ratingFormats() {
        assertEquals(RatingRead(5.00, 9), parseRating("★ 5,00 (9)"))
        assertEquals(RatingRead(4.95, 180), parseRating("* 4,95 (180)"))
        assertEquals(RatingRead(5.00, 26), parseRating("5.00 (26)"))
        assertEquals(RatingRead(4.79, 56), parseRating("4,79 (56)"))
        assertNull(parseRating("5,00 (9"))
    }

    @Test fun legHeaders() {
        assertEquals(LegHeader(2, 0.3), parseLegHeader("2 min (0.3 km)"))
        assertEquals(LegHeader(48, 32.0), parseLegHeader("48 min (32.0 km)"))
        assertEquals(LegHeader(65, 60.2), parseLegHeader("1 h 5 min (60.2 km)"))
        assertNull(parseLegHeader("8 min • 1.9 km • ARS2,078/km est."))
    }
}

class LegHeaderOcrTest {
    @Test fun hourGluedToMinutes() {
        kotlin.test.assertEquals(LegHeader(62, 22.0), parseLegHeader("lh2 min (22.0 km)"))
        kotlin.test.assertEquals(LegHeader(62, 22.0), parseLegHeader("lh 2 min (22.0 km)"))
    }
}

class LegHeaderOcrMoreTest {
    @Test fun everythingGlued() = kotlin.test.assertEquals(LegHeader(78, 39.0), parseLegHeader("lhl8 min (39.0 km)"))

    @Test fun appShowsOneDecimal() = kotlin.test.assertEquals(LegHeader(5, 1.1), parseLegHeader("5 min (1.1l km)"))

    /** En vivo el OCR leyó "0.4" como "0.,4" y la recogida quedó ilegible. */
    @Test fun dotAndCommaTogether() = kotlin.test.assertEquals(LegHeader(3, 0.4), parseLegHeader("3 min (0.,4 km)"))
}
