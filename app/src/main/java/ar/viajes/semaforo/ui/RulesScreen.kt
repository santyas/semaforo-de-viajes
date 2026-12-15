package ar.viajes.semaforo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ar.viajes.semaforo.core.rules.Band
import ar.viajes.semaforo.core.rules.RuleConfig
import ar.viajes.semaforo.core.rules.defaultBands
import ar.viajes.semaforo.core.rules.MARGIN_OPTIONS
import ar.viajes.semaforo.core.rules.PICKUP_KM_OPTIONS
import ar.viajes.semaforo.core.rules.PICKUP_MIN_OPTIONS
import ar.viajes.semaforo.core.rules.RATING_OPTIONS
import ar.viajes.semaforo.core.rules.TRIPS_OPTIONS
import ar.viajes.semaforo.core.rules.TRIP_KM_OPTIONS
import ar.viajes.semaforo.core.rules.formatDecimalEs
import ar.viajes.semaforo.core.rules.formatRating
import ar.viajes.semaforo.core.rules.withCurrent
import ar.viajes.semaforo.settings.SettingsRepository
import kotlinx.coroutines.launch

@Composable
fun RulesScreen(repo: SettingsRepository, config: RuleConfig?) {
    val scope = rememberCoroutineScope()
    if (config == null) {
        FirstSetup { perKm, perHour -> scope.launch { repo.save(RuleConfig(bands = defaultBands(perKm, perHour))) } }
    } else {
        RulesEditor(config) { scope.launch { repo.save(it) } }
    }
}

@Composable
private fun FirstSetup(onSave: (Long, Long) -> Unit) {
    var perKm by remember { mutableStateOf("") }
    var perHour by remember { mutableStateOf("") }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Tus mínimos", fontSize = 28.sp)
        BentoCard {
            Text("¿Cuánto tiene que rendir un viaje como mínimo? Después podés ajustar por franja horaria.", color = Brand.Muted)
            Spacer(Modifier.height(12.dp))
            MoneyField("Mínimo $ por km", perKm) { perKm = it }
            MoneyField("Mínimo $ por hora", perHour) { perHour = it }
            Spacer(Modifier.height(12.dp))
            val km = perKm.toLongOrNull()
            val hour = perHour.toLongOrNull()
            Button(enabled = km != null && hour != null, onClick = { onSave(km!!, hour!!) }) { Text("Guardar") }
        }
    }
}

@Composable
private fun RulesEditor(config: RuleConfig, onSave: (RuleConfig) -> Unit) {
    val bands = remember(config) {
        mutableStateListOf(*config.bands.map { BandForm(it.name, it.startMinute, "${it.minArsPerKm}", "${it.minArsPerHour}") }.toTypedArray())
    }
    var pickupKm by remember(config) { mutableStateOf(config.maxPickupKm) }
    var pickupMin by remember(config) { mutableStateOf(config.maxPickupMinutes) }
    var tripKm by remember(config) { mutableStateOf(config.maxTripKm) }
    var minFare by remember(config) { mutableStateOf(config.minFareArs?.toString().orEmpty()) }
    var trips by remember(config) { mutableStateOf(config.minPassengerTrips) }
    var rating by remember(config) { mutableStateOf(config.minPassengerRating) }
    var margin by remember(config) { mutableStateOf(config.yellowMarginPct) }

    val parsedBands = bands.map { f ->
        val km = f.perKm.toLongOrNull()
        val hour = f.perHour.toLongOrNull()
        if (km != null && hour != null) Band(f.name, f.startMinute, km, hour) else null
    }
    val updated = if (parsedBands.any { it == null }) null else config.copy(
        bands = parsedBands.filterNotNull(),
        maxPickupKm = pickupKm,
        maxPickupMinutes = pickupMin,
        maxTripKm = tripKm,
        minFareArs = minFare.toLongOrNull(),
        minPassengerTrips = trips,
        minPassengerRating = rating,
        yellowMarginPct = margin,
    )

    Column(
        Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Reglas", fontSize = 28.sp)
        bands.forEachIndexed { i, f ->
            BentoCard {
                Chip(f.name)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ClockField("Desde", f.startMinute, Modifier.weight(0.8f)) { m -> m?.let { bands[i] = f.copy(startMinute = it) } }
                    MoneyField("$ / km", f.perKm, Modifier.weight(1f)) { bands[i] = f.copy(perKm = it) }
                    MoneyField("$ / hora", f.perHour, Modifier.weight(1.1f)) { bands[i] = f.copy(perHour = it) }
                }
            }
        }
        BentoCard {
            Chip("Hasta el pasajero")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceField("Máx. km", pickupKm, withCurrent(PICKUP_KM_OPTIONS, pickupKm), { "${formatDecimalEs(it)} km" }, Modifier.weight(1f)) { pickupKm = it }
                ChoiceField("Máx. min", pickupMin, withCurrent(PICKUP_MIN_OPTIONS, pickupMin), { "$it min" }, Modifier.weight(1f)) { pickupMin = it }
            }
        }
        BentoCard {
            Chip("Pasajero", Brand.Peach)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceField("Mín. viajes", trips, withCurrent(TRIPS_OPTIONS, trips), { "$it" }, Modifier.weight(1f)) { trips = it }
                ChoiceField("Mín. puntaje", rating, withCurrent(RATING_OPTIONS, rating), { "★ ${formatRating(it)}" }, Modifier.weight(1f)) { rating = it }
            }
        }
        BentoCard {
            Chip("Opcionales")
            ChoiceField(
                "Viaje largo: más de",
                tripKm,
                listOf<Double?>(null) + withCurrent(TRIP_KM_OPTIONS, tripKm),
                { it?.let { km -> "${formatDecimalEs(km)} km" } ?: "Sin límite" },
            ) { tripKm = it }
            MoneyField("Monto mínimo por viaje (vacío: sin mínimo)", minFare) { minFare = it }
            ChoiceField("Amarillo si supera el mínimo por menos de", margin, withCurrent(MARGIN_OPTIONS, margin), { "$it %" }) { margin = it }
        }
        // `config` es lo guardado (viene de DataStore): sin diferencias no hay nada que guardar.
        val changed = updated != null && updated != config
        Button(enabled = changed, onClick = { updated?.let(onSave) }, modifier = Modifier.fillMaxWidth()) {
            Text(
                when {
                    updated == null -> "Completá los montos de cada franja"
                    !changed -> "Sin cambios"
                    else -> "Guardar"
                }
            )
        }
    }
}

private data class BandForm(val name: String, val startMinute: Int, val perKm: String, val perHour: String)
