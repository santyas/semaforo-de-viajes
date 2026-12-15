package ar.viajes.semaforo.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ar.viajes.semaforo.core.rules.NamedZone
import ar.viajes.semaforo.core.rules.RuleConfig
import ar.viajes.semaforo.core.rules.Schedule
import ar.viajes.semaforo.core.rules.ZoneCategory
import ar.viajes.semaforo.core.rules.formatClock
import ar.viajes.semaforo.core.zones.suggestPlaces
import ar.viajes.semaforo.settings.SettingsRepository
import kotlinx.coroutines.launch

private val CATEGORY_LABEL = mapOf(
    ZoneCategory.PREFERRED to "Preferida",
    ZoneCategory.NEUTRAL to "Neutral",
    ZoneCategory.AVOID to "Evitar",
)

@Composable
fun ZonesScreen(repo: SettingsRepository, config: RuleConfig?) {
    val scope = rememberCoroutineScope()
    if (config == null) {
        Column(Modifier.padding(16.dp)) {
            Text("Zonas", fontSize = 28.sp)
            Text("Primero cargá tus mínimos en Reglas.", color = Brand.Muted)
        }
        return
    }
    fun save(c: RuleConfig) = scope.launch { repo.save(c) }

    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ZoneCategory.AVOID) }
    var from by remember { mutableStateOf<Int?>(null) }
    var to by remember { mutableStateOf<Int?>(null) }
    val schedule = if (from != null && to != null) Schedule(from!!, to!!) else null
    val scheduleValid = (from == null) == (to == null)

    Column(
        Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Zonas", fontSize = 28.sp)

        BentoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Solo trabajo en mis zonas preferidas", modifier = Modifier.weight(1f))
                Switch(
                    checked = config.originMustBePreferred,
                    onCheckedChange = { save(config.copy(originMustBePreferred = it)) },
                )
            }
            Text("Si está activo, un origen fuera de tus zonas preferidas da rojo.", color = Brand.Muted, fontSize = 13.sp)
        }

        BentoCard {
            Chip("Agregar zona")
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Barrio, localidad o partido") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            suggestPlaces(query).take(5).forEach { s ->
                Text(s, modifier = Modifier.fillMaxWidth().clickable { query = s }.padding(vertical = 6.dp), color = Brand.Lavender)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ZoneCategory.entries.forEach { c ->
                    FilterChip(selected = category == c, onClick = { category = c }, label = { Text(CATEGORY_LABEL.getValue(c)) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ClockField("Desde (opcional)", from, Modifier.weight(1f), clearable = true) { from = it }
                ClockField("Hasta (opcional)", to, Modifier.weight(1f), clearable = true) { to = it }
            }
            if (!scheduleValid) Text("Elegí desde y hasta, o ninguno.", color = Brand.Peach, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Button(
                enabled = query.isNotBlank() && scheduleValid,
                onClick = {
                    save(config.copy(zones = config.zones + NamedZone(query.trim(), category, schedule)))
                    query = ""; from = null; to = null
                },
            ) { Text("Agregar") }
        }

        config.zones.forEachIndexed { i, z ->
            BentoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(z.name, fontSize = 18.sp)
                        val horario = z.schedule?.let { "de ${formatClock(it.fromMinute)} a ${formatClock(it.toMinute)}" } ?: "todo el día"
                        Text(horario, color = Brand.Muted, fontSize = 13.sp)
                    }
                    Chip(CATEGORY_LABEL.getValue(z.category), if (z.category == ZoneCategory.AVOID) Brand.Peach else Brand.Lavender)
                    TextButton(onClick = { save(config.copy(zones = config.zones.filterIndexed { j, _ -> j != i })) }) {
                        Text("Quitar")
                    }
                }
            }
        }
    }
}
