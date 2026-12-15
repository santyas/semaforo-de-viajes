package ar.viajes.semaforo.core.parse

import ar.viajes.semaforo.core.model.OcrLine
import ar.viajes.semaforo.core.testing.TEST_TARGET

/** Los tests leen los fixtures con la app ficticia [TEST_TARGET]. */
fun parseOffer(lines: List<OcrLine>): ParseResult = parseOffer(lines, TEST_TARGET)
