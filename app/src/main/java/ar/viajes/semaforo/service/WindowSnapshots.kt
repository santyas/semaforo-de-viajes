package ar.viajes.semaforo.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import ar.viajes.semaforo.core.session.WindowSnapshot

private const val MAX_NODES = 3000

/** Lo que el lector de accesibilidad ve de cada ventana en pantalla. */
fun AccessibilityService.snapshotWindows(): List<WindowSnapshot> =
    runCatching { windows }.getOrDefault(emptyList()).mapNotNull { w ->
        val root = w.root ?: return@mapNotNull null
        var nodes = 0
        val ids = mutableSetOf<String>()
        val texts = mutableListOf<String>()
        fun walk(n: AccessibilityNodeInfo) {
            if (nodes >= MAX_NODES) return
            nodes++
            n.viewIdResourceName?.let(ids::add)
            n.text?.toString()?.takeIf { it.isNotBlank() }?.let(texts::add)
            n.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let(texts::add)
            for (i in 0 until n.childCount) n.getChild(i)?.let(::walk)
        }
        walk(root)
        WindowSnapshot(root.packageName?.toString(), nodes, texts.size, ids, texts)
    }

/** Id de la ventana de la app de viajes, para capturar solo esa ventana (sin nuestro globito). */
fun AccessibilityService.targetWindowId(): Int? =
    runCatching { windows }.getOrDefault(emptyList())
        .firstOrNull { it.root?.packageName?.toString() == TARGET_APP.packageName }?.id
