package ar.viajes.semaforo.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ar.viajes.semaforo.settings.SettingsRepository

private enum class Tab(val label: String) { HOME("Inicio"), RULES("Reglas"), ZONES("Zonas") }

@Composable
fun AppNav(repo: SettingsRepository, serviceOn: Boolean) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    val config by repo.config.collectAsState(initial = null)
    val paused by repo.paused.collectAsState(initial = false)
    val closed by repo.closed.collectAsState(initial = false)
    Scaffold(
        containerColor = Brand.Background,
        bottomBar = {
            NavigationBar(containerColor = Brand.Card) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(selected = tab == t, onClick = { tab = t }, icon = {}, label = { Text(t.label) })
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                Tab.HOME -> HomeScreen(repo, config, paused, closed, serviceOn)
                Tab.RULES -> RulesScreen(repo, config)
                Tab.ZONES -> ZonesScreen(repo, config)
            }
        }
    }
}
