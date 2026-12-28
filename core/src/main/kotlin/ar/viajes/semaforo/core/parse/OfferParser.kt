package ar.viajes.semaforo.core.parse

import ar.viajes.semaforo.core.model.Dispatch
import ar.viajes.semaforo.core.model.Field
import ar.viajes.semaforo.core.model.Leg
import ar.viajes.semaforo.core.model.OcrLine
import ar.viajes.semaforo.core.model.Offer
import ar.viajes.semaforo.core.model.Product
import ar.viajes.semaforo.core.model.TargetApp

sealed interface ParseResult {
    data class Ok(val offer: Offer, val unreadable: Set<Field>) : ParseResult
    data class NotAnOffer(val reason: String) : ParseResult
}

private val PRICE_LINE = Regex("""^((\d{1,3}(\.\d{3})*|\d{4,7})\s*ARS|ARS\s?\d[\d,]*)$""")
private val BUTTONS = setOf("aceptar", "me interesa")

/** Las líneas de una dirección quedan alineadas con su encabezado; lo que no, es texto del mapa. */
private const val ALIGN_TOLERANCE_PX = 60

/** "1 destino", "2 destinos", "ldestino": paradas intermedias, no son parte de una dirección. */
private val STOPS = Regex("""^([0-9lI]+)\s*(destinos?|paradas?)$""", RegexOption.IGNORE_CASE)
private const val ICON_SHIFT_PX = 200

/** Más rápido que esto, el tiempo o la distancia se leyeron mal (p. ej. se perdió la hora). */
private const val MAX_PLAUSIBLE_KMH = 120.0

/** Lee una tarjeta de oferta de [target] a partir de las líneas OCR de la pantalla. */
fun parseOffer(lines: List<OcrLine>, target: TargetApp): ParseResult {
    val productPattern = target.productPattern
    val sorted = lines.map { it.copy(text = fixNumberTokens(it.text.trim())) }.filter { it.text.isNotEmpty() }
        .sortedWith(compareBy({ it.top }, { it.left }))
    val texts = sorted.map { it.text }

    fun isButton(i: Int) = texts[i].lowercase() in BUTTONS
    if (texts.indices.none(::isButton)) return ParseResult.NotAnOffer("sin botón Aceptar/Me interesa")
    // La lista del radar muestra varias tarjetas. Se lee una sola: el primer botón con un precio arriba y el precio
    // más cercano a ese botón. Así los datos de una tarjeta nunca completan los de otra.
    val firstPrice = texts.indexOfFirst { PRICE_LINE.matches(it) }
    val button = texts.indices.firstOrNull { firstPrice in 0 until it && isButton(it) }
        ?: return ParseResult.NotAnOffer("sin línea de precio")
    val price = (button downTo 0).first { PRICE_LINE.matches(texts[it]) }
    val product = (price - 1 downTo 0).takeWhile { !isButton(it) && !PRICE_LINE.matches(texts[it]) }
        .firstOrNull { productPattern.containsMatchIn(texts[it]) }
    val card = texts.subList(product ?: price, button + 1)
    val afterPrice = texts.subList(price + 1, button)

    val unreadable = mutableSetOf<Field>()
    val label = product?.let { productPattern.find(texts[it])!!.value.replaceFirstChar(Char::uppercase) }.orEmpty()

    val perKmLine = afterPrice.firstOrNull { "/km" in it }
    val arsPerKm = perKmLine?.let { parseArs(it.substringAfterLast('•')) }
    if (arsPerKm == null) unreadable += Field.ARS_PER_KM

    val ratingRead = afterPrice.firstNotNullOfOrNull { parseRating(it) }
    if (ratingRead == null) unreadable += Field.RATING

    val legs = readLegs(sorted.subList(price + 1, button))
    fun Leg.plausible() = minutes > 0 && km / (minutes / 60.0) <= MAX_PLAUSIBLE_KMH
    if (legs.getOrNull(0)?.plausible() != true) unreadable += Field.PICKUP
    if (legs.getOrNull(1)?.plausible() != true) unreadable += Field.TRIP

    val offer = Offer(
        product = when {
            label.replace(" ", "").equals("${target.brand}X", ignoreCase = true) -> Product.STANDARD
            "priority" in label.lowercase() -> Product.PRIORITY
            else -> Product.OTHER
        },
        productLabel = label,
        dispatch = if (texts[button].lowercase() == "me interesa") Dispatch.SHARED else Dispatch.EXCLUSIVE,
        priceArs = parseArs(texts[price]) ?: return ParseResult.NotAnOffer("precio ilegible"),
        arsPerKmShown = arsPerKm,
        includedBonusArs = afterPrice.firstOrNull { "incluido" in it.lowercase() }?.let { parseArs(it) },
        rating = ratingRead?.rating,
        ratingCount = ratingRead?.count,
        verified = card.any { it.contains("Verificado", ignoreCase = true) },
        longTripChip = card.any { it.contains("Viaje largo", ignoreCase = true) },
        extraStops = afterPrice.firstNotNullOfOrNull { STOPS.matchEntire(it)?.groupValues?.get(1) }
            ?.let { fixNumberTokens(it).replace('l', '1').replace('I', '1').toIntOrNull() } ?: 0,
        pickup = legs.getOrNull(0),
        trip = legs.getOrNull(1)
    )
    return ParseResult.Ok(offer, unreadable)
}

/**
 * Encabezados "N min (X km)" seguidos de la dirección, que puede ocupar varias líneas.
 * Un encabezado con forma de tramo pero números ilegibles ocupa su lugar como nulo,
 * así el viaje nunca se corre al lugar de la recogida.
 */
private fun readLegs(lines: List<OcrLine>): List<Leg?> {
    fun isHeader(t: String) = parseLegHeader(t) != null || looksLikeLegHeader(t)
    val headers = lines.indices.filter { isHeader(lines[it].text) }
    return headers.map { h ->
        val header = parseLegHeader(lines[h].text) ?: return@map null
        val address = lines.drop(h + 1)
            .takeWhile { !isHeader(it.text) && !isChip(it.text) }
            // Un ícono pegado delante del encabezado lo corre a la izquierda, nunca a la derecha.
            .filter { it.left - lines[h].left in -ALIGN_TOLERANCE_PX..ICON_SHIFT_PX }
            .joinToString(" ") { it.text }
        Leg(header.minutes, header.km, parsePlace(address))
    }
}

private fun isChip(line: String): Boolean {
    val l = line.lowercase()
    return "viaje largo" in l || "incluido" in l || l == "verificado" || STOPS.matches(line)
}
