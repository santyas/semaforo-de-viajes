package ar.viajes.semaforo.core.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ClockTest {
    @Test fun parse() {
        assertEquals(1320, parseClock("22:00"))
        assertEquals(360, parseClock("6:00"))
        assertEquals(0, parseClock("00:00"))
        assertNull(parseClock("24:00"))
        assertNull(parseClock("22"))
    }

    @Test fun format() {
        assertEquals("22:00", formatClock(1320))
        assertEquals("06:05", formatClock(365))
    }
}

class DecimalTest {
    @Test fun commaOrDot() {
        assertEquals(3.5, parseDecimal("3,5"))
        assertEquals(3.5, parseDecimal(" 3.5 "))
        assertNull(parseDecimal("tres"))
    }
}
