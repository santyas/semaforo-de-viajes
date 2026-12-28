package ar.viajes.semaforo.core.session

import ar.viajes.semaforo.core.parse.ParseResult
import ar.viajes.semaforo.core.parse.parseOffer
import ar.viajes.semaforo.core.rules.RuleConfig
import ar.viajes.semaforo.core.rules.defaultBands
import ar.viajes.semaforo.core.rules.evaluate
import ar.viajes.semaforo.core.testing.ocrFixture
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NeedsScreenTest {
    private val config = RuleConfig(bands = defaultBands(1800, 22000))
    private fun session() = OfferSession({ o, u -> evaluate(o, u, config, 21 * 60) }, ReofferTracker())
    private fun read(name: String) = parseOffer(ocrFixture(name))
    private val miss = ParseResult.NotAnOffer("sin tarjeta")
    private val t0 = 1_000_000L

    /** Con una tarjeta en el globo manda la relectura de cada segundo: lo que diga la pantalla no cambia nada. */
    @Test fun screenIsNotNeededWhileACardIsActive() {
        val s = session()
        assertTrue(s.needsScreen)
        s.onRead(read("pixel-6"), t0)
        assertFalse(s.needsScreen)
        s.onRead(miss, t0 + 1_000)
        assertFalse(s.needsScreen)
        s.onRead(miss, t0 + 2_000)
        assertTrue(s.needsScreen)
    }

    @Test fun screenIsNotNeededWhilePaused() {
        val s = session().apply { paused = true }
        assertFalse(s.needsScreen)
        s.paused = false
        assertTrue(s.needsScreen)
    }
}
