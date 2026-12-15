package ar.viajes.semaforo.core.parse

import ar.viajes.semaforo.core.model.Jurisdiction
import ar.viajes.semaforo.core.model.Place
import java.text.Normalizer

private val CABA_DASH = Regex("""CABA\s*-\s*(.+)$""")
private val CABA_UNDERSCORE = Regex("""BA_CABA_([^,]+)""")
private val MARKS = Regex("""\p{M}+""")
private val SPACES = Regex("""\s+""")

fun parsePlace(raw: String): Place {
    val text = raw.trim()
    CABA_DASH.find(text)?.let {
        return Place(raw, Jurisdiction.CABA, it.groupValues[1].trim(), null, null)
    }
    CABA_UNDERSCORE.find(text)?.let {
        return Place(raw, Jurisdiction.CABA, it.groupValues[1].replace('_', ' ').trim(), null, null)
    }
    val parts = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.size < 2) return Place(raw, Jurisdiction.UNKNOWN, null, null, null)
    return Place(raw, Jurisdiction.GBA, null, parts[parts.size - 2], parts.last())
}

/** Minúsculas, sin tildes ni diéresis, "_" como espacio, espacios colapsados. */
fun normalizeName(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(MARKS, "")
        .replace('_', ' ')
        .lowercase()
        .replace(SPACES, " ")
        .trim()
