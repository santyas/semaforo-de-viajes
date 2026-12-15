package ar.viajes.semaforo.core.testing

import ar.viajes.semaforo.core.session.WindowSnapshot
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.File

fun fixtureFile(relative: String): File = File(System.getProperty("fixtures.dir"), relative)

/** Convierte un volcado de la sonda (spike-lector) en instantáneas de ventanas. */
fun snapshotsFromProbeJson(file: File): List<WindowSnapshot> {
    val root = Json.parseToJsonElement(file.readText()).jsonObject
    return root["windows"]!!.jsonArray.map { w ->
        val win = w.jsonObject
        var nodes = 0
        val ids = mutableSetOf<String>()
        val texts = mutableListOf<String>()
        fun walk(n: JsonObject) {
            nodes++
            n.str("id")?.let(ids::add)
            n.str("text")?.let(texts::add)
            n.str("desc")?.let(texts::add)
            (n["kids"] as? JsonArray)?.forEach { walk(it.jsonObject) }
        }
        (win["tree"] as? JsonObject)?.let(::walk)
        WindowSnapshot(win.str("package"), nodes, texts.size, ids, texts)
    }
}

private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
