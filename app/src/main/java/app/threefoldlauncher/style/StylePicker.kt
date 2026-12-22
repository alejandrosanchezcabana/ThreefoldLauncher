package app.threefoldlauncher.style

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.threefoldlauncher.R
import app.threefoldlauncher.apps.AppInfo
import app.threefoldlauncher.apps.IconCache
import app.threefoldlauncher.clock.WeatherUi
import app.threefoldlauncher.ui.BrandSheet
import app.threefoldlauncher.ui.IndustrialSwitch
import app.threefoldlauncher.ui.MIN_TARGET
import app.threefoldlauncher.ui.Note
import app.threefoldlauncher.ui.SHEET_HANDLE_HEIGHT
import app.threefoldlauncher.ui.isShortWindow
import app.threefoldlauncher.ui.windowHeight
import app.threefoldlauncher.wallpaper.WallpaperActions
import app.threefoldlauncher.wallpaper.WallpaperRow

/**
 * Bottom sheet to pick the clock layout, the launcher look, app icons (all apply live) and the
 * wallpaper, with ways into Scenes and About. Clocks, looks and wallpapers are pictures of themselves (#187).
 * It takes half the window and scrolls inside, so the home screen shows each change above it. A short window
 * (a phone on its side) has no room for both, so there it takes what it needs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StylePicker(
    settings: StyleSettings,
    /** Shown in the clock previews, as in the header. */
    weather: WeatherUi,
    /** The app the look previews show: a favorite when there is one. */
    sample: AppInfo?,
    icons: IconCache,
    onClock: (ClockStyle) -> Unit,
    weatherOn: Boolean,
    onWeather: (Boolean) -> Unit,
    onLook: (LookStyle) -> Unit,
    onIcons: (IconStyle) -> Unit,
    dotsOn: Boolean,
    onDots: () -> Unit,
    /** Null hides the switch: only some phones need the fade (see `StatusBarFade`). */
    statusBarFade: Boolean?,
    onStatusBarFade: (Boolean) -> Unit,
    wallpapers: WallpaperActions,
    onScenes: () -> Unit,
    onAbout: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Read outside the sheet, which is a window of its own.
    // The sheet adds its handle and the navigation bar's room to the content.
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val maxHeight = if (isShortWindow()) Dp.Unspecified else windowHeight() / 2 - SHEET_HANDLE_HEIGHT - navigationBar
    BrandSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .heightIn(max = maxHeight)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            SectionTitle(stringResource(R.string.style_clock))
            ClockPreviews(settings.clock, weather, onClock)
            SwitchRow(stringResource(R.string.weather_enable), weatherOn, onWeather)
            Spacer(Modifier.height(8.dp))
            SectionTitle(stringResource(R.string.style_look))
            LookPreviews(settings, sample, icons, onLook)
            Spacer(Modifier.height(8.dp))
            SectionTitle(stringResource(R.string.style_icons))
            ButtonGroup(
                IconStyle.entries, settings.icons, { it.label }, onIcons,
                Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp),
            )
            // Dots follow the system's notification access for the launcher, so the switch shows that and opens
            // the system screen to change it. It updates when the launcher resumes.
            SwitchRow(stringResource(R.string.notification_dots), dotsOn) { onDots() }
            OpenRow(stringResource(R.string.scenes_title), onScenes)
            Spacer(Modifier.height(8.dp))
            SectionTitle(stringResource(R.string.style_wallpaper))
            WallpaperRow(wallpapers, Modifier.padding(top = 4.dp, bottom = 8.dp))
            if (statusBarFade != null) {
                SwitchRow(stringResource(R.string.status_bar_fade), statusBarFade, onStatusBarFade)
                // It changes nothing on a dark wallpaper, so say when it does.
                Note(stringResource(R.string.status_bar_fade_note))
            }
            OpenRow(stringResource(R.string.about_title), onAbout)
        }
    }
}

/** A setting that's on or off; the whole row is the switch. */
@Composable
private fun SwitchRow(title: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MIN_TARGET)
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = cased(title),
            style = MaterialTheme.typography.titleMedium,
            letterSpacing = LocalLook.current.letterSpacing,
            modifier = Modifier.weight(1f),
        )
        IndustrialSwitch(checked = on, onCheckedChange = null)
    }
}

/** A row that opens another sheet. */
@Composable
private fun OpenRow(title: String, onClick: () -> Unit) {
    Text(
        text = cased(title) + "  ›",
        style = MaterialTheme.typography.titleMedium,
        letterSpacing = LocalLook.current.letterSpacing,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MIN_TARGET)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    )
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = cased(title),
        style = MaterialTheme.typography.titleMedium,
        letterSpacing = LocalLook.current.letterSpacing,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
}
