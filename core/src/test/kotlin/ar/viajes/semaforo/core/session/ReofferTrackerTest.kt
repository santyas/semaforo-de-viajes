package ar.viajes.semaforo.core.session

import ar.viajes.semaforo.core.testing.offerFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReofferTrackerTest {
    private val t0 = 1_000_000L
    private val minute = 60_000L

    @Test fun reofferDetected() {
        val tracker = ReofferTracker()
        assertNull(tracker.register(offerFixture("pixel-0"), t0))
        assertEquals(Reoffer(14980, 247, 4), tracker.register(offerFixture("pixel-5"), t0 + 4 * minute))
    }

    @Test fun sameShowingIsNotReoffer() {
        val tracker = ReofferTracker()
        tracker.register(offerFixture("pixel-0"), t0)
        assertNull(tracker.register(offerFixture("pixel-0"), t0 + 5_000))
    }

    @Test fun expiredWindow() {
        val tracker = ReofferTracker()
        tracker.register(offerFixture("pixel-0"), t0)
        assertNull(tracker.register(offerFixture("pixel-5"), t0 + 31 * minute))
    }

    @Test fun differentTrip() {
        val tracker = ReofferTracker()
        tracker.register(offerFixture("pixel-0"), t0)
        assertNull(tracker.register(offerFixture("pixel-6"), t0 + minute))
    }
}
