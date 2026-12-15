package ar.viajes.semaforo.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ar.viajes.semaforo.core.rules.formatRating
import ar.viajes.semaforo.core.overlay.formatThousands
import ar.viajes.semaforo.core.rules.RuleConfig
import ar.viajes.semaforo.core.rules.bandAt
import ar.viajes.semaforo.service.SemaforoService
import ar.viajes.semaforo.settings.SettingsRepository
import kotlinx.coroutines.launch
import java.time.LocalTime

@Composable
fun HomeScreen(repo: SettingsRepository, config: RuleConfig?, paused: Boolean, closed: Boolean, serviceOn: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Semáforo de viajes", fontSize = 28.sp)

        BentoCard {
            Chip(if (serviceOn) "Servicio activo" else "Servicio apagado", if (serviceOn) Brand.Lavender else Brand.Peach)
            Spacer(Modifier.height(12.dp))
            if (!serviceOn) {
                Text("Activá \"Semáforo de viajes\" en Accesibilidad para que lea las ofertas.", color = Brand.Muted)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                    Text("Abrir Accesibilidad")
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (paused) "Pausado" else "Mirando ofertas", fontSize = 20.sp, modifier = Modifier.weight(1f))
                    Switch(checked = !paused, onCheckedChange = { on -> scope.launch { repo.setPaused(!on) } })
                }
                Text(
                    if (closed) "Cerraste el globito. Prendé el interruptor para que vuelva."
                    else "Mantené presionado el globito para pausar, o arrastralo a la ✕ para cerrarlo.",
                    color = Brand.Muted,
                    fontSize = 13.sp,
                )
            }
        }

        if (config == null) {
            BentoCard(color = Brand.Petrol) {
                Text("Falta cargar tus mínimos", fontSize = 20.sp)
                Text("Andá a Reglas para empezar.", color = Brand.Muted)
            }
        } else {
            val now = LocalTime.now()
            val band = bandAt(config.bands, now.hour * 60 + now.minute)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BentoCard(Modifier.weight(1f)) {
                    Chip(band.name)
                    Spacer(Modifier.height(8.dp))
                    BigNumber(formatThousands(band.minArsPerKm))
                    Text("mín. por km", color = Brand.Muted)
                }
                BentoCard(Modifier.weight(1f), color = Brand.Petrol) {
                    Chip(band.name, Brand.Peach)
                    Spacer(Modifier.height(8.dp))
                    BigNumber(formatThousands(band.minArsPerHour))
                    Text("mín. por hora", color = Brand.Muted)
                }
            }
            BentoCard {
                Text("Pasajero: mín. ${config.minPassengerTrips} viajes y ★ ${formatRating(config.minPassengerRating)}", fontSize = 16.sp)
                Text("Zonas cargadas: ${config.zones.size}", color = Brand.Muted)
            }
        }
    }
}

fun isServiceEnabled(context: Context): Boolean {
    val me = ComponentName(context, SemaforoService::class.java)
    val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
    // Android puede guardarlo en forma larga o corta ("paquete/.Clase").
    return enabled.split(':').mapNotNull(ComponentName::unflattenFromString).any { it == me }
}
