package ar.viajes.semaforo.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ar.viajes.semaforo.core.rules.RuleConfig
import ar.viajes.semaforo.core.rules.ruleConfigFromJson
import ar.viajes.semaforo.core.rules.toJson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore(name = "semaforo")

/** Configuración de reglas y zonas, y estado de pausa, compartidos entre la app y el servicio. */
class SettingsRepository(context: Context) {
    private val store = context.applicationContext.store

    /** Nulo hasta que el usuario carga sus mínimos por primera vez. */
    val config: Flow<RuleConfig?> = store.data.map { prefs ->
        prefs[CONFIG]?.let { runCatching { ruleConfigFromJson(it) }.getOrNull() }
    }

    val paused: Flow<Boolean> = store.data.map { it[PAUSED] ?: false }

    /** Globito cerrado (arrastrado a la ✕): oculto y pausado hasta que se reanude desde la app. */
    val closed: Flow<Boolean> = store.data.map { it[CLOSED] ?: false }

    suspend fun save(config: RuleConfig) {
        store.edit { it[CONFIG] = config.toJson() }
    }

    /** Reanudar siempre vuelve a mostrar el globito. */
    suspend fun setPaused(paused: Boolean) {
        store.edit {
            it[PAUSED] = paused
            if (!paused) it[CLOSED] = false
        }
    }

    suspend fun close() {
        store.edit {
            it[PAUSED] = true
            it[CLOSED] = true
        }
    }

    private companion object {
        val CONFIG = stringPreferencesKey("rule_config")
        val PAUSED = booleanPreferencesKey("paused")
        val CLOSED = booleanPreferencesKey("bubble_closed")
    }
}
