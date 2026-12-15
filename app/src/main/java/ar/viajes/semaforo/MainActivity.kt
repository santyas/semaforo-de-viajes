package ar.viajes.semaforo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import ar.viajes.semaforo.settings.SettingsRepository
import ar.viajes.semaforo.ui.AppNav
import ar.viajes.semaforo.ui.SemaforoTheme
import ar.viajes.semaforo.ui.isServiceEnabled

class MainActivity : ComponentActivity() {
    private val serviceOn = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = SettingsRepository(this)
        setContent { SemaforoTheme { AppNav(repo, serviceOn.value) } }
    }

    override fun onResume() {
        super.onResume()
        serviceOn.value = isServiceEnabled(this)
    }
}
