package ar.viajes.semaforo.core.rules

private val CLOCK = Regex("""^(\d{1,2}):(\d{2})$""")

/** "22:00" → 1320 (minuto del día); nulo si no es una hora válida. */
fun parseClock(text: String): Int? {
    val (h, m) = CLOCK.matchEntire(text.trim())?.destructured ?: return null
    val hours = h.toInt()
    val minutes = m.toInt()
    if (hours > 23 || minutes > 59) return null
    return hours * 60 + minutes
}

fun formatClock(minuteOfDay: Int): String = "%02d:%02d".format(minuteOfDay / 60, minuteOfDay % 60)

/** "3,5" o "3.5" → 3.5 (el teclado en español pone coma). */
fun parseDecimal(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()
