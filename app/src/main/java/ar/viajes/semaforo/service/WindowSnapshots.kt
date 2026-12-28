package ar.viajes.semaforo.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import ar.viajes.semaforo.core.session.ScreenNode
import ar.viajes.semaforo.core.session.WindowSnapshot
import ar.viajes.semaforo.core.session.snapshotOf

/** Lo que el lector de accesibilidad ve de las ventanas de la app de viajes. Las demás no se recorren. */
fun AccessibilityService.snapshotTargetWindows(): List<WindowSnapshot> =
    runCatching { windows }.getOrDefault(emptyList()).mapNotNull { w ->
        w.root?.takeIf { it.isTarget() }?.let { snapshotOf(TARGET_APP.packageName, AndroidNode(it)) }
    }

/** Id de la ventana de la app de viajes, para capturar solo esa ventana (sin nuestro globito). */
fun AccessibilityService.targetWindowId(): Int? =
    runCatching { windows }.getOrDefault(emptyList()).firstOrNull { it.root?.isTarget() == true }?.id

private fun AccessibilityNodeInfo.isTarget() = packageName?.toString() == TARGET_APP.packageName

private class AndroidNode(private val info: AccessibilityNodeInfo) : ScreenNode {
    override val viewId: String? get() = info.viewIdResourceName
    override val texts: List<String>
        get() = listOfNotNull(info.text, info.contentDescription).map { it.toString() }.filter { it.isNotBlank() }
    override val children: Sequence<ScreenNode>
        get() = (0 until info.childCount).asSequence().mapNotNull { info.getChild(it) }.map { AndroidNode(it) }
}
