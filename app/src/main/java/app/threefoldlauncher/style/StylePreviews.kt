package app.threefoldlauncher.style

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.threefoldlauncher.R
import app.threefoldlauncher.apps.AppInfo
import app.threefoldlauncher.apps.IconCache
import app.threefoldlauncher.clock.AccentDot
import app.threefoldlauncher.clock.ClockHeader
import app.threefoldlauncher.clock.HeaderActions
import app.threefoldlauncher.clock.WeatherUi
import app.threefoldlauncher.home.AppIcon
import app.threefoldlauncher.ui.MIN_TARGET

/** Every clock style as a live miniature of the header, in the current look and with the current weather. */
@Composable
fun ClockPreviews(selected: ClockStyle, weather: WeatherUi, onSelect: (ClockStyle) -> Unit) {
    PreviewRow(ClockStyle.entries, selected, { it.label }, CLOCK_TILE_WIDTH, CLOCK_TILE_HEIGHT, onSelect) { clock ->
        Miniature(CLOCK_TILE_WIDTH / CLOCK_DESIGN_WIDTH) { ClockHeader(clock, weather, HeaderActions.None) }
    }
}

/** Every look as one favorite row drawn in it, with the icons picking it would show. */
@Composable
fun LookPreviews(settings: StyleSettings, sample: AppInfo?, icons: IconCache, onSelect: (LookStyle) -> Unit) {
    PreviewRow(LookStyle.entries, settings.look, { it.label }, LOOK_TILE_WIDTH, LOOK_TILE_HEIGHT, onSelect) { style ->
        Miniature(LOOK_SCALE) {
            LookTheme(style.look.copy(icons = settings.iconsFor(style))) { FavoriteSample(sample, icons) }
        }
    }
}

/** A favorite as the current look draws it, without its taps and menu. */
@Composable
private fun FavoriteSample(app: AppInfo?, icons: IconCache) {
    val look = LocalLook.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = look.rowPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (look.showIcons && app != null) {
            AppIcon(app, icons, look.iconSize, mono = look.icons == IconStyle.Mono)
            Spacer(Modifier.width(16.dp))
        }
        Text(
            // Until the apps have loaded, the launcher's own name stands in.
            text = cased(app?.label ?: stringResource(R.string.app_name)),
            fontSize = look.favoriteSize,
            fontWeight = look.labelWeight,
            letterSpacing = look.letterSpacing,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Lays [content] out as on the home screen, then shows it at [scale]: every dp and sp shrinks, so it's drawn
 * sharp rather than resampled. The system font size is left out, so a miniature keeps its proportions.
 */
@Composable
private fun Miniature(scale: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density * scale, fontScale = 1f), content = content)
}

/** A sideways row of [PreviewTile]s, one per option, opening with the [selected] one in view. */
@Composable
private fun <T> PreviewRow(
    options: List<T>,
    selected: T,
    label: (T) -> Int,
    tileWidth: Dp,
    tileHeight: Dp,
    onSelect: (T) -> Unit,
    preview: @Composable (T) -> Unit,
) {
    val start = with(LocalDensity.current) { ((tileWidth + TILE_GAP) * options.indexOf(selected)).roundToPx() }
    // Only where it opens: picking a tile doesn't move the row under the finger.
    val scroll: ScrollState = rememberScrollState(initial = start)
    Row(
        Modifier
            .fillMaxWidth()
            .selectableGroup()
            .horizontalScroll(scroll)
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(TILE_GAP),
    ) {
        options.forEach { option ->
            PreviewTile(stringResource(label(option)), option == selected, tileWidth, tileHeight, { onSelect(option) }) {
                preview(option)
            }
        }
    }
}

/** A choice shown as a picture of itself, its full name under it. The picked one has an ink edge and the red dot. */
@Composable
private fun PreviewTile(
    label: String,
    selected: Boolean,
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
    preview: @Composable () -> Unit,
) {
    val ink = LocalContentColor.current
    Column(Modifier.width(width).selectable(selected = selected, role = Role.RadioButton, onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .clip(TILE_SHAPE)
                .border(if (selected) 2.dp else 1.dp, if (selected) ink else ink.copy(alpha = 0.3f), TILE_SHAPE)
                // A picture: the tile's name says what it is.
                .clearAndSetSemantics {},
            contentAlignment = Alignment.CenterStart,
        ) { preview() }
        Row(
            Modifier.padding(top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selected) AccentDot()
            Text(cased(label), fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = LocalLook.current.letterSpacing)
        }
    }
}

/** A row of joined buttons, one per option, the picked one filled with ink. */
@Composable
fun <T> ButtonGroup(options: List<T>, selected: T, label: (T) -> Int, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    val edge = LocalContentColor.current.copy(alpha = 0.5f)
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(shape)
            .border(1.dp, edge, shape)
            .selectableGroup(),
    ) {
        options.forEachIndexed { i, option ->
            val on = option == selected
            if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(edge))
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = MIN_TARGET)
                    .background(if (on) scheme.inverseSurface else scheme.inverseSurface.copy(alpha = 0f))
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(option) }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Shrinks to its third of the row at large font sizes rather than break inside a word.
                BasicText(
                    text = cased(stringResource(label(option))),
                    style = LocalTextStyle.current.merge(MaterialTheme.typography.labelLarge).copy(
                        color = if (on) scheme.inverseOnSurface else LocalContentColor.current,
                        letterSpacing = LocalLook.current.letterSpacing,
                        textAlign = TextAlign.Center,
                    ),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
                )
            }
        }
    }
}

/** The width the header is laid out at before it's shrunk: a usual phone's. */
private val CLOCK_DESIGN_WIDTH = 360.dp

/** Wide enough for every name at a 200% font size without breaking inside a word. */
private val CLOCK_TILE_WIDTH = 176.dp

/** Fits the tallest clock (Industrial, with its date on one line) at that scale. */
private val CLOCK_TILE_HEIGHT = 90.dp
private val LOOK_TILE_WIDTH = 176.dp
private val LOOK_TILE_HEIGHT = 56.dp
private const val LOOK_SCALE = 0.75f
private val TILE_GAP = 12.dp

/** Near-square, like the wallpaper tiles (docs/DESIGN.md). */
private val TILE_SHAPE = RoundedCornerShape(2.dp)
