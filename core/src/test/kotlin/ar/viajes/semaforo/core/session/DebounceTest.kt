package ar.viajes.semaforo.core.session

import kotlin.test.Test
import kotlin.test.assertEquals

class DebounceTest {
    @Test fun quietEventWaitsFullDelay() = assertEquals(250L, Debounce(250, 1000).delayFor(0))

    @Test fun steadyStreamStillFiresWithinMaxWait() {
        val d = Debounce(250, 1000)
        var now = 0L
        var due = now + d.delayFor(now)
        while (now < 5_000) { now += 100; if (now >= due) break; due = now + d.delayFor(now) }
        assertEquals(1_000L, due)
    }

    @Test fun firedStartsNewBurst() {
        val d = Debounce(250, 1000)
        d.delayFor(0); d.delayFor(900)
        d.fired()
        assertEquals(250L, d.delayFor(2_000))
    }
}
