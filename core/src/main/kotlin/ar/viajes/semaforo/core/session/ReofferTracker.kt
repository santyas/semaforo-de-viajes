package ar.viajes.semaforo.core.session

import ar.viajes.semaforo.core.model.Offer

data class Reoffer(val previousPriceArs: Long, val deltaArs: Long, val minutesAgo: Int)

/** Reconoce cuando la app vuelve a ofrecer el mismo viaje (mismas direcciones) dentro de una ventana. */
class ReofferTracker(private val windowMinutes: Int = 30) {
    private data class Seen(val priceArs: Long, val atMillis: Long)

    private val seen = mutableMapOf<String, Seen>()

    fun register(offer: Offer, atMillis: Long): Reoffer? {
        val windowMillis = windowMinutes * 60_000L
        seen.entries.removeAll { atMillis - it.value.atMillis > windowMillis }

        val prev = seen[offer.key]
        if (prev != null && prev.priceArs == offer.priceArs && atMillis - prev.atMillis <= SAME_SHOWING_MILLIS) return null

        seen[offer.key] = Seen(offer.priceArs, atMillis)
        return prev?.let {
            Reoffer(it.priceArs, offer.priceArs - it.priceArs, ((atMillis - it.atMillis) / 60_000L).toInt())
        }
    }

    private companion object {
        const val SAME_SHOWING_MILLIS = 60_000L
    }
}
