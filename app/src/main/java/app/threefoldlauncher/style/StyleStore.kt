package app.threefoldlauncher.style

import android.content.Context
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import app.threefoldlauncher.data.resilient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal val Context.styleDataStore by preferencesDataStore(
    name = "style",
    // A corrupt file just resets the style; a launcher must still start.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class StyleStore(context: Context) {

    private val dataStore = context.applicationContext.styleDataStore

    val settings: Flow<StyleSettings> = dataStore.data
        .resilient()
        .map { prefs ->
            val look = enumOrDefault(prefs[LOOK], LookStyle.Industrial)
            StyleSettings(
                clock = enumOrDefault(prefs[CLOCK], ClockStyle.Industrial),
                look = look,
                // Until a mode is picked, it follows the look.
                icons = enumOrDefault(prefs[ICONS], IconStyle.defaultFor(look)),
                iconsPicked = IconStyle.entries.any { it.name == prefs[ICONS] },
            )
        }

    /** Whether the clock header should show the weather; null until the switch is used. */
    val weather: Flow<Boolean?> = dataStore.data
        .resilient()
        .map { prefs -> prefs[WEATHER] }

    suspend fun setClock(style: ClockStyle) = save { it[CLOCK] = style.name }

    suspend fun setLook(style: LookStyle) = save { it[LOOK] = style.name }

    suspend fun setIcons(style: IconStyle) = save { it[ICONS] = style.name }

    suspend fun setWeather(on: Boolean) = save { it[WEATHER] = on }

    /** A failed write (e.g. disk full) is logged and dropped rather than crashing the home screen. */
    private suspend fun save(change: (MutablePreferences) -> Unit) {
        try {
            dataStore.edit(change)
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save style", e)
        }
    }

    private companion object {
        const val TAG = "StyleStore"
        val CLOCK = stringPreferencesKey("clock")
        val LOOK = stringPreferencesKey("look")
        val ICONS = stringPreferencesKey("icons")
        val WEATHER = booleanPreferencesKey("weather")
    }
}
