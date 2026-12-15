package ar.viajes.semaforo.core.parse

data class RatingRead(val rating: Double, val count: Int)

data class LegHeader(val minutes: Int, val km: Double)

private val ARS_AFTER = Regex("""ARS\s*([\d.,]*\d)""")
private val ARS_BEFORE = Regex("""(\d[\d.,]*)\s*ARS""")
/** La coma a veces se pierde: "492 (391)" es 4,92. */
private val RATING = Regex("""(?<!\d)([1-5])[.,]?(\d{2})\s*\((\d+)\)""")
private val LEG = Regex("""(?:(\d+)\s*h\s*)?(\d+)\s*min\s*\((\d+(?:[.,]\d+)?)\s*km\)""")

/** Monto en pesos enteros (decimales truncados) en formatos "15.227 ARS", "ARS3,949", "+2.115,00 ARS". */
fun parseArs(text: String): Long? {
    val raw = (ARS_BEFORE.find(text) ?: ARS_AFTER.find(text))?.groupValues?.get(1) ?: return null
    return wholeNumber(raw)
}

/** "★ 5,00 (9)", "* 4,95 (180)", "5.00 (26)". Nulo si el formato está roto. */
fun parseRating(text: String): RatingRead? {
    val m = RATING.find(text) ?: return null
    val (unit, cents, count) = m.destructured
    return RatingRead("$unit.$cents".toDouble(), count.toInt())
}

/** "2 min (0.3 km)", "1 h 5 min (60.2 km)"; tolera un ícono pegado delante ("h 14 min (2.5 km)"). */
fun parseLegHeader(text: String): LegHeader? {
    val m = LEG.find(fixDigits(text)) ?: return null
    val (hours, minutes, km) = m.destructured
    val total = (hours.toIntOrNull() ?: 0) * 60 + minutes.toInt()
    // La app muestra un solo decimal ("1.1 km"): un segundo decimal es una letra mal leída ("1.1l").
    val (whole, decimals) = (km.replace(',', '.') + ".").split('.')
    return LegHeader(total, "$whole.${decimals.take(1).ifEmpty { "0" }}".toDouble())
}

/** OCR confunde "1" con l/I/| y "0" con O delante de "h" o "min": "lh l8 min" → "1h 18 min". */
private val DIGIT_LIKE = Regex("""(?<![A-Za-gi-zÀ-ÿ])[lI|0-9O]+(?=\s*(?:h(?=[\s0-9lI|])|min\b))""")

/** Números con letras confundidas: "1l.488", "l.222" (al menos un dígito, sin letras alrededor). */
private val NUMBER_TOKEN = Regex("""(?<![A-Za-zÀ-ÿ])[0-9lI|O][0-9lI|O.,]*(?![A-Za-zÀ-ÿ])""")

fun fixNumberTokens(text: String): String =
    NUMBER_TOKEN.replace(text) { m -> if (m.value.any(Char::isDigit)) m.value.asDigits() else m.value }

/** Lo mismo dentro de "(1.l km)". */
private val KM_PAREN = Regex("""\(([^)]*?)(\s*km\))""")
private val DOUBLE_SEPARATOR = Regex("""[.,]{2,}""")

private fun String.asDigits() = replace('l', '1').replace('I', '1').replace('|', '1').replace('O', '0')

private fun fixDigits(text: String): String {
    val hours = DIGIT_LIKE.replace(text) { m ->
        if (m.value.any(Char::isDigit) || m.value.length <= 2) m.value.asDigits() else m.value
    }
    // "0.,4" → "0.4": el OCR a veces lee el punto decimal como punto y coma juntos.
    return KM_PAREN.replace(hours) { m -> "(" + m.groupValues[1].asDigits().replace(DOUBLE_SEPARATOR, ".") + m.groupValues[2] }
}

/** Renglón con forma de encabezado de tramo aunque los números no se lean ("5 min (?.? km)"). */
private val LEG_SHAPE = Regex("""min\s*\(.*km\)""")

fun looksLikeLegHeader(text: String): Boolean = LEG_SHAPE.containsMatchIn(text)

/** Interpreta separadores de miles y decimales y devuelve la parte entera. */
internal fun wholeNumber(raw: String): Long? {
    val s = raw.trim().trimEnd('.', ',')
    val lastDot = s.lastIndexOf('.')
    val lastComma = s.lastIndexOf(',')
    val integerPart = when {
        lastDot >= 0 && lastComma >= 0 -> {
            val decimalSep = if (lastDot > lastComma) '.' else ','
            s.substringBeforeLast(decimalSep).filter { it.isDigit() }
        }
        lastDot >= 0 || lastComma >= 0 -> {
            val sep = if (lastDot >= 0) '.' else ','
            val groups = s.split(sep)
            if (groups.drop(1).all { it.length == 3 }) groups.joinToString("") else groups.first()
        }
        else -> s
    }
    return integerPart.toLongOrNull()
}
