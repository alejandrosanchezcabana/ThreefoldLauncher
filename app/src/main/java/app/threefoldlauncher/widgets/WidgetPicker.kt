package app.threefoldlauncher.widgets

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.threefoldlauncher.R
import app.threefoldlauncher.apps.IconCache
import app.threefoldlauncher.apps.InstalledApp
import app.threefoldlauncher.home.AppIcon
import app.threefoldlauncher.home.SearchField
import app.threefoldlauncher.style.IconStyle
import app.threefoldlauncher.style.LocalLook
import app.threefoldlauncher.style.cased
import app.threefoldlauncher.ui.BrandSheet
import app.threefoldlauncher.ui.MIN_TARGET
import app.threefoldlauncher.ui.SheetTitle
import app.threefoldlauncher.ui.theme.Brand
import app.threefoldlauncher.ui.theme.LocalLightWallpaper

/**
 * Bottom sheet listing the apps that have widgets, with search; an app unfolds to its widgets, and tapping
 * one starts adding it (#196).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetPicker(
    loadOptions: () -> List<WidgetOption>,
    icons: IconCache,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = remember { loadOptions() }
    val search = rememberTextFieldState()
    val query = search.text.toString()
    val searching = query.isNotBlank()
    // By app and profile, not by name: two apps can share one, and a work app has its own icon.
    val groups = remember(options, query) {
        WidgetSearch.filter(options, query, { it.app.label }, WidgetOption::label).groupBy { it.app.key }.values.toList()
    }
    // The apps unfolded, by key.
    var opened by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val spacing = LocalLook.current.letterSpacing
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    // New results start from the top, not wherever the full list was scrolled to.
    // Saved, so a recreation with the same query keeps the restored scroll position.
    var scrolledFor by rememberSaveable { mutableStateOf(query) }
    LaunchedEffect(query) {
        if (query != scrolledFor) {
            scrolledFor = query
            listState.scrollToItem(0)
        }
    }
    // Open fully, so the search field stays above the keyboard.
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    BrandSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        SheetTitle(stringResource(R.string.widget_picker_title))
        SearchField(
            state = search,
            onGo = { focusManager.clearFocus() },
            modifier = Modifier.padding(horizontal = 8.dp),
            imeAction = ImeAction.Search,
        )
        // Full height even with few results, so the sheet doesn't jump while typing.
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), state = listState) {
            if (groups.isEmpty() && searching) {
                item(key = "empty") {
                    Text(
                        text = cased(stringResource(R.string.widget_picker_no_match)),
                        letterSpacing = spacing,
                        color = LocalContentColor.current.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                    )
                }
            }
            groups.forEachIndexed { index, widgets ->
                val app = widgets.first().app
                val open = searching || app.key in opened
                stickyHeader(key = "app-${app.key}") {
                    AppHeader(
                        app = app,
                        count = widgets.size,
                        icons = icons,
                        open = open,
                        // Search results are always open, so there's nothing to toggle.
                        onToggle = if (searching) {
                            null
                        } else {
                            {
                                if (open) {
                                    // Folding a group scrolled past its start, even by part of its header, would leave the list further down, among other apps.
                                    val header = groups.take(index).sumOf { 1 + if (it.first().app.key in opened) it.size else 0 }
                                    if (listState.firstVisibleItemIndex >= header) listState.requestScrollToItem(header)
                                    opened = opened - app.key
                                } else {
                                    opened = opened + app.key
                                }
                            }
                        },
                    )
                }
                if (!open) return@forEachIndexed
                items(widgets, key = { "${it.info.provider.flattenToString()}/${it.info.profile.hashCode()}" }) { option ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPick(option.info) }
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(PREVIEW_HEIGHT)
                                .clip(WIDGET_SHAPE)
                                .background(LocalContentColor.current.copy(alpha = 0.06f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            WidgetPreview(option.info, Modifier.fillMaxSize().padding(8.dp))
                            // Previews can contain clickable views; this keeps the tap for the picker.
                            Box(Modifier.matchParentSize().clickable { onPick(option.info) })
                        }
                        Text(
                            text = cased(option.label) + "  " + option.info.size(LocalDensity.current),
                            letterSpacing = spacing,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

private val PREVIEW_HEIGHT = 120.dp

private fun AppWidgetProviderInfo.size(density: Density): WidgetSize = with(density) {
    WidgetSize.of(targetCellWidth, targetCellHeight, minWidth.toDp().value, minHeight.toDp().value)
}

/**
 * An app in the picker: its icon (as the icon setting has it), name and how many widgets it has, and an arrow
 * when [onToggle] can fold or unfold them. It stays at the top while its widgets scroll under it, so it's
 * filled with the sheet's own colour.
 */
@Composable
private fun AppHeader(app: InstalledApp, count: Int, icons: IconCache, open: Boolean, onToggle: (() -> Unit)?) {
    val look = LocalLook.current
    val faded = LocalContentColor.current.copy(alpha = 0.6f)
    Row(
        Modifier
            .fillMaxWidth()
            .background(Brand.sheet(LocalLightWallpaper.current))
            .then(
                if (onToggle == null) {
                    // Takes the taps, which would otherwise reach a widget scrolled under it.
                    Modifier.pointerInput(Unit) {}
                } else {
                    Modifier
                        .semantics { if (open) collapse { onToggle(); true } else expand { onToggle(); true } }
                        .clickable(role = Role.Button, onClick = onToggle)
                },
            )
            .heightIn(min = MIN_TARGET)
            .padding(horizontal = 24.dp, vertical = look.rowPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (look.showIcons) {
            AppIcon(app, icons, look.iconSize, mono = look.icons == IconStyle.Mono)
            Spacer(Modifier.width(16.dp))
        }
        Text(
            text = cased(app.label),
            fontSize = look.listSize,
            fontWeight = look.labelWeight,
            letterSpacing = look.letterSpacing,
            modifier = Modifier.weight(1f),
        )
        Text(count.toString(), fontSize = look.listSize, color = faded, modifier = Modifier.padding(start = 16.dp))
        if (onToggle != null) {
            // Its own text, so TalkBack doesn't read the arrow out: it says expanded or collapsed instead.
            Text(
                text = if (open) "▴" else "▾",
                fontSize = look.listSize,
                color = faded,
                modifier = Modifier.padding(start = 12.dp).clearAndSetSemantics {},
            )
        }
    }
}
