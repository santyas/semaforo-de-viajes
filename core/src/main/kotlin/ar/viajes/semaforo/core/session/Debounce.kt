package ar.viajes.semaforo.core.session

/** Espera a que la app de viajes deje de mandar eventos, pero nunca más de [maxWaitMs] desde el primero de la ráfaga. */
class Debounce(private val delayMs: Long, private val maxWaitMs: Long) {
    private var burstStart: Long? = null

    /** Cuánto esperar desde [now] antes de mirar la pantalla. */
    fun delayFor(now: Long): Long {
        val start = burstStart ?: now.also { burstStart = it }
        return minOf(delayMs, start + maxWaitMs - now).coerceAtLeast(0)
    }

    fun fired() {
        burstStart = null
    }
}
