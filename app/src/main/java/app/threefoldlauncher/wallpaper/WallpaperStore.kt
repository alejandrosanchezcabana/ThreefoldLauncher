package app.threefoldlauncher.wallpaper

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.threefoldlauncher.data.resilient
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal val Context.wallpaperDataStore by preferencesDataStore(
    name = "wallpaper",
    // A corrupt file just resets the design; the wallpaper must still draw.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/**
 * The still design's own file, kept out of Android's backup: on another phone its wallpaper id could match a
 * picture the launcher never set, and a redraw would replace it.
 */
private object StillDataStore {
    private var instance: DataStore<Preferences>? = null

    @Synchronized
    fun get(context: Context): DataStore<Preferences> = instance ?: PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { File(context.applicationContext.noBackupFilesDir, "still_design.preferences_pb") },
    ).also { instance = it }
}

/**
 * A still [design] the launcher set as the home wallpaper [id], in its [night] or day version, drawn at
 * [width] × [height].
 */
data class StillDesign(val id: Int, val design: DesignWallpaper, val night: Boolean, val width: Int, val height: Int)

/** A still [design] the launcher set as the lock screen's wallpaper [id], in its [night] or day version. */
data class LockStill(val id: Int, val design: DesignWallpaper, val night: Boolean)

/**
 * The design the theme-following live wallpaper shows, which still wallpaper the launcher set and
 * what it knows about it, and the daily design it keeps on the lock screen.
 */
class WallpaperStore(context: Context) {

    private val dataStore = context.applicationContext.wallpaperDataStore
    private val stillDataStore = StillDataStore.get(context)

    val themeDesign: Flow<DesignWallpaper> = dataStore.data
        .resilient()
        .map { prefs -> DesignWallpaper.entries.firstOrNull { it.name == prefs[THEME_DESIGN] } ?: DEFAULT }
        .distinctUntilChanged()

    /**
     * The id (from [android.app.WallpaperManager.getWallpaperId]) of a light design version the launcher set
     * as the home wallpaper, or null. Android's own guess at whether a picture suits dark text can miss
     * a pale design, so the launcher trusts what it drew while that wallpaper is still the one showing.
     */
    val lightStillId: Flow<Int?> = dataStore.data
        .resilient()
        .map { it[LIGHT_STILL_ID] }
        .distinctUntilChanged()

    /**
     * The id of the still home wallpaper the launcher set (a design or a photo) and how light it is down the
     * screen, so each piece of text can pick its ink (#177). Like [lightStillId], it only counts while that
     * id is still the one showing.
     */
    val stillBands: Flow<Pair<Int, WallpaperBands>?> = dataStore.data
        .resilient()
        .map { prefs ->
            val id = prefs[STILL_BANDS_ID] ?: return@map null
            WallpaperBands.decode(prefs[STILL_BANDS])?.let { id to it }
        }
        .distinctUntilChanged { a, b -> a?.first == b?.first }

    suspend fun setStillBands(id: Int, bands: WallpaperBands?) {
        try {
            dataStore.edit {
                if (bands == null) {
                    it.remove(STILL_BANDS_ID)
                    it.remove(STILL_BANDS)
                } else {
                    it[STILL_BANDS_ID] = id
                    it[STILL_BANDS] = bands.encode()
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save the wallpaper bands", e)
        }
    }

    /** The still design the launcher set on the home screen, so it can be drawn again for another screen shape. */
    val stillDesign: Flow<StillDesign?> = stillDataStore.data
        .resilient()
        .map { prefs ->
            StillDesign(
                id = prefs[STILL_DESIGN_ID] ?: return@map null,
                design = DesignWallpaper.entries.firstOrNull { it.name == prefs[STILL_DESIGN] } ?: return@map null,
                night = prefs[STILL_DESIGN_NIGHT] ?: return@map null,
                width = prefs[STILL_DESIGN_WIDTH] ?: return@map null,
                height = prefs[STILL_DESIGN_HEIGHT] ?: return@map null,
            )
        }
        .distinctUntilChanged()

    suspend fun setStillDesign(still: StillDesign?) {
        try {
            stillDataStore.edit {
                if (still == null) {
                    listOf(STILL_DESIGN_ID, STILL_DESIGN, STILL_DESIGN_NIGHT, STILL_DESIGN_WIDTH, STILL_DESIGN_HEIGHT).forEach { key -> it.remove(key) }
                } else {
                    it[STILL_DESIGN_ID] = still.id
                    it[STILL_DESIGN] = still.design.name
                    it[STILL_DESIGN_NIGHT] = still.night
                    it[STILL_DESIGN_WIDTH] = still.width
                    it[STILL_DESIGN_HEIGHT] = still.height
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save the still design", e)
        }
    }

    /**
     * The still design the launcher set on the lock screen, alone or with the home screen, for a settings export.
     * It only counts while that id is still the one there.
     */
    val lockStill: Flow<LockStill?> = stillDataStore.data
        .resilient()
        .map { prefs ->
            LockStill(
                id = prefs[LOCK_STILL_ID] ?: return@map null,
                design = DesignWallpaper.entries.firstOrNull { it.name == prefs[LOCK_STILL] } ?: return@map null,
                night = prefs[LOCK_STILL_NIGHT] ?: return@map null,
            )
        }
        .distinctUntilChanged()

    suspend fun setLockStill(still: LockStill?) {
        try {
            stillDataStore.edit {
                if (still == null) {
                    listOf(LOCK_STILL_ID, LOCK_STILL, LOCK_STILL_NIGHT).forEach { key -> it.remove(key) }
                } else {
                    it[LOCK_STILL_ID] = still.id
                    it[LOCK_STILL] = still.design.name
                    it[LOCK_STILL_NIGHT] = still.night
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save the lock screen's still design", e)
        }
    }

    suspend fun setLightStillId(id: Int?) {
        try {
            dataStore.edit { if (id == null) it.remove(LIGHT_STILL_ID) else it[LIGHT_STILL_ID] = id }
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save the wallpaper id", e)
        }
    }

    /** The daily design kept on the lock screen ([DailyLock]) and what's on it now, or null when off. */
    val dailyLock: Flow<DailyLock.State?> = dataStore.data
        .resilient()
        .map { prefs ->
            val design = DesignWallpaper.entries.firstOrNull { it.name == prefs[DAILY_LOCK_DESIGN] && it.daily } ?: return@map null
            val id = prefs[DAILY_LOCK_ID]
            val date = prefs[DAILY_LOCK_DATE]?.let {
                try {
                    LocalDate.parse(it)
                } catch (e: DateTimeParseException) {
                    null
                }
            }
            val night = prefs[DAILY_LOCK_NIGHT]
            val locale = prefs[DAILY_LOCK_LOCALE]
            val drawn = if (id != null && date != null && night != null && locale != null) DailyLock.Drawn(id, date, night, locale) else null
            DailyLock.State(design, drawn)
        }
        .distinctUntilChanged()

    /** Turns the daily lock picture on with [design], not yet drawn, or off with null. Returns whether it was saved. */
    suspend fun setDailyLock(design: DesignWallpaper?): Boolean = try {
        dataStore.edit {
            if (design == null) it.remove(DAILY_LOCK_DESIGN) else it[DAILY_LOCK_DESIGN] = design.name
            it.remove(DAILY_LOCK_ID)
            it.remove(DAILY_LOCK_DATE)
            it.remove(DAILY_LOCK_NIGHT)
            it.remove(DAILY_LOCK_LOCALE)
        }
        true
    } catch (e: IOException) {
        Log.w(TAG, "Couldn't save the lock-screen design", e)
        false
    }

    /** Returns whether it was saved. */
    suspend fun setDailyLockDrawn(drawn: DailyLock.Drawn): Boolean = try {
        dataStore.edit {
            it[DAILY_LOCK_ID] = drawn.id
            it[DAILY_LOCK_DATE] = drawn.date.toString()
            it[DAILY_LOCK_NIGHT] = drawn.night
            it[DAILY_LOCK_LOCALE] = drawn.locale
        }
        true
    } catch (e: IOException) {
        Log.w(TAG, "Couldn't save the lock-screen picture", e)
        false
    }

    /** Returns whether it was saved. */
    suspend fun setThemeDesign(design: DesignWallpaper): Boolean = try {
        dataStore.edit { it[THEME_DESIGN] = design.name }
        true
    } catch (e: IOException) {
        Log.w(TAG, "Couldn't save the wallpaper design", e)
        false
    }

    private companion object {
        const val TAG = "WallpaperStore"
        val THEME_DESIGN = stringPreferencesKey("theme_design")
        val LIGHT_STILL_ID = intPreferencesKey("light_still_id")
        val STILL_BANDS_ID = intPreferencesKey("still_bands_id")
        val STILL_BANDS = stringPreferencesKey("still_bands")
        val STILL_DESIGN_ID = intPreferencesKey("still_design_id")
        val STILL_DESIGN = stringPreferencesKey("still_design")
        val STILL_DESIGN_NIGHT = booleanPreferencesKey("still_design_night")
        val STILL_DESIGN_WIDTH = intPreferencesKey("still_design_width")
        val STILL_DESIGN_HEIGHT = intPreferencesKey("still_design_height")
        val LOCK_STILL_ID = intPreferencesKey("lock_still_id")
        val LOCK_STILL = stringPreferencesKey("lock_still")
        val LOCK_STILL_NIGHT = booleanPreferencesKey("lock_still_night")
        val DAILY_LOCK_DESIGN = stringPreferencesKey("daily_lock_design")
        val DAILY_LOCK_ID = intPreferencesKey("daily_lock_id")
        val DAILY_LOCK_DATE = stringPreferencesKey("daily_lock_date")
        val DAILY_LOCK_NIGHT = booleanPreferencesKey("daily_lock_night")
        val DAILY_LOCK_LOCALE = stringPreferencesKey("daily_lock_locale")
        val DEFAULT = DesignWallpaper.Horizon
    }
}
