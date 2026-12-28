package ar.viajes.semaforo.core.overlay

import ar.viajes.semaforo.core.model.Dispatch
import ar.viajes.semaforo.core.model.Field
import ar.viajes.semaforo.core.rules.Criterion
import ar.viajes.semaforo.core.rules.Light
import ar.viajes.semaforo.core.rules.Reason
import ar.viajes.semaforo.core.rules.RuleConfig
import ar.viajes.semaforo.core.rules.Verdict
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

    private fun shown(cmd: OverlayCommand?) = overlayContent(cmd, paused = false, configured = true)

    @Test fun thousands() {
        assertEquals("45.236", formatThousands(45236))
        assertEquals("648", formatThousands(648))
        assertEquals("1.000.000", formatThousands(1_000_000))
    }

    @Test fun redVerdict() {
        val c = shown(verdictOf("pixel-6"))
        assertEquals(OverlayMode.VERDICT, c.mode)
        assertEquals(Light.RED, c.light)
        assertEquals("$/km bajo", c.title)
        assertEquals(listOf("1.097/km · 45.236/h", "★4,94 (369)"), c.expanded.map { it.text })
    }

    @Test fun greenVerdictWithInfo() {
        val c = shown(verdictOf("pixel-2"))
        assertEquals("Conviene", c.title)
        assertEquals("★4,96 (130) · Priority · Dinámica 5%", c.expanded[1].text)
    }

    /** 14 viajes con 5 estrellas: rojo por pasajero nuevo, con los números de pixel-6 (1.097/km y 45.236/h). */
    private fun newPassenger(perKm: Long = 1000, doubtful: Set<Field> = emptySet()): OverlayCommand.ShowVerdict {
        val offer = offerFixture("pixel-6").copy(rating = 5.0, ratingCount = 14)
        val rules = RuleConfig(bands = defaultBands(perKm, 22000))
        return OverlayCommand.ShowVerdict(offer, evaluate(offer, doubtful, rules, 600), null)
    }

    private fun withReasons(vararg reasons: Reason): OverlayContent {
        val light = reasons.maxOf { it.light }
        val verdict = Verdict(light, reasons.first { it.light == light }, reasons.toList(), emptyList())
        return shown(OverlayCommand.ShowVerdict(offerFixture("pixel-6"), verdict, null))
    }

    private fun numbers(c: OverlayContent) = c.collapsed[0].parts.filter { it.text != " · " }

    @Test fun newPassengerShowsTripsAndRating() {
        val c = shown(newPassenger())
        assertEquals(Light.RED, c.light)
        assertEquals("Pasajero nuevo · 14 · ★5,00", c.title)
    }

    @Test fun eachNumberHasItsOwnColor() {
        fun lights(perKm: Long) = numbers(shown(newPassenger(perKm)))
        assertEquals(listOf(Part("1.097/km", Light.RED), Part("45.236/h", Light.GREEN)), lights(1800))
        assertEquals(listOf(Part("1.097/km", Light.YELLOW), Part("45.236/h", Light.GREEN)), lights(1050))
        assertEquals(listOf(Part("1.097/km", Light.GREEN), Part("45.236/h", Light.GREEN)), lights(900))
    }

    @Test fun doubtfulReadingNeverPaintsANumberGreen() {
        fun lights(perKm: Long) = numbers(shown(newPassenger(perKm, doubtful = setOf(Field.TRIP))))
        assertEquals(listOf(null, null), lights(900).map { it.light })
        assertEquals(listOf(Light.RED, null), lights(1800).map { it.light })
    }

    @Test fun missingNumberHasNoColor() {
        val cmd = newPassenger()
        val offer = cmd.offer.copy(pickup = null, arsPerKmShown = null)
        val c = shown(cmd.copy(offer = offer))
        assertEquals(listOf(Part("?/km"), Part("?/h")), numbers(c))
    }

    @Test fun lowNumbersDoNotTakeAnExtraLine() {
        val c = shown(newPassenger(1800))
        assertEquals(listOf("1.097/km · 45.236/h"), c.collapsed.map { it.text })
    }

    @Test fun otherReasonsRedsFirstThenTheRestCounted() {
        val c = withReasons(
            Reason(Criterion.READ, Light.YELLOW, "lectura dudosa"),
            Reason(Criterion.ORIGIN_ZONE, Light.RED, "zona a evitar (origen)"),
            Reason(Criterion.DEST_ZONE, Light.YELLOW, "zona no resuelta"),
            Reason(Criterion.PICKUP, Light.RED, "lejos del pasajero"),
            Reason(Criterion.ARS_PER_KM, Light.RED, "$/km bajo")
        )
        assertEquals("Zona a evitar (origen)", c.title)
        assertEquals(
            listOf(
                TextLine("Lejos del pasajero", Light.RED),
                TextLine("Lectura dudosa", Light.YELLOW),
                TextLine("+1 más")
            ),
            c.collapsed.drop(1)
        )
    }

    @Test fun expandedDoesNotRepeatTheTitleNorTheNumbers() {
        assertEquals(listOf("1.097/km · 45.236/h"), shown(newPassenger(1800)).expanded.map { it.text })
    }

    @Test fun expandedListsEveryOtherReasonInItsColor() {
        val c = withReasons(
            Reason(Criterion.READ, Light.YELLOW, "lectura dudosa"),
            Reason(Criterion.ORIGIN_ZONE, Light.RED, "zona a evitar (origen)"),
            Reason(Criterion.DEST_ZONE, Light.YELLOW, "zona no resuelta"),
            Reason(Criterion.PICKUP, Light.RED, "lejos del pasajero")
        )
        assertEquals(
            listOf(
                TextLine("Lejos del pasajero", Light.RED),
                TextLine("Lectura dudosa", Light.YELLOW),
                TextLine("Zona no resuelta", Light.YELLOW),
                TextLine("★4,94 (369)")
            ),
            c.expanded.drop(1)
        )
    }

    /** Lo que ya dice la tarjeta al lado del globito no se repite. */
    @Test fun sharedAndVerifiedAreNotRepeated() {
        val offer = offerFixture("pixel-6").copy(dispatch = Dispatch.SHARED, verified = true)
        val c = shown(OverlayCommand.ShowVerdict(offer, evaluate(offer, emptySet(), config, 600), null))
        assertEquals("★4,94 (369)", c.expanded[1].text)
    }

    @Test fun longTripShowsItsKm() {
        val base = offerFixture("pixel-6")
        val offer = base.copy(trip = base.trip!!.copy(km = 37.3))
        val rules = config.copy(maxTripKm = 10.0)
        val c = shown(OverlayCommand.ShowVerdict(offer, evaluate(offer, emptySet(), rules, 600), null))
        assertEquals(TextLine("Viaje largo · 37,3 km", Light.YELLOW), c.collapsed[1])
        assertEquals(TextLine("Viaje largo · 37,3 km", Light.YELLOW), c.expanded[1])
    }

    @Test fun reofferLine() {
        val c = shown(verdictOf("pixel-5", Reoffer(14980, 247, 4)))
        assertEquals("Volvió, +247", c.expanded.last().text)
    }

    @Test fun otherModes() {
        assertEquals("Pausado", overlayContent(verdictOf("pixel-2"), paused = true, configured = true).title)
        assertEquals("Configurá tus mínimos", overlayContent(null, paused = false, configured = false).title)
        assertEquals("Mirando ofertas", shown(OverlayCommand.Watching).title)
        assertEquals(OverlayMode.WATCHING, shown(null).mode)
    }

    @Test fun overlayNeverLooksLikeACard() {
        val contents = listOf(
            shown(verdictOf("pixel-6")),
            shown(verdictOf("pixel-1", Reoffer(20000, -500, 3))),
            shown(newPassenger()),
            overlayContent(null, true, true),
            overlayContent(null, false, false),
            overlayContent(null, false, true)
        )
        for (c in contents) {
            for (t in listOf(c.title) + (c.collapsed + c.expanded).map { it.text }) {
                assertFalse("ARS" in t || "min (" in t || "km)" in t, t)
            }
        }
    }
}
