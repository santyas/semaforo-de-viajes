package ar.viajes.semaforo.core.session

import ar.viajes.semaforo.core.model.Field
import ar.viajes.semaforo.core.model.Offer
import ar.viajes.semaforo.core.parse.ParseResult
import ar.viajes.semaforo.core.rules.Verdict

sealed interface OverlayCommand {
    data object Watching : OverlayCommand
    data class ShowVerdict(val offer: Offer, val verdict: Verdict, val reoffer: Reoffer?) : OverlayCommand
}

/** Qué tiene que hacer el servicio después: nada, leer la pantalla ya, o volver a leer en un segundo. */
enum class Next { NONE, READ_NOW, READ_AGAIN_IN_1S }

/** Ciclo de vida de una tarjeta en pantalla: aparece, se re-lee mientras sigue, se cierra tras 2 lecturas sin tarjeta. */
class OfferSession(
    private val evaluate: (Offer, Set<Field>) -> Verdict,
    private val tracker: ReofferTracker,
) {
    /** Al pausar o reanudar se olvida la tarjeta en curso: al volver, la próxima oferta se lee de cero. */
    var paused: Boolean = false
        set(value) {
            field = value
            activeCard = null
            shown = null
            shownUnreadable = emptySet()
            misses = 0
            retries = 0
        }

    private var activeCard: String? = null
    private var shown: OverlayCommand.ShowVerdict? = null
    private var shownUnreadable: Set<Field> = emptySet()
    private var misses = 0
    /** Reintentos que quedan si la primera captura de una oferta no salió (la tarjeta todavía entrando). */
    private var retries = 0

    fun onScreen(state: ScreenState, atMillis: Long): Next {
        if (!needsScreen || state != ScreenState.OFFER_HIDDEN) return Next.NONE
        retries = FIRST_READ_RETRIES
        return Next.READ_NOW
    }

    fun onRead(result: ParseResult, atMillis: Long): Pair<OverlayCommand?, Next> {
        if (paused) return null to Next.NONE
        return when (result) {
            is ParseResult.Ok -> {
                val card = "${result.offer.key}|${result.offer.priceArs}"
                misses = 0
                retries = 0
                val verdict = evaluate(result.offer, result.unreadable)
                val previous = shown
                if (previous != null && (isWorseReadOf(previous, result) || misreadZone(previous, result, verdict))) {
                    // Misma tarjeta (mismo precio y destino) leída peor: se mantiene la lectura completa, sin parpadeo.
                    return null to Next.READ_AGAIN_IN_1S
                }
                if (card == activeCard && previous != null) {
                    // Misma tarjeta: solo se redibuja si esta lectura cambió algo (p. ej. ahora se leyó el puntaje).
                    if (previous.offer == result.offer && previous.verdict == verdict) return null to Next.READ_AGAIN_IN_1S
                    val updated = OverlayCommand.ShowVerdict(result.offer, verdict, previous.reoffer)
                    shown = updated
                    shownUnreadable = result.unreadable
                    updated to Next.READ_AGAIN_IN_1S
                } else {
                    activeCard = card
                    val command = OverlayCommand.ShowVerdict(result.offer, verdict, tracker.register(result.offer, atMillis))
                    shown = command
                    shownUnreadable = result.unreadable
                    command to Next.READ_AGAIN_IN_1S
                }
            }
            is ParseResult.NotAnOffer -> {
                if (activeCard == null) {
                    if (retries == 0) return null to Next.NONE
                    retries--
                    return null to Next.READ_AGAIN_IN_1S
                }
                misses++
                if (misses >= CLOSE_AFTER_MISSES) {
                    activeCard = null
                    shown = null
                    shownUnreadable = emptySet()
                    misses = 0
                    OverlayCommand.Watching to Next.NONE
                } else {
                    null to Next.READ_AGAIN_IN_1S
                }
            }
        }
    }

    /** La tarjeta en pantalla se leyó completa y esta lectura del mismo precio y destino perdió datos. */
    private fun isWorseReadOf(previous: OverlayCommand.ShowVerdict, read: ParseResult.Ok): Boolean {
        val before = previous.offer
        val now = read.offer
        return shownUnreadable.isEmpty() && read.unreadable.isNotEmpty() &&
            before.priceArs == now.priceArs &&
            (now.trip == null || before.key.substringAfter("→") == now.key.substringAfter("→"))
    }

    /** Si [onScreen] puede pedir algo. En pausa o con una tarjeta activa nunca, así que ni vale la pena mirar la pantalla. */
    val needsScreen: Boolean get() = !paused && activeCard == null

    private companion object {
        const val CLOSE_AFTER_MISSES = 2
        const val FIRST_READ_RETRIES = 2
    }
}
