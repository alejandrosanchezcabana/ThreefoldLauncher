package app.threefoldlauncher

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.threefoldlauncher.home.HomeScreen
import app.threefoldlauncher.home.HomeViewModel
import app.threefoldlauncher.home.LocalNotifiedApps
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.threefoldlauncher.wallpaper.StatusBarFade
import app.threefoldlauncher.wallpaper.ThemeWallpaperService
import app.threefoldlauncher.wallpaper.WallpaperBands
import app.threefoldlauncher.wallpaper.WallpaperStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import app.threefoldlauncher.notifications.NotificationDots
import app.threefoldlauncher.news.NewsViewModel
import app.threefoldlauncher.ui.theme.ThreefoldTheme
import app.threefoldlauncher.widgets.AddStep
import app.threefoldlauncher.widgets.WidgetsViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels()
    private val widgets: WidgetsViewModel by viewModels()
    private val news: NewsViewModel by viewModels()

    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        handle(widgets.onBindResult(it.resultCode == RESULT_OK))
    }
    private val roleManager by lazy { getSystemService(RoleManager::class.java) }
    private var isDefaultHome by mutableStateOf(true)
    private var roleRequestedAt = 0L

    private val wallpaperManager by lazy { WallpaperManager.getInstance(this) }
    private var lightWallpaper by mutableStateOf(false)
    private var wallpaperColors: WallpaperColors? = null
    private var lightStillId: Int? = null
    private var stillBands: Pair<Int, WallpaperBands>? = null

    /** Whether the stored bands have been read yet; until then the plate isn't decided. */
    private var bandsLoaded by mutableStateOf(false)

    /** The home wallpaper's bands, while it's still the one the launcher set and measured, and the screen shows it whole. */
    private var bands by mutableStateOf<WallpaperBands?>(null)

    /** Whether the home wallpaper is one the launcher can't see (see [LocalHeaderPlate]). */
    private var headerPlate by mutableStateOf(false)

    /** What goes behind the status bar's icons, on phones that may draw them white over a light wallpaper. */
    private var statusBarFade by mutableStateOf<StatusBarFade?>(null)

    /** Whether News's no-blur scrim covers the wallpaper, bars included (see `WallpaperBlur`). */
    private var wallpaperCovered = false

    private val wallpaperColorsListener = WallpaperManager.OnColorsChangedListener { colors, which ->
        if (which and WallpaperManager.FLAG_SYSTEM != 0) {
            wallpaperColors = colors
            updateTextColour()
        }
    }

    private val requestHomeRole = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshDefaultHome()
        // After repeated denials the role dialog is no longer shown and the result comes back
        // at once. Only then open the system setting; a normal Cancel just stays here.
        val answeredInstantly = SystemClock.elapsedRealtime() - roleRequestedAt < DIALOG_NOT_SHOWN_MS
        if (!isDefaultHome && answeredInstantly) openHomeSettings()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Listen first, then read: a theme switch recreates this activity while the theme-following
        // wallpaper reports its new colours, and a change between a read and a later registration would be lost.
        wallpaperManager.addOnColorsChangedListener(wallpaperColorsListener, Handler(Looper.getMainLooper()))
        wallpaperColors = wallpaperManager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        updateTextColour()
        lifecycleScope.launch {
            WallpaperStore(this@MainActivity).lightStillId.collect {
                lightStillId = it
                updateTextColour()
            }
        }
        lifecycleScope.launch {
            WallpaperStore(this@MainActivity).stillBands.collect {
                stillBands = it
                bandsLoaded = true
                updateTextColour()
            }
        }
        lifecycleScope.launch { viewModel.statusBarFade.collect { updateTextColour() } }
        // The plate is held off while a still is being set; decide again once that's over, stored or not.
        // Re-read the bands first: the store's own collector above may not have seen the new ones yet.
        lifecycleScope.launch {
            WallpaperBands.measuring.collect { count ->
                if (count == 0 && bandsLoaded) stillBands = WallpaperStore(this@MainActivity).stillBands.first()
                updateTextColour()
            }
        }
        // Only in front, so the preview doesn't open over another app.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                viewModel.wallpaperOfferDue.collect { if (it) viewModel.offerFirstWallpaper() }
            }
        }
        setContent {
            ThreefoldTheme(
                lightWallpaper = lightWallpaper,
                bands = bands,
                headerPlate = headerPlate,
                bandsPending = !bandsLoaded,
                statusBarFade = statusBarFade,
            ) {
                val notified by NotificationDots.apps.collectAsStateWithLifecycle()
                // No access, no dots: a stale set from before access was revoked is ignored.
                CompositionLocalProvider(LocalNotifiedApps provides if (viewModel.dotsAllowed) notified else emptySet()) {
                    HomeScreen(
                        viewModel = viewModel,
                        widgets = widgets,
                        news = news,
                        isDefaultHome = isDefaultHome,
                        onSetDefaultHome = ::requestDefaultHome,
                        onHomeSettings = ::openHomeSettings,
                        onAddWidget = { target, info -> handle(widgets.startAdd(target, info)) },
                        onWidgetSettings = ::openWidgetSettings,
                        onSetUpWidget = { handle(widgets.startSetUp(it)) },
                        onWallpaperCovered = {
                            if (wallpaperCovered != it) {
                                wallpaperCovered = it
                                updateTextColour()
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        wallpaperManager.removeOnColorsChangedListener(wallpaperColorsListener)
        super.onDestroy()
    }

    /**
     * Dark text and bar icons on a light home wallpaper, light otherwise. No scrim either way, but for a subtle
     * fade behind the status bar on Samsung phones, which can ignore the dark icons asked for here ([StatusBarFade]);
     * the style sheet can turn it off.
     * - **Android's hint:** the wallpaper's own colours say whether it suits dark text. Live wallpapers may
     *   report no colours; those keep light text.
     * - **The launcher's own designs:** a light design version the launcher set is light while it's still the
     *   one showing, even when Android's guess misses it.
     * - **Per stretch:** for a still the launcher set and measured, each piece of text picks its own ink
     *   ([Inked]), and the bars follow the top and bottom of the picture, except while News's no-blur scrim
     *   covers it: that scrim contrasts with the screen-wide ink, so the bars take that too. For a wallpaper
     *   the launcher can't see, the clock header gets a plate instead; the launcher's own live wallpaper needs
     *   neither, as each design keeps to one side of the text (DESIGN.md).
     */
    private fun updateTextColour() {
        val hinted = wallpaperColors?.let { it.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0 } ?: false
        val id = currentWallpaperId()
        val ownLight = lightStillId?.let { it == id } ?: false
        val light = hinted || ownLight
        lightWallpaper = light
        val measured = stillBands?.takeIf { id != null && it.first == id }?.second
        // Only while the screen shows the whole picture: turned, or opened after a photo was set closed, it shows
        // a crop the bands don't match, and text and bars take the screen-wide choice. The screen's shape, not
        // the window's: a half-height split window on an upright phone still uses them.
        val screen = windowManager.maximumWindowMetrics.bounds
        val shown = measured?.takeIf { it.fits(screen.width(), screen.height()) }
        bands = shown
        val ownLive = wallpaperManager.wallpaperInfo?.component == ComponentName(this, ThemeWallpaperService::class.java)
        // Not before the stored bands are read, nor while the launcher is setting a still it measures; and not
        // on a light design it set before bands were stored, which keeps to one side of the text anyway.
        headerPlate = bandsLoaded && WallpaperBands.measuring.value == 0 && measured == null && !ownLive && !ownLight
        val transparent = android.graphics.Color.TRANSPARENT
        fun style(dark: Boolean) = if (dark) SystemBarStyle.light(transparent, transparent) else SystemBarStyle.dark(transparent)
        val barBands = shown?.takeIf { !wallpaperCovered }
        val darkStatusIcons = barBands?.darkInk(0f, BAR_SHARE) ?: light
        val primary = wallpaperColors?.primaryColor?.toArgb()
        val (darkest, lightest) = when {
            barBands != null -> barBands.extremes(0f, BAR_SHARE).let { (min, max) -> StatusBarFade.grey(min) to StatusBarFade.grey(max) }
            // The launcher's own designs are one plain colour up there, which is the main one Android reports.
            // News's no-blur scrim is close to white.
            primary != null && (ownLive || ownLight) && !wallpaperCovered -> primary to primary
            else -> StatusBarFade.WHITE to StatusBarFade.WHITE
        }
        // Like the header plate, not before the stored bands are read, so it doesn't come and go on a cold start.
        val fadeWanted = bandsLoaded && viewModel.statusBarFade.value == true
        statusBarFade = if (fadeWanted) StatusBarFade.of(Build.MANUFACTURER, darkStatusIcons, primary, lightest, darkest) else null
        enableEdgeToEdge(
            statusBarStyle = style(darkStatusIcons),
            navigationBarStyle = style(barBands?.darkInk(1f - BAR_SHARE, 1f) ?: light),
        )
    }

    private fun currentWallpaperId(): Int? = try {
        wallpaperManager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
    } catch (e: SecurityException) {
        Log.w(TAG, "Can't read the wallpaper id", e)
        null
    }

    override fun onStart() {
        super.onStart()
        // Widgets only update while the host listens.
        runCatching { widgets.repository.host.startListening() }
            .onFailure { Log.w(TAG, "Widget host couldn't start listening", it) }
        // Also picks up notification access granted while the launcher was hidden.
        viewModel.startMedia()
        viewModel.startScenes()
    }

    override fun onStop() {
        super.onStop()
        val _ = runCatching { widgets.repository.host.stopListening() }
        viewModel.stopMedia()
        viewModel.stopScenes()
    }

    override fun onResume() {
        super.onResume()
        refreshDefaultHome()
        // Cheap and conflated; also catches HOME role changes, which decide Private Space visibility.
        viewModel.refreshApps()
        viewModel.refreshWeather()
        // Notification access may have just been granted or revoked in Settings.
        viewModel.refreshDotsAllowed()
        // A new day or theme since the lock picture was drawn, or a restart that lost its alarm.
        viewModel.refreshDailyLock()
        // The screen may have another shape now: a foldable opened or closed while the launcher was away.
        viewModel.redrawStillWallpaper()
    }

    /**
     * A foldable opened or closed in front of the launcher, when Android keeps this activity: it only recreates it
     * when the change matters to the app's resources, and these have no variants by size.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateTextColour()
        viewModel.redrawStillWallpaper()
    }

    /** Home pressed while the launcher is already open: go back to favorites. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.reset()
        }
    }

    /** Runs the next step of adding a widget: bind permission, then its configuration screen. */
    private fun handle(step: AddStep) {
        when (step) {
            is AddStep.Bind -> try {
                bindWidget.launch(step.intent)
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "No widget bind dialog", e)
                widgets.onBindResult(false)
            } catch (e: SecurityException) {
                Log.w(TAG, "Widget bind dialog not allowed", e)
                widgets.onBindResult(false)
            }
            is AddStep.Configure -> try {
                // The host API only offers the legacy result path; see onActivityResult.
                widgets.repository.host.startAppWidgetConfigureActivityForResult(
                    this, step.id, 0, REQUEST_CONFIGURE_WIDGET, null,
                )
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "Widget configure screen missing", e)
                widgets.onConfigureFailed()
            } catch (e: SecurityException) {
                Log.w(TAG, "Widget configure screen not allowed", e)
                widgets.onConfigureFailed()
            }
            AddStep.Done -> Unit
        }
    }

    /** Opens a placed widget's own settings screen; nothing to do with the result. */
    private fun openWidgetSettings(id: Int) {
        val repository = widgets.repository
        val settings = repository.info(id)?.let(repository::settingsActivity) ?: return
        try {
            if (settings.standard) {
                repository.host.startAppWidgetConfigureActivityForResult(this, id, 0, REQUEST_WIDGET_SETTINGS, null)
            } else {
                // Vendor (Samsung) settings screens are exported and take the widget id like a configure screen.
                startActivity(
                    Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                        .setComponent(settings.activity)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
                )
            }
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Widget settings screen missing", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Widget settings screen not allowed", e)
        }
    }

    @Deprecated("Needed for AppWidgetHost.startAppWidgetConfigureActivityForResult")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) widgets.onConfigureResult(resultCode == RESULT_OK)
    }

    private fun requestDefaultHome() {
        roleRequestedAt = SystemClock.elapsedRealtime()
        try {
            requestHomeRole.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No home role dialog", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Home role dialog not allowed", e)
        }
    }

    private fun openHomeSettings() {
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No home settings screen", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Home settings screen not allowed", e)
        }
    }

    private fun refreshDefaultHome() {
        isDefaultHome = !roleManager.isRoleAvailable(RoleManager.ROLE_HOME) || roleManager.isRoleHeld(RoleManager.ROLE_HOME)
    }

    private companion object {
        const val TAG = "MainActivity"
        const val DIALOG_NOT_SHOWN_MS = 500L

        /** The status and navigation bars' share of the screen's height, for picking their icons' tone. */
        const val BAR_SHARE = .04f
        const val REQUEST_CONFIGURE_WIDGET = 0x5743
        const val REQUEST_WIDGET_SETTINGS = 0x5744
    }
}
