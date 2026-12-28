package ar.viajes.semaforo.core.session

import ar.viajes.semaforo.core.testing.TEST_TARGET
import ar.viajes.semaforo.core.testing.fixtureFile
import ar.viajes.semaforo.core.testing.probeWindowRoots
import ar.viajes.semaforo.core.testing.snapshotsFromProbeJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WindowWalkerTest {
    private class Node(
        override val viewId: String? = null,
        override val texts: List<String> = emptyList(),
        private val kids: List<Node> = emptyList(),
        private val onVisit: () -> Unit = {}
    ) : ScreenNode {
        override val children: Sequence<ScreenNode> get() = kids.asSequence().onEach { it.onVisit() }
    }

    /** Pantalla con el mapa al final y un texto por elemento. */
    private fun screen(textCount: Int, onVisit: () -> Unit = {}): Node {
        val texts = List(textCount) { Node(texts = listOf("texto $it"), onVisit = onVisit) }
        return Node(kids = texts + Node(viewId = TEST_TARGET.mapViewId, onVisit = onVisit))
    }

    private fun stateOf(root: Node) = classify(listOf(snapshotOf(TEST_TARGET.packageName, root)))

    @Test fun stopsAskingForNodesOnceItCannotBeAnOffer() {
        var visited = 0
        val state = stateOf(screen(textCount = 100, onVisit = { visited++ }))
        assertEquals(ScreenState.READABLE, state)
        assertEquals(5, visited)
    }

    @Test fun walksTheWholeScreenWhileItCanBeAnOffer() {
        assertEquals(ScreenState.OFFER_HIDDEN, stateOf(screen(textCount = 0)))
        assertEquals(ScreenState.OFFER_HIDDEN, stateOf(screen(textCount = 4)))
        assertEquals(ScreenState.READABLE, stateOf(screen(textCount = 5)))
    }

    /** Cortar antes no puede cambiar la respuesta en ninguna pantalla real guardada. */
    @Test fun realScreensClassifyTheSameAsAFullWalk() {
        val files = listOf("ofertas-pixel7a", "pantallas-no-oferta")
            .flatMap { dir -> fixtureFile(dir).listFiles { f -> f.name.endsWith(".json") }!!.toList() }
        assertTrue(files.size >= 12)
        files.forEach { file ->
            val short = probeWindowRoots(file).map { (name, root) -> snapshotOf(name, root) }
            assertEquals(classify(snapshotsFromProbeJson(file)), classify(short), file.name)
        }
    }
}
