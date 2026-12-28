package ar.viajes.semaforo.core.session

import ar.viajes.semaforo.core.model.TargetApp
import ar.viajes.semaforo.core.testing.TEST_TARGET
import ar.viajes.semaforo.core.testing.fixtureFile
import ar.viajes.semaforo.core.testing.snapshotsFromProbeJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScreenClassifierTest {
    private fun state(relative: String) = classify(snapshotsFromProbeJson(fixtureFile(relative)))

    @Test fun offersAreHidden() {
        val offers = fixtureFile("ofertas-pixel7a").listFiles { f -> f.name.endsWith(".json") }!!
        assertEquals(7, offers.size)
        offers.forEach { assertEquals(ScreenState.OFFER_HIDDEN, classify(snapshotsFromProbeJson(it)), it.name) }
    }

    @Test fun targetScreensAreReadable() {
        listOf("210304-896-texto", "210414-447-estructura", "210811-648-texto").forEach {
            assertEquals(ScreenState.READABLE, state("pantallas-no-oferta/offer-20261205-$it.json"), it)
        }
    }

    /** Visto en el Pixel el 2026-12-28: el cartel del radar sobre la tarjeta deja sus dos textos a la vista. */
    @Test fun offerUnderTheRadarPillIsHidden() {
        assertEquals(ScreenState.OFFER_HIDDEN, classify(listOf(mapWindow("Radar de viajes", "2"))))
    }

    /** La pantalla de inicio con menos textos vista ese día tenía 13. */
    @Test fun homeScreenWithFewestTextsIsReadable() {
        assertEquals(ScreenState.READABLE, classify(listOf(mapWindow(*Array(13) { "texto $it" }))))
    }

    @Test fun fewTextsWithoutMapIsReadable() {
        val window = mapWindow("Radar de viajes", "2").copy(viewIds = emptySet())
        assertEquals(ScreenState.READABLE, classify(listOf(window)))
    }

    private fun mapWindow(vararg texts: String) = WindowSnapshot(
        packageName = TEST_TARGET.packageName,
        nodeCount = 40,
        textCount = texts.size,
        viewIds = setOf(TEST_TARGET.mapViewId),
        texts = texts.toList()
    )

    @Test fun otherAppsAreNotTarget() {
        listOf("210401-245-estructura", "210541-029-estructura").forEach {
            assertEquals(ScreenState.NOT_TARGET, state("pantallas-no-oferta/offer-20261205-$it.json"), it)
        }
    }

    @Test fun emptyIsNotTarget() = assertTrue(classify(emptyList()) == ScreenState.NOT_TARGET)

    /** Una oferta de la app configurada no cuenta como oferta si se observa otra app. */
    @Test fun onlyTheConfiguredAppCounts() {
        val offer = fixtureFile("ofertas-pixel7a").listFiles { f -> f.name.endsWith(".json") }!!.first()
        val other = TargetApp(packageName = "com.otra.driver", brand = "Otra")
        assertEquals(ScreenState.NOT_TARGET, classify(snapshotsFromProbeJson(offer), other))
    }
}
