package ar.viajes.semaforo.core.session

import ar.viajes.semaforo.core.parse.ParseResult
import ar.viajes.semaforo.core.parse.parseOffer
import ar.viajes.semaforo.core.rules.RuleConfig
import ar.viajes.semaforo.core.rules.defaultBands
import ar.viajes.semaforo.core.rules.evaluate
import ar.viajes.semaforo.core.testing.ocrFixture
import ar.viajes.semaforo.core.testing.realOcrFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class OfferSessionTest {
    private val config = RuleConfig(bands = defaultBands(1800, 22000))
    private fun session() = OfferSession({ o, u -> evaluate(o, u, config, 21 * 60) }, ReofferTracker())
    private fun read(name: String) = parseOffer(ocrFixture(name))
    private val miss = ParseResult.NotAnOffer("sin tarjeta")
    private val t0 = 1_000_000L

    @Test fun hiddenScreenRequestsRead() {
        val s = session()
        assertEquals(Next.READ_NOW, s.onScreen(ScreenState.OFFER_HIDDEN, t0))
        assertEquals(Next.NONE, s.onScreen(ScreenState.READABLE, t0))
    }

    @Test fun sameCardReReadDoesNotReRender() {
        val s = session()
        val (first, next) = s.onRead(read("pixel-6"), t0)
        assertIs<OverlayCommand.ShowVerdict>(first)
        assertEquals(Next.READ_AGAIN_IN_1S, next)
        assertEquals(null to Next.READ_AGAIN_IN_1S, s.onRead(read("pixel-6"), t0 + 1_000))
    }

    /** En vivo: 🟢, una lectura peor de la misma tarjeta daba 🟡 "lectura dudosa" y después 🟢 otra vez. */
    @Test fun worseReadOfSameCardKeepsBetterOne() {
        val s = session()
        assertIs<OverlayCommand.ShowVerdict>(s.onRead(parseOffer(realOcrFixture("pixel7a-4577")), t0).first)
        val worse = parseOffer(realOcrFixture("pixel7a-4577")).let { ok ->
            ok as ParseResult.Ok
            ParseResult.Ok(ok.offer.copy(pickup = null), setOf(ar.viajes.semaforo.core.model.Field.PICKUP))
        }
        assertEquals(null to Next.READ_AGAIN_IN_1S, s.onRead(worse, t0 + 1_000))
    }

    @Test fun twoMissesClose() {
        val s = session()
        s.onRead(read("pixel-6"), t0)
        assertEquals(null to Next.READ_AGAIN_IN_1S, s.onRead(miss, t0 + 1_000))
        assertEquals(OverlayCommand.Watching to Next.NONE, s.onRead(miss, t0 + 2_000))
    }

    @Test fun missWithoutCardDoesNothing() {
        assertEquals(null to Next.NONE, session().onRead(miss, t0))
    }

    @Test fun pausedIgnoresEverything() {
        val s = session().apply { paused = true }
        assertEquals(Next.NONE, s.onScreen(ScreenState.OFFER_HIDDEN, t0))
        assertEquals(null to Next.NONE, s.onRead(read("pixel-6"), t0))
    }

    @Test fun newCardAfterCloseShowsVerdict() {
        val s = session()
        s.onRead(read("pixel-6"), t0)
        s.onRead(miss, t0 + 1_000); s.onRead(miss, t0 + 2_000)
        assertIs<OverlayCommand.ShowVerdict>(s.onRead(read("pixel-6"), t0 + 3_000).first)
    }

    @Test fun reofferAttachedOnce() {
        val s = session()
        val first = s.onRead(read("pixel-0"), t0).first
        assertIs<OverlayCommand.ShowVerdict>(first)
        assertNull(first.reoffer)
        s.onRead(miss, t0 + 1_000); s.onRead(miss, t0 + 2_000)
        val again = s.onRead(read("pixel-5"), t0 + 4 * 60_000).first
        assertIs<OverlayCommand.ShowVerdict>(again)
        assertEquals(247L, again.reoffer?.deltaArs)
    }

    @Test fun pauseDuringCardThenResumeReadsAgain() {
        val s = session()
        s.onScreen(ScreenState.OFFER_HIDDEN, t0)
        s.onRead(read("pixel-6"), t0)
        s.paused = true
        s.paused = false
        assertEquals(Next.READ_NOW, s.onScreen(ScreenState.OFFER_HIDDEN, t0 + 5_000))
    }

    @Test fun betterReadOfSameCardUpdatesVerdict() {
        val s = session()
        val broken = parseOffer(ocrFixture("pixel-0").map { if (it.text == "5,00 (9)") it.copy(text = "5,00 (9") else it })
        val first = s.onRead(broken, t0).first
        assertIs<OverlayCommand.ShowVerdict>(first)
        val (second, next) = s.onRead(read("pixel-0"), t0 + 1_000)
        assertIs<OverlayCommand.ShowVerdict>(second)
        assertEquals(9, second.offer.ratingCount)
        assertNull(second.reoffer)
        assertEquals(Next.READ_AGAIN_IN_1S, next)
    }

    @Test fun failedFirstReadRetriesTwice() {
        val s = session()
        assertEquals(Next.READ_NOW, s.onScreen(ScreenState.OFFER_HIDDEN, t0))
        assertEquals(null to Next.READ_AGAIN_IN_1S, s.onRead(miss, t0 + 300))
        assertEquals(null to Next.READ_AGAIN_IN_1S, s.onRead(miss, t0 + 1_300))
        assertEquals(null to Next.NONE, s.onRead(miss, t0 + 2_300))
    }
}
