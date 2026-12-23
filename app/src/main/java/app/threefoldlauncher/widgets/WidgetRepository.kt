package app.threefoldlauncher.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.content.pm.LauncherApps
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.threefoldlauncher.apps.AppKeys
import app.threefoldlauncher.apps.InstalledApp
import app.threefoldlauncher.data.resilient
import java.io.IOException
import org.xmlpull.v1.XmlPullParser
import java.text.Collator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val Context.widgetsDataStore by preferencesDataStore(
    name = "widgets",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** A widget's settings screen; [standard] ones go through the host's configure API. */
data class WidgetSettings(val activity: ComponentName, val standard: Boolean)

/** A widget the user can add, for the picker. */
data class WidgetOption(val app: InstalledApp, val label: String, val info: AppWidgetProviderInfo)

/** Hosted widgets: the system host, which ids sit in which stack, and the providers to add from. */
class WidgetRepository(context: Context) {

    private val appContext = context.applicationContext
    private val dataStore = appContext.widgetsDataStore
    private val manager = AppWidgetManager.getInstance(appContext)
    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)
    private val userManager = appContext.getSystemService(UserManager::class.java)

    val host = LauncherWidgetHost.get(appContext)

    val layout: Flow<WidgetLayout> = dataStore.data.resilient().map(::decode)

    /** Reads the layout; the old single Main stack (before the row) becomes the row's first cell. */
    private fun decode(prefs: Preferences): WidgetLayout {
        val row = prefs[ROW]?.let(WidgetIds::parseRow)
            ?: listOf(WidgetIds.parse(prefs[LEGACY_MAIN])).filter { it.isNotEmpty() }
        return WidgetLayout(
            row = row,
            page = WidgetIds.parse(prefs[PAGE]),
            widths = WidgetIds.parseWidths(prefs[WIDTHS]),
            height = RowHeight.read(prefs[HEIGHT], prefs[LEGACY_HEIGHT]),
            extraPages = WidgetIds.parsePages(prefs[EXTRA_PAGES]),
            toSetUp = WidgetIds.parseToSetUp(prefs[TO_SET_UP]),
        )
    }

    private fun MutablePreferences.write(layout: WidgetLayout) {
        this[ROW] = WidgetIds.formatRow(layout.row)
        this[PAGE] = WidgetIds.format(layout.page)
        this[WIDTHS] = WidgetIds.formatWidths(WidgetIds.pruneWidths(layout.row, layout.widths))
        this[HEIGHT] = layout.height.name
        remove(LEGACY_HEIGHT)
        this[EXTRA_PAGES] = WidgetIds.formatPages(layout.extraPages)
        val placed = layout.allIds.flatten().toSet()
        this[TO_SET_UP] = WidgetIds.formatToSetUp(layout.toSetUp.filterKeys { it in placed })
        remove(LEGACY_MAIN)
    }

    fun info(id: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(id)

    /** A placed widget's name, as the picker shows it; null when its app is gone. */
    fun label(id: Int): String? = info(id)?.loadLabel(appContext.packageManager)

    /** The installed widget [provider] ([SavedWidget.provider]) names, or null when its app or profile isn't here. */
    fun installed(provider: String): AppWidgetProviderInfo? {
        val user = provider.substringBefore('/').toLongOrNull()?.let(userManager::getUserForSerialNumber) ?: return null
        val component = ComponentName.unflattenFromString(provider.substringAfter('/')) ?: return null
        if (user !in launcherApps.profiles) return null
        return manager.getInstalledProvidersForPackage(component.packageName, user).firstOrNull { it.provider == component }
    }

    /** The name of the widget [provider] names, as the picker shows it; null when it isn't installed. */
    fun label(provider: String): String? = installed(provider)?.loadLabel(appContext.packageManager)

    /** The layout for a settings file. Reads storage strictly, so an [IOException] reaches the caller. */
    suspend fun export(): SavedWidgets = withContext(Dispatchers.IO) {
        val layout = decode(dataStore.data.first())
        SavedWidgets.of(layout, providers(layout) + layout.toSetUp)
    }

    /** The provider of each placed widget that works, by id. */
    private fun providers(layout: WidgetLayout): Map<Int, String> = buildMap {
        for (id in layout.allIds.flatten() - layout.toSetUp.keys) {
            val info = info(id) ?: continue
            put(id, AppKeys.of(userManager.getSerialNumberForUser(info.profile), info.provider))
        }
    }

    /**
     * Replaces every widget with [saved]'s. A placed widget that's in the file too stays, with its own settings.
     * The others are new: ready at once when Android allows it and they have nothing to ask, otherwise left
     * [WidgetLayout.toSetUp] for the user to finish with a tap, so an import never opens a row of dialogs. An
     * [IOException] reaches the caller, with nothing changed.
     */
    suspend fun restore(saved: SavedWidgets) = withContext(Dispatchers.IO) { idsMutex.withLock { restoreLocked(saved) } }

    private suspend fun restoreLocked(saved: SavedWidgets) {
        val current = decode(dataStore.data.first())
        val created = mutableListOf<Int>()
        val toSetUp = mutableMapOf<Int, String>()
        var before = emptyList<Int>()
        var stored = false
        try {
            val ids = saved.all.zip(saved.reuse(providers(current))) { widget, placed ->
                placed ?: allocateId().also { id ->
                    created += id
                    val info = installed(widget.provider)
                    if (info == null || needsConfiguration(info) || !bindIfAllowed(id, info)) toSetUp[id] = widget.provider
                }
            }
            val layout = saved.toLayout(ids).copy(toSetUp = toSetUp)
            dataStore.edit { prefs ->
                before = decode(prefs).allIds.flatten()
                prefs.write(layout)
            }
            stored = true
            (before - ids.toSet()).forEach(host::deleteAppWidgetId)
        } finally {
            if (!stored) created.forEach(host::deleteAppWidgetId)
        }
    }

    /** Installed widget providers across profiles, by app then widget name. */
    fun options(): List<WidgetOption> {
        val pm = appContext.packageManager
        val collator = Collator.getInstance()
        // One per app and profile, shared by its widgets.
        val apps = HashMap<Pair<String, UserHandle>, InstalledApp>()
        return launcherApps.profiles
            .flatMap { manager.getInstalledProvidersForProfile(it) }
            .map { info ->
                val app = apps.getOrPut(info.provider.packageName to info.profile) {
                    val appInfo = info.activityInfo.applicationInfo
                    val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(info.provider.packageName)
                    InstalledApp(userManager.getSerialNumberForUser(info.profile), label, appInfo, info.profile)
                }
                WidgetOption(app, info.loadLabel(pm), info)
            }
            .sortedWith(compareBy<WidgetOption, String>(collator) { it.app.label }.thenBy(collator) { it.label })
    }

    /**
     * A placed widget's own settings screen. The standard `configure` first; otherwise, on Samsung
     * phones, the two vendor-specific ways Samsung declares one (where its widgets keep background opacity and colours):
     * a `semConfigureActivity` meta-data value, or `configure` in its colorful widget info XML.
     */
    fun settingsActivity(info: AppWidgetProviderInfo): WidgetSettings? {
        info.configure?.let { return WidgetSettings(it, standard = true) }
        // These vendor screens are started directly, which only reaches this profile's copy of the app.
        if (info.profile != Process.myUserHandle()) return null
        val receiver = runCatching {
            appContext.packageManager.getReceiverInfo(
                info.provider,
                PackageManager.ComponentInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
            )
        }.getOrNull() ?: return null
        val name = receiver.metaData?.getString(SEM_CONFIGURE)
            ?: runCatching { colorfulConfigure(receiver) }.getOrNull()
            ?: return null
        val pkg = info.provider.packageName
        return WidgetSettings(ComponentName(pkg, if (name.startsWith(".")) pkg + name else name), standard = false)
    }

    private fun colorfulConfigure(receiver: ActivityInfo): String? =
        receiver.loadXmlMetaData(appContext.packageManager, SAMSUNG_COLORFUL_INFO)?.use { parser ->
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType != XmlPullParser.START_TAG) continue
                for (i in 0 until parser.attributeCount) {
                    if (parser.getAttributeName(i) == "configure") return@use parser.getAttributeValue(i)
                }
            }
            null
        }

    /** Whether Android still knows [id] as one of the launcher's. */
    fun holds(id: Int): Boolean = id in host.appWidgetIds

    fun allocateId(): Int = host.allocateAppWidgetId()

    /** True if bound without asking; false means the system bind dialog is needed. */
    fun bindIfAllowed(id: Int, info: AppWidgetProviderInfo): Boolean =
        manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)

    /** Configuration may only be skipped when the widget is optional *and* reconfigurable. */
    fun needsConfiguration(info: AppWidgetProviderInfo): Boolean {
        if (info.configure == null) return false
        val features = info.widgetFeatures
        val optional = features and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0
        val reconfigurable = features and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0
        return !(optional && reconfigurable)
    }

    suspend fun add(target: AddTarget, id: Int) {
        save { prefs ->
            val layout = decode(prefs)
            prefs.write(placed(layout, target, id).let { it.copy(toSetUp = it.toSetUp - id) })
        }
        // The replaced widget is gone from the layout (or already was), so free its id.
        if (target is AddTarget.Replace) host.deleteAppWidgetId(target.old)
    }

    private fun placed(layout: WidgetLayout, target: AddTarget, id: Int): WidgetLayout =
        when (target) {
            AddTarget.InPlace -> layout
            AddTarget.Page -> layout.copy(page = WidgetIds.add(layout.page, id))
            is AddTarget.RowCell -> layout.copy(row = WidgetIds.addToCellOf(layout.row, target.anchor, id))
            is AddTarget.RowNewCell -> layout.copy(row = WidgetIds.insertCellAfter(layout.row, target.after, id))
            is AddTarget.ExtraPage -> layout.copy(extraPages = WidgetIds.addToPage(layout.extraPages, target.index, id))
            // If the old widget was removed meanwhile, the new one still lands: a new last cell.
            is AddTarget.Replace -> layout.replacing(target.old, id)
                ?: layout.copy(row = WidgetIds.insertCellAfter(layout.row, target.old, id))
        }

    suspend fun remove(id: Int) {
        save { prefs ->
            val layout = decode(prefs)
            prefs.write(
                layout.copy(
                    row = WidgetIds.removeFromRow(layout.row, id),
                    page = WidgetIds.remove(layout.page, id),
                    // Pages stay even when emptied; they're removed on their own.
                    extraPages = layout.extraPages.map { WidgetIds.remove(it, id) },
                    widths = WidgetIds.rekeyWidth(layout.row, layout.widths, id),
                ),
            )
        }
        host.deleteAppWidgetId(id)
    }

    suspend fun setCellWidth(anchor: Int, width: CellWidth) = save { prefs ->
        val layout = decode(prefs)
        prefs.write(layout.copy(widths = WidgetIds.setWidth(layout.row, layout.widths, anchor, width)))
    }

    /** A new empty page at the right end. */
    suspend fun addPage() = save { prefs ->
        val layout = decode(prefs)
        prefs.write(layout.copy(extraPages = layout.extraPages + listOf(emptyList())))
    }

    /**
     * Removes extra page [index] if it's empty; pages with widgets are emptied first, one widget at
     * a time. [pageCount] is how many extra pages the user saw: a repeated tap, arriving after the
     * first removal shifted the pages, then does nothing.
     */
    suspend fun removeEmptyPage(index: Int, pageCount: Int) = save { prefs ->
        val layout = decode(prefs)
        if (layout.extraPages.size == pageCount && layout.extraPages.getOrNull(index)?.isEmpty() == true) {
            prefs.write(layout.copy(extraPages = layout.extraPages.filterIndexed { i, _ -> i != index }))
        }
    }

    suspend fun setRowHeight(height: RowHeight) = save { prefs ->
        prefs.write(decode(prefs).copy(height = height))
    }

    suspend fun moveCell(index: Int, delta: Int) = save { prefs ->
        val layout = decode(prefs)
        prefs.write(layout.copy(row = WidgetIds.moveCell(layout.row, index, delta)))
    }

    suspend fun moveInStack(id: Int, delta: Int) = save { prefs ->
        prefs.write(decode(prefs).movingInStack(id, delta))
    }

    /** Frees an id that never made it into a stack (bind or configure cancelled). */
    fun discard(id: Int) = host.deleteAppWidgetId(id)

    /**
     * Frees ids the host still holds but no stack uses, e.g. after the app died mid-add.
     * Reads storage strictly: on a read error nothing is deleted, since an empty fallback
     * would make every widget look orphaned. [keep] protects an add still in progress.
     */
    suspend fun deleteOrphans(keep: Int?) = idsMutex.withLock { deleteOrphansLocked(keep) }

    private suspend fun deleteOrphansLocked(keep: Int?) {
        val stored = try {
            dataStore.data.first()
        } catch (e: IOException) {
            Log.w(TAG, "Skipping widget cleanup, storage unreadable", e)
            return
        }
        WidgetIds.orphans(host.appWidgetIds, decode(stored).allIds)
            .filter { it != keep }
            .forEach(host::deleteAppWidgetId)
    }

    private suspend fun save(change: (MutablePreferences) -> Unit) {
        try {
            dataStore.edit(change)
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save widgets", e)
        }
    }

    private companion object {
        const val TAG = "WidgetRepository"

        /** An import's new ids aren't in the layout until it's saved, so a cleanup must not run meanwhile. */
        val idsMutex = Mutex()
        val ROW = stringPreferencesKey("row_main")
        val PAGE = stringPreferencesKey("stack_page")
        val WIDTHS = stringPreferencesKey("row_widths")
        val HEIGHT = stringPreferencesKey("main_row_height")
        val EXTRA_PAGES = stringPreferencesKey("extra_pages")
        val TO_SET_UP = stringPreferencesKey("to_set_up")
        const val SEM_CONFIGURE = "android.appwidget.provider.semConfigureActivity"
        const val SAMSUNG_COLORFUL_INFO = "samsung.appwidget.colorful.info"

        /** The single Main stack before widgets could sit side by side. */
        val LEGACY_MAIN = stringPreferencesKey("stack_main")

        /** The row height under the old names (Short 128, Medium 168, Tall 224); see [RowHeight.read]. */
        val LEGACY_HEIGHT = stringPreferencesKey("row_height")
    }
}
