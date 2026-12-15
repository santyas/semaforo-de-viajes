package ar.viajes.semaforo.core.parse

import ar.viajes.semaforo.core.model.Field
import ar.viajes.semaforo.core.model.OcrLine
import ar.viajes.semaforo.core.model.names
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Todas las lecturas reales de ML Kit de las pruebas en el Pixel 7a (14/12), varias por oferta.
 * Cada lectura tiene que dar el valor verdadero de la tarjeta (verificado con las capturas) o
 * marcar el campo como ilegible: nunca un valor equivocado en silencio.
 */
class LiveCorpusTest {
    private data class Truth(
        val perKm: Long, val rating: Double, val count: Int,
        val pickup: Triple<Int, Double, String>, val trip: Triple<Int, Double, String>, val stops: Int = 0,
    )

    private val truth = mapOf(
        "10847" to Truth(1276, 4.97, 91, Triple(6, 1.4, "Saavedra"), Triple(23, 7.1, "San Isidro")),
        "11488" to Truth(1222, 4.93, 1378, Triple(3, 0.5, "Núñez"), Triple(35, 8.9, "Recoleta")),
        "12398" to Truth(1252, 4.92, 391, Triple(6, 1.1, "Núñez"), Triple(40, 8.8, "Núñez"), stops = 1),
        "13485" to Truth(848, 4.91, 359, Triple(4, 0.8, "Núñez"), Triple(33, 15.1, "San Isidro")),
        "21151" to Truth(912, 4.92, 396, Triple(6, 1.2, "Núñez"), Triple(62, 22.0, "La Matanza")),
        "29241" to Truth(678, 4.96, 128, Triple(13, 4.1, "Vicente López"), Triple(78, 39.0, "Quilmes")),
        "5175" to Truth(1990, 4.84, 387, Triple(2, 0.5, "Núñez"), Triple(9, 2.1, "Belgrano")),
        "5813" to Truth(953, 4.90, 572, Triple(5, 1.1, "Núñez"), Triple(16, 5.0, "Vicente López")),
        "7098" to Truth(1314, 4.92, 391, Triple(6, 1.1, "Núñez"), Triple(20, 4.3, "Villa Urquiza")),
        "7798" to Truth(857, 4.99, 280, Triple(7, 1.7, "Coghlan"), Triple(24, 7.4, "Vicente López")),
        "8406" to Truth(858, 4.98, 279, Triple(6, 1.4, "Coghlan"), Triple(25, 8.4, "San Martín")),
    )

    private fun read(f: File) = f.readLines().filter { it.isNotBlank() }.map {
        val (top, left, text) = it.split(" ", limit = 3)
        OcrLine(text, top.toInt(), left.toInt())
    }

    @Test fun everyLiveReadIsRightOrFlagged() {
        val files = File(javaClass.getResource("/ocr-corpus")!!.toURI()).listFiles()!!.sortedBy { it.name }
        val errors = mutableListOf<String>()
        var flagged = 0
        for (f in files) {
            val price = f.name.substringBefore('-')
            val t = truth.getValue(price)
            val r = parseOffer(read(f))
            if (r !is ParseResult.Ok) { errors += "${f.name}: ${(r as ParseResult.NotAnOffer).reason}"; continue }
            val o = r.offer
            val bad = mutableListOf<String>()
            fun check(field: Field, ok: Boolean, what: String) { if (!ok && field !in r.unreadable) bad += what }
            if (o.priceArs != price.toLong()) bad += "precio ${o.priceArs}"
            check(Field.ARS_PER_KM, o.arsPerKmShown == t.perKm, "$/km ${o.arsPerKmShown}")
            check(Field.RATING, o.rating == t.rating && o.ratingCount == t.count, "puntaje ${o.rating} (${o.ratingCount})")
            fun leg(field: Field, l: ar.viajes.semaforo.core.model.Leg?, e: Triple<Int, Double, String>) = check(
                field,
                l != null && l.minutes == e.first && l.km == e.second &&
                    l.place.names().any { normalizeName(it) == normalizeName(e.third) || (e.third == "San Martín" && normalizeName(it) == "san martin") },
                "${field.name.lowercase()} ${l?.minutes}/${l?.km}/${l?.place?.raw}",
            )
            leg(Field.PICKUP, o.pickup, t.pickup)
            leg(Field.TRIP, o.trip, t.trip)
            if (o.extraStops != t.stops) bad += "paradas ${o.extraStops}"
            if (bad.isNotEmpty()) errors += "${f.name}: $bad"
            if (r.unreadable.isNotEmpty()) flagged++
        }
        if (errors.isNotEmpty()) fail("Lecturas equivocadas:\n" + errors.joinToString("\n"))
        assertTrue(flagged * 10 <= files.size, "demasiadas lecturas dudosas: $flagged de ${files.size}")
    }
}
