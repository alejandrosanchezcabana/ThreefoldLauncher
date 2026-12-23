package app.threefoldlauncher.widgets

import android.os.Bundle
import android.util.SizeF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.threefoldlauncher.R
import app.threefoldlauncher.clock.TickRule
import app.threefoldlauncher.style.LocalLook
import app.threefoldlauncher.style.cased
import app.threefoldlauncher.ui.LookMenu
import app.threefoldlauncher.ui.MIN_TARGET
import app.threefoldlauncher.ui.MenuContent
import app.threefoldlauncher.ui.MenuEntry
import app.threefoldlauncher.ui.QuietButton
import app.threefoldlauncher.ui.TestTags
import app.threefoldlauncher.ui.theme.Inked

/** One entry of a widget's long-press menu. */
private class WidgetMenuItem(val label: Int, val onClick: () -> Unit)

/** A widget's long-press menu: what it offers, by group, and removing the widget, which comes last. */
private class WidgetMenu(val groups: List<List<WidgetMenuItem>>, val remove: WidgetMenuItem)

@Composable
private fun WidgetMenuItem.entry() = MenuEntry(stringResource(label), onClick = onClick)

/**
 * Main's widget row: cells side by side, each a swipeable stack, all at the row's [RowHeight]. A cell's width follows
 * the widest default size of its widgets, so a 2x1 gauge and a 4x2 calendar share fairly. Without widgets it
 * folds to one line that adds the first.
 */
@Composable
fun WidgetRow(
    layout: WidgetLayout,
    repository: WidgetRepository,
    onAdd: (AddTarget) -> Unit,
    onRemove: (Int) -> Unit,
    onMoveCell: (Int, Int) -> Unit,
    onResize: (Int, CellWidth) -> Unit,
    onHeight: (RowHeight) -> Unit,
    onSettings: (Int) -> Unit,
    onSetUp: (Int) -> Unit,
    onEditStack: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val row = layout.row
    if (row.isEmpty()) {
        AddLine(onClick = { onAdd(AddTarget.RowNewCell(null)) }, modifier = modifier)
        return
    }
    Row(
        modifier = modifier.height(layout.height.dp.dp).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        row.forEachIndexed { index, cell ->
            // Keyed by a widget it holds, so a cell's pager position and views move with it. The
            // smallest id, not the first, so reordering the stack keeps the key.
            key(cell.min()) {
                val width = layout.widthOf(cell)
                WidgetCell(
                    ids = cell,
                    toSetUp = layout.toSetUp,
                    repository = repository,
                    onSetUp = onSetUp,
                    menu = { id ->
                        WidgetMenu(
                            groups = listOf(
                                ownItems(repository, id, layout.toSetUp[id], onAdd, onSettings, onSetUp),
                                listOfNotNull(
                                    WidgetMenuItem(R.string.widget_add_to_stack) { onAdd(AddTarget.RowCell(id)) },
                                    if (cell.size > 1) WidgetMenuItem(R.string.widget_edit_stack) { onEditStack(id) } else null,
                                    WidgetMenuItem(R.string.widget_add_beside) { onAdd(AddTarget.RowNewCell(id)) },
                                ),
                                buildList {
                                    if (row.size > 1) {
                                        CellWidth.entries.filter { it != width }.forEach { option ->
                                            add(WidgetMenuItem(option.label) { onResize(id, option) })
                                        }
                                    }
                                    RowHeight.entries.filter { it != layout.height }.forEach { option ->
                                        add(WidgetMenuItem(option.label) { onHeight(option) })
                                    }
                                },
                                listOfNotNull(
                                    if (index > 0) WidgetMenuItem(R.string.widget_move_left) { onMoveCell(index, -1) } else null,
                                    if (index < row.lastIndex) WidgetMenuItem(R.string.widget_move_right) { onMoveCell(index, 1) } else null,
                                ),
                            ),
                            remove = WidgetMenuItem(R.string.widget_remove) { onRemove(id) },
                        )
                    },
                    modifier = Modifier.weight(width.weight.toFloat()).fillMaxHeight(),
                    // Every cell keeps the dots line, so stacked and single widgets line up.
                    reserveDots = true,
                )
            }
        }
    }
}

/**
 * A widget page (the Widgets page or one added after it): one stack, inset from the screen edges.
 * [onRemovePage] is for added pages only, and is offered once the page is empty, so removing a
 * page never takes widgets with it. An empty page shows its page actions under the add tile.
 */
@Composable
fun WidgetPageStack(
    ids: List<Int>,
    toSetUp: Map<Int, String>,
    target: AddTarget,
    repository: WidgetRepository,
    onAdd: (AddTarget) -> Unit,
    onRemove: (Int) -> Unit,
    onSettings: (Int) -> Unit,
    onSetUp: (Int) -> Unit,
    onEditStack: (Int) -> Unit,
    onAddPage: () -> Unit,
    onRemovePage: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val inset = modifier.padding(horizontal = 16.dp, vertical = 16.dp)
    if (ids.isEmpty()) {
        Column(inset) {
            AddTile(onClick = { onAdd(target) }, modifier = Modifier.weight(1f).fillMaxWidth())
            // An empty page has no widget to long-press, so its page actions sit under the tile.
            Row(Modifier.align(Alignment.CenterHorizontally)) {
                PageButton(R.string.widget_page_add, onAddPage)
                if (onRemovePage != null) PageButton(R.string.widget_page_remove, onRemovePage)
            }
        }
        return
    }
    WidgetCell(
        ids = ids,
        toSetUp = toSetUp,
        repository = repository,
        onSetUp = onSetUp,
        menu = { id ->
            WidgetMenu(
                groups = listOf(
                    ownItems(repository, id, toSetUp[id], onAdd, onSettings, onSetUp),
                    listOfNotNull(
                        WidgetMenuItem(R.string.widget_add) { onAdd(target) },
                        if (ids.size > 1) WidgetMenuItem(R.string.widget_edit_stack) { onEditStack(id) } else null,
                        WidgetMenuItem(R.string.widget_page_add, onAddPage),
                    ),
                ),
                remove = WidgetMenuItem(R.string.widget_remove) { onRemove(id) },
            )
        },
        modifier = inset,
    )
}

@Composable
private fun PageButton(label: Int, onClick: () -> Unit) {
    QuietButton(onClick = onClick) {
        Text(cased(stringResource(label)), letterSpacing = LocalLook.current.letterSpacing)
    }
}

/**
 * A swipeable stack of hosted widgets with position dots, clipped to rounded card corners so a
 * widget's own background reads as a card rather than a band. Long-press a widget for [menu].
 */
@Composable
private fun WidgetCell(
    ids: List<Int>,
    toSetUp: Map<Int, String>,
    repository: WidgetRepository,
    onSetUp: (Int) -> Unit,
    menu: (Int) -> WidgetMenu,
    modifier: Modifier = Modifier,
    reserveDots: Boolean = false,
) {
    val pagerState = rememberPagerState { ids.size }
    Column(modifier) {
        HorizontalPager(
            state = pagerState,
            key = { ids[it] },
            // A single widget has nothing to flip to, so its swipes go straight to the page.
            userScrollEnabled = ids.size > 1,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(WIDGET_SHAPE),
        ) { page ->
            val id = ids[page]
            HostedWidget(id = id, toSetUp = toSetUp[id], repository = repository, onSetUp = { onSetUp(id) }, menu = { menu(id) })
        }
        if (ids.size > 1 || reserveDots) {
            Dots(count = if (ids.size > 1) ids.size else 0, position = { pagerState.currentPage + pagerState.currentPageOffsetFraction })
        }
    }
}

@Composable
private fun HostedWidget(
    id: Int,
    toSetUp: String?,
    repository: WidgetRepository,
    onSetUp: () -> Unit,
    menu: () -> WidgetMenu,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var sizeDp by remember { mutableStateOf<SizeF?>(null) }
    val density = LocalDensity.current
    // Looked up again when widget apps come or go, e.g. this widget's app is uninstalled.
    val info = remember(id, toSetUp, repository.host.providersVersion) { if (toSetUp == null) repository.info(id) else null }
    val setUpLabel = remember(toSetUp, repository.host.providersVersion) { toSetUp?.let(repository::label) }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { px: IntSize ->
                with(density) { sizeDp = SizeF(px.width.toDp().value, px.height.toDp().value) }
            },
    ) {
        if (setUpLabel != null) {
            SetUpWidget(setUpLabel, onSetUp = onSetUp, onMenu = { menuOpen = true })
        } else if (info == null) {
            UnavailableWidget(onMenu = { menuOpen = true })
        } else {
            AndroidView(
                factory = { context ->
                    (repository.host.createView(context, id, info) as LongPressWidgetHostView).apply {
                        setPadding(0, 0, 0, 0)
                    }
                },
                update = { view ->
                    (view as LongPressWidgetHostView).onLongPress = { menuOpen = true }
                    // Size changes broadcast to the widget's app, so only send real changes.
                    val size = sizeDp
                    if (size != null && view.tag != size) {
                        view.tag = size
                        view.updateAppWidgetSize(Bundle(), listOf(size))
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        LookMenu(menuOpen, onDismissRequest = { menuOpen = false }) {
            val shown = menu()
            MenuContent(shown.groups.map { group -> group.map { it.entry() } }, destructive = shown.remove.entry())
        }
    }
}

/**
 * Stands in for a widget whose app was uninstalled (or whose id is gone). The whole card opens
 * the menu on tap or long-press, where it can be replaced or removed.
 */
@Composable
internal fun UnavailableWidget(onMenu: () -> Unit) =
    WidgetPlaceholder(stringResource(R.string.widget_unavailable), stringResource(R.string.widget_unavailable_hint), onClick = onMenu, onLongClick = onMenu)

/**
 * Stands in for an imported widget, called [label], that needs the user to finish it. A tap does; a long-press
 * opens the menu.
 */
@Composable
internal fun SetUpWidget(label: String, onSetUp: () -> Unit, onMenu: () -> Unit) =
    WidgetPlaceholder(stringResource(R.string.widget_set_up_named, label), stringResource(R.string.widget_set_up_hint), onClick = onSetUp, onLongClick = onMenu)

/**
 * A card with a [title], on as many lines as fit, and a [hint]. The hint is only shown when it fits whole under
 * the title, so a short, narrow cell (or a large font) never slices it. The title is a status line or a label,
 * so it's cased; the hint is prose. The text sits right on the wallpaper, so it picks its own ink.
 */
@Composable
private fun WidgetPlaceholder(title: String, hint: String, onClick: () -> Unit, onLongClick: () -> Unit) {
    val look = LocalLook.current
    Box(
        Modifier
            .fillMaxSize()
            .border(1.dp, LocalContentColor.current.copy(alpha = 0.5f), WIDGET_SHAPE)
            .clip(WIDGET_SHAPE)
            .combinedClickable(onLongClick = onLongClick, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Only around the text: a card can be as tall as the page, over light and dark stretches alike.
        Inked(Modifier.fillMaxWidth()) {
            val color = LocalContentColor.current.copy(alpha = 0.7f)
            Layout(
                content = {
                    Text(
                        text = cased(title),
                        color = color,
                        letterSpacing = look.letterSpacing,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = hint,
                        color = color,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = look.proseFamily,
                    )
                },
            ) { measurables, constraints ->
                val loose = constraints.copy(minWidth = 0, minHeight = 0)
                val titleText = measurables[0].measure(loose)
                val hintText = measurables[1].measure(loose.copy(maxHeight = Constraints.Infinity))
                    .takeIf { titleText.height + it.height <= constraints.maxHeight }
                layout(constraints.maxWidth, titleText.height + (hintText?.height ?: 0)) {
                    titleText.placeRelative(0, 0)
                    hintText?.placeRelative(0, titleText.height)
                }
            }
        }
    }
}

/**
 * A stack's position dots. The marked dot is at [position], a page and the fraction swiped past it, so it
 * moves with the finger and settles with the stack's own critically damped spring (#199).
 */
@Composable
internal fun Dots(count: Int, position: () -> Float) {
    val color = LocalContentColor.current
    val accent = LocalLook.current.accent ?: color
    Canvas(Modifier.fillMaxWidth().height(DOTS_HEIGHT).testTag(TestTags.STACK_DOTS)) {
        if (count == 0) return@Canvas
        val step = (DOT + DOT_GAP).toPx()
        // From the first page's dot, on the right in right-to-left layouts, like the pages.
        val direction = if (layoutDirection == LayoutDirection.Rtl) -1 else 1
        fun dot(at: Float) = Offset(center.x + direction * (at - (count - 1) / 2f) * step, center.y)
        repeat(count) { drawCircle(color.copy(alpha = 0.35f), DOT.toPx() / 2, dot(it.toFloat())) }
        drawCircle(accent, DOT.toPx() / 2, dot(position().coerceIn(0f, count - 1f)))
    }
}

private val DOT = 5.dp
private val DOT_GAP = 6.dp

/** The empty widget row: its label and a hairline, as tall as a touch target, in line with the text around it. */
@Composable
private fun AddLine(onClick: () -> Unit, modifier: Modifier = Modifier) = Inked(modifier) {
    val look = LocalLook.current
    val color = LocalContentColor.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MIN_TARGET)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = cased(stringResource(R.string.widget_add_tile)),
            color = color.copy(alpha = 0.7f),
            style = MaterialTheme.typography.labelMedium,
            letterSpacing = look.letterSpacing,
        )
        val line = color.copy(alpha = 0.3f)
        if (look.rules) TickRule(Modifier.weight(1f), line) else HorizontalDivider(Modifier.weight(1f), 1.dp, line)
    }
}

@Composable
private fun AddTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = LocalContentColor.current.copy(alpha = 0.5f)
    Box(
        modifier
            .padding(vertical = 8.dp)
            .border(1.dp, color, WIDGET_SHAPE)
            .clip(WIDGET_SHAPE)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = cased(stringResource(R.string.widget_add_tile)),
            color = color,
            letterSpacing = LocalLook.current.letterSpacing,
            modifier = Modifier.padding(16.dp),
        )
    }
}

/**
 * Widget cards keep soft corners in every look, close to most phone makers' own widgets; the square
 * Industrial corners suit menus and sheets but made widgets look cut out.
 */
internal val WIDGET_SHAPE = RoundedCornerShape(20.dp)

private val DOTS_HEIGHT = 17.dp

/** The menu's first group, about the widget itself. One still [toSetUp] can be set up or replaced, not configured. */
private fun ownItems(
    repository: WidgetRepository,
    id: Int,
    toSetUp: String?,
    onAdd: (AddTarget) -> Unit,
    onSettings: (Int) -> Unit,
    onSetUp: (Int) -> Unit,
): List<WidgetMenuItem> =
    if (toSetUp == null) {
        listOfNotNull(replaceItem(repository, id, onAdd), settingsItem(repository, id, onSettings))
    } else {
        listOfNotNull(
            if (repository.installed(toSetUp) != null) WidgetMenuItem(R.string.widget_set_up) { onSetUp(id) } else null,
            WidgetMenuItem(R.string.widget_replace) { onAdd(AddTarget.Replace(id)) },
        )
    }

/** For a widget whose app is gone: pick another widget to take its place. */
private fun replaceItem(repository: WidgetRepository, id: Int, onAdd: (AddTarget) -> Unit): WidgetMenuItem? =
    if (repository.info(id) == null) WidgetMenuItem(R.string.widget_replace) { onAdd(AddTarget.Replace(id)) } else null

/**
 * The widget's own settings screen, when it has one. This is where widgets such as Samsung's
 * offer background transparency and colour, so several widgets can be made to match.
 */
private fun settingsItem(repository: WidgetRepository, id: Int, onSettings: (Int) -> Unit): WidgetMenuItem? =
    repository.info(id)?.let(repository::settingsActivity)?.let { WidgetMenuItem(R.string.widget_settings) { onSettings(id) } }

private val RowHeight.label: Int
    get() = when (this) {
        RowHeight.Short -> R.string.widget_height_short
        RowHeight.Medium -> R.string.widget_height_medium
        RowHeight.Tall -> R.string.widget_height_tall
    }

private val CellWidth.label: Int
    get() = when (this) {
        CellWidth.Narrow -> R.string.widget_width_narrow
        CellWidth.Half -> R.string.widget_width_half
        CellWidth.Wide -> R.string.widget_width_wide
    }
