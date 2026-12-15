package ar.viajes.semaforo.core.overlay

import ar.viajes.semaforo.core.rules.Light
import ar.viajes.semaforo.core.rules.RuleConfig
import ar.viajes.semaforo.core.rules.defaultBands
import ar.viajes.semaforo.core.rules.evaluate
import ar.viajes.semaforo.core.session.OverlayCommand
import ar.viajes.semaforo.core.session.Reoffer
import ar.viajes.semaforo.core.testing.offerFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class OverlayTextTest {
    private val config = RuleConfig(bands = defaultBands(1800, 22000))
    private fun verdictOf(name: String, reoffer: Reoffer? = null): OverlayCommand.ShowVerdict {
        val offer = offerFixture(name)
        return OverlayCommand.ShowVerdict(offer, evaluate(offer, emptySet(), config, 21 * 60 + 9), reoffer)
    }

    @Test fun thousands() {
        assertEquals("45.236", formatThousands(45236))
        assertEquals("648", formatThousands(648))
        assertEquals("1.000.000", formatThousands(1_000_000))
    }

    @Test fun redVerdict() {
        val c = overlayContent(verdictOf("pixel-6"), paused = false, configured = true)
        assertEquals(OverlayMode.VERDICT, c.mode)
        assertEquals(Light.RED, c.light)
        assertEquals("$/km bajo", c.title)
        assertEquals("1.097/km · 45.236/h", c.lines[0])
        assertEquals("★4,94 (369)", c.lines[1])
        assertEquals(listOf("Rojo: $/km bajo"), c.details)
    }

    @Test fun greenVerdictWithInfo() {
        val c = overlayContent(verdictOf("pixel-2"), paused = false, configured = true)
        assertEquals("Conviene", c.title)
        assertEquals("★4,96 (130) · Priority · Dinámica 5%", c.lines[1])
    }

    @Test fun reofferLine() {
        val c = overlayContent(verdictOf("pixel-5", Reoffer(14980, 247, 4)), paused = false, configured = true)
        assertEquals("Volvió, +247", c.lines[2])
    }

    @Test fun otherModes() {
        assertEquals("Pausado", overlayContent(verdictOf("pixel-2"), paused = true, configured = true).title)
        assertEquals("Configurá tus mínimos", overlayContent(null, paused = false, configured = false).title)
        assertEquals("Mirando ofertas", overlayContent(OverlayCommand.Watching, paused = false, configured = true).title)
        assertEquals(OverlayMode.WATCHING, overlayContent(null, paused = false, configured = true).mode)
    }

    @Test fun overlayNeverLooksLikeACard() {
        val contents = listOf(
            overlayContent(verdictOf("pixel-6"), false, true),
            overlayContent(verdictOf("pixel-1", Reoffer(20000, -500, 3)), false, true),
            overlayContent(null, true, true), overlayContent(null, false, false), overlayContent(null, false, true),
        )
        for (c in contents) for (t in listOf(c.title) + c.lines) {
            assertFalse("ARS" in t || "min (" in t || "km)" in t, t)
        }
    }
}
