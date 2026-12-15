package ar.viajes.semaforo.core.testing

import ar.viajes.semaforo.core.model.Offer
import ar.viajes.semaforo.core.model.OcrLine
import ar.viajes.semaforo.core.parse.ParseResult
import ar.viajes.semaforo.core.parse.parseOffer

fun List<String>.toOcrLines(): List<OcrLine> = mapIndexed { i, t -> OcrLine(t, top = i * 10, left = 0) }

fun ocrFixture(name: String): List<OcrLine> {
    val stream = checkNotNull(object {}.javaClass.getResourceAsStream("/ocr/$name.txt")) { "missing fixture $name" }
    return stream.bufferedReader().readLines().filter { it.isNotBlank() }.toOcrLines()
}

fun offerFixture(name: String): Offer = (parseOffer(ocrFixture(name)) as ParseResult.Ok).offer

/** Salida real de ML Kit: cada renglón es "top left texto". */
fun realOcrFixture(name: String): List<OcrLine> {
    val stream = checkNotNull(object {}.javaClass.getResourceAsStream("/ocr-real/$name.txt")) { "missing fixture $name" }
    return stream.bufferedReader().readLines().filter { it.isNotBlank() }.map {
        val (top, left, text) = it.split(" ", limit = 3)
        OcrLine(text, top.toInt(), left.toInt())
    }
}
