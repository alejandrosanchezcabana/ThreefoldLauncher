package app.threefoldlauncher.home

import android.content.Context
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.threefoldlauncher.data.resilient
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.firstRunDataStore by preferencesDataStore(
    name = "first_run",
    // A corrupt file just starts the checklist over, or skips it when there are favorites.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Which first-run steps are done, and whether the first wallpaper is still to be offered. About this install, so not part of the settings backup. */
class FirstRunStore(context: Context) {

    private val dataStore = context.applicationContext.firstRunDataStore

    /** Null until the first [sync]. */
    val done: Flow<Set<FirstRunStep>?> = dataStore.data
        .resilient()
        .map { prefs -> prefs[DONE]?.let(FirstRun::parse) }

    /**
     * Whether a new install still has its first wallpaper to offer (#293): from a first [sync] that finds a first
     * run until [takeWallpaperOffer]. Never on an update, where the steps are already known or favorites exist.
     */
    val wallpaperOfferDue: Flow<Boolean> = dataStore.data
        .resilient()
        .map { it[WALLPAPER_OFFER_DUE] == true }
        .distinctUntilChanged()

    /** Uses up the wallpaper offer. Returns whether it was due; false too when that couldn't be saved, so it can't repeat. */
    suspend fun takeWallpaperOffer(): Boolean = try {
        var due = false
        dataStore.edit { prefs ->
            due = prefs[WALLPAPER_OFFER_DUE] == true
            prefs.remove(WALLPAPER_OFFER_DUE)
        }
        due
    } catch (e: IOException) {
        Log.w(TAG, "Couldn't save the wallpaper offer", e)
        false
    }

    suspend fun sync(hasFavorites: Boolean) = update { FirstRun.sync(it, hasFavorites) }

    /** Ignored before the first [sync], which decides whether this is a first run at all. */
    suspend fun complete(step: FirstRunStep) = update { it?.plus(step) }

    /** A failed write (e.g. disk full) is logged and dropped rather than crashing the home screen. */
    private suspend fun update(change: (Set<FirstRunStep>?) -> Set<FirstRunStep>?) {
        try {
            dataStore.edit { prefs ->
                val before = prefs[DONE]?.let(FirstRun::parse)
                val done = change(before) ?: return@edit
                if (FirstRun.starts(before, done)) prefs[WALLPAPER_OFFER_DUE] = true
                prefs[DONE] = done.mapTo(HashSet()) { it.name }
            }
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save the first-run steps", e)
        }
    }

    private companion object {
        const val TAG = "FirstRunStore"
        val DONE = stringSetPreferencesKey("done")
        val WALLPAPER_OFFER_DUE = booleanPreferencesKey("wallpaper_offer_due")
    }
}
