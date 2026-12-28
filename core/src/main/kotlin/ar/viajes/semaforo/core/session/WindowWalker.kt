package ar.viajes.semaforo.core.session

/** Un elemento de una ventana, sin depender de Android. Pedir los hijos es lo caro: cada uno es una consulta a la otra app. */
interface ScreenNode {
    val viewId: String?
    val texts: List<String>
    val children: Sequence<ScreenNode>
}

private const val MAX_NODES = 3000

/**
 * Recorre una ventana solo hasta saber si puede ser una oferta: con más de [MAX_TEXTS_WITH_OFFER] textos ya no puede,
 * y seguir costaba cientos de milisegundos en el Pixel. En ese caso la instantánea queda incompleta a propósito.
 */
fun snapshotOf(packageName: String?, root: ScreenNode): WindowSnapshot {
    var nodes = 0
    val ids = mutableSetOf<String>()
    val texts = mutableListOf<String>()

    fun done() = nodes >= MAX_NODES || texts.size > MAX_TEXTS_WITH_OFFER

    fun walk(node: ScreenNode) {
        nodes++
        node.viewId?.let(ids::add)
        texts += node.texts
        if (done()) return
        // Se corta antes de pedir el próximo hijo, no después.
        for (child in node.children) {
            walk(child)
            if (done()) return
        }
    }
    walk(root)
    return WindowSnapshot(packageName, nodes, texts.size, ids, texts)
}
