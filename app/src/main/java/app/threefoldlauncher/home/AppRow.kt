package app.threefoldlauncher.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.staticCompositionLocalOf
import app.threefoldlauncher.notifications.NotifiedApp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import app.threefoldlauncher.R
import app.threefoldlauncher.apps.AppIcon
import app.threefoldlauncher.apps.AppInfo
import app.threefoldlauncher.apps.AppShortcut
import app.threefoldlauncher.apps.IconCache
import app.threefoldlauncher.apps.IconSource
import app.threefoldlauncher.style.IconStyle
import app.threefoldlauncher.style.LocalLook
import app.threefoldlauncher.style.Look
import app.threefoldlauncher.style.cased
import app.threefoldlauncher.tags.AppTags
import app.threefoldlauncher.ui.LookMenu
import app.threefoldlauncher.ui.MenuContent
import app.threefoldlauncher.ui.MenuEntry
import app.threefoldlauncher.ui.ROW_MENU_OFFSET
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Apps that should show a notification dot; empty without notification access. */
val LocalNotifiedApps = staticCompositionLocalOf { emptySet<NotifiedApp>() }

/** Actions offered in an app's long-press menu. Null entries are hidden. */
data class AppActions(
    val onLaunch: (AppInfo) -> Unit,
    /** Opens the sheet that puts the app in Always or in scenes. */
    val onFavorites: (AppInfo) -> Unit,
    /** Opens the sheet that picks the app's tags. */
    val onTags: (AppInfo) -> Unit,
    val onAppInfo: (AppInfo) -> Unit,
    val onUninstall: ((AppInfo) -> Unit)?,
    /** The app's shortcuts, shown at the top of its menu. */
    val shortcuts: (suspend (AppInfo) -> List<AppShortcut>)? = null,
    val onShortcut: ((AppShortcut) -> Unit)? = null,
    val onMove: ((AppInfo, Int) -> Unit)? = null,
    /** Opens the apps of the tag with this name, from a tag chip. */
    val onOpenTag: ((String) -> Unit)? = null,
    /** Told when the menu opens, before it takes focus, and when it closes or its row goes. */
    val onMenu: ((Boolean) -> Unit)? = null,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppRow(
    app: AppInfo,
    icons: IconCache,
    actions: AppActions,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    canUninstall: Boolean = false,
    canMoveUp: Boolean = true,
    canMoveDown: Boolean = true,
    /** Tags shown as chips at the row's end, as many as fit. */
    tags: List<String> = emptyList(),
    /** Whether the search field's Enter opens this row; see [enterMark]. */
    onEnter: Boolean = false,
) {
    var menuOpen by remember { mutableStateOf(false) }
    // Keyed by the stable app key: AppInfo objects are rebuilt on every app-list refresh.
    var shortcuts by remember(app.key) { mutableStateOf(emptyList<AppShortcut>()) }
    val scope = rememberCoroutineScope()
    var pendingMenu by remember { mutableStateOf<Job?>(null) }
    val look = LocalLook.current
    val locale = LocalConfiguration.current.locales[0]
    val onMenu by rememberUpdatedState(actions.onMenu)
    if (menuOpen) {
        DisposableEffect(Unit) {
            onMenu?.invoke(true)
            onDispose { onMenu?.invoke(false) }
        }
    }

    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .enterMark(onEnter)
                .combinedClickable(
                    onClick = {
                        // A tap wins over a long-press menu still waiting for its shortcuts.
                        pendingMenu?.cancel()
                        actions.onLaunch(app)
                    },
                    // combinedClickable already vibrates on long-press.
                    onLongClick = {
                        // Shortcuts load before the menu opens, so it opens at its final size and no item
                        // moves under a finger. Fresh each time: apps change their shortcuts. A slow load
                        // opens the menu without them rather than keeping the finger waiting.
                        pendingMenu?.cancel()
                        pendingMenu = scope.launch {
                            // Loaded in its own job: the binder calls don't stop when cancelled, but awaiting
                            // them does, so the timeout really bounds the wait.
                            val loading = scope.async { actions.shortcuts?.invoke(app).orEmpty() }
                            try {
                                shortcuts = withTimeoutOrNull(SHORTCUTS_TIMEOUT_MS) { loading.await() }.orEmpty()
                                menuOpen = true
                            } finally {
                                // Timed out, or this press was superseded: let the load stop at its next check.
                                loading.cancel()
                            }
                        }
                    },
                )
                .padding(horizontal = 24.dp, vertical = look.rowPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (look.showIcons) {
                AppIcon(app, icons, look.iconSize, mono = look.icons == IconStyle.Mono)
                Spacer(Modifier.width(16.dp))
            }
            LabelAndTags(
                label = if (look.uppercase) app.label.uppercase(locale) else app.label,
                tags = tags,
                fontSize = fontSize,
                notified = NotifiedApp(app.packageName, app.user) in LocalNotifiedApps.current,
                dotColor = glyphColor(onEnter),
                onTag = actions.onOpenTag,
                onMore = { actions.onTags(app) },
                modifier = Modifier.weight(1f),
            )
        }

        LookMenu(menuOpen, onDismissRequest = { menuOpen = false }, offset = ROW_MENU_OFFSET) {
            val onShortcut = actions.onShortcut
            val move = actions.onMove
            val uninstall = actions.onUninstall
            MenuContent(
                groups = listOf(
                    if (onShortcut != null) shortcuts.map { shortcutEntry(it, look) { onShortcut(it) } } else emptyList(),
                    listOfNotNull(
                        MenuEntry(stringResource(R.string.menu_favorites)) { actions.onFavorites(app) },
                        MenuEntry(stringResource(R.string.menu_tags)) { actions.onTags(app) },
                        if (move != null && canMoveUp) MenuEntry(stringResource(R.string.menu_move_up)) { move(app, -1) } else null,
                        if (move != null && canMoveDown) MenuEntry(stringResource(R.string.menu_move_down)) { move(app, 1) } else null,
                    ),
                    listOf(MenuEntry(stringResource(R.string.menu_app_info)) { actions.onAppInfo(app) }),
                ),
                destructive = if (uninstall != null && canUninstall) {
                    MenuEntry(stringResource(R.string.menu_uninstall)) { uninstall(app) }
                } else {
                    null
                },
            )
        }
    }
}

/** A shortcut: the app's own label, with its icon per the icon setting. */
private fun shortcutEntry(shortcut: AppShortcut, look: Look, onClick: () -> Unit): MenuEntry {
    val icon = shortcut.icon
    return MenuEntry(
        label = shortcut.label,
        icon = if (icon != null && look.showIcons) {
            {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    modifier = Modifier.size(SHORTCUT_ICON_SIZE),
                    colorFilter = if (look.icons == IconStyle.Mono) GREYSCALE else null,
                )
            }
        } else {
            null
        },
        singleLine = true,
        onClick = onClick,
    )
}

/**
 * The app's label and the notification dot on the left, its tags as chips at the right end, on one
 * line. The label keeps its full width while it can: the tags that don't fit beside it collapse into
 * "+N". Only when even the first tag (and its "+N") doesn't fit does the label give way, so a tag
 * always shows. The dot never gives way. Tapping a chip calls [onTag] with its tag, and "+N" calls
 * [onMore]; without [onTag] the chips aren't tappable.
 */
@Composable
private fun LabelAndTags(
    label: String,
    tags: List<String>,
    fontSize: TextUnit,
    notified: Boolean,
    dotColor: Color,
    onTag: ((String) -> Unit)?,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val look = LocalLook.current
    val content = LocalContentColor.current
    val chipSize = fontSize * TAG_CHIP_SCALE
    val chipTexts = tags.map { "#" + cased(it) }
    SubcomposeLayout(modifier) { constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val maxWidth = constraints.maxWidth
        val lead = TAG_LEAD.roundToPx()
        val gap = TAG_GAP.roundToPx()

        val dot = if (notified) {
            // The accent marks something live: here, an unread notification.
            subcompose("dot") { Box(Modifier.size(NOTIFICATION_DOT).background(dotColor, CircleShape)) }.single().measure(loose)
        } else {
            null
        }
        val dotWidth = dot?.let { lead + it.width } ?: 0
        val chips = chipTexts.mapIndexed { i, text ->
            subcompose("tag$i") {
                TagChip(text, chipSize, content, onClick = onTag?.let { open -> { open(tags[i]) } })
            }.single().measure(loose)
        }
        val mores = HashMap<Int, Placeable>()
        fun more(hidden: Int): Placeable = mores.getOrPut(hidden) {
            subcompose("more$hidden") {
                Text(
                    text = "+$hidden",
                    fontSize = chipSize,
                    letterSpacing = look.letterSpacing,
                    color = content.copy(alpha = 0.6f),
                    maxLines = 1,
                    modifier = if (onTag != null) Modifier.clickable(onClick = onMore).padding(horizontal = 2.dp) else Modifier,
                )
            }.single().measure(loose)
        }

        val n = chips.size
        val leastTags = if (n == 0) 0 else lead + chips[0].width + if (n > 1) gap + more(n - 1).width else 0
        val text = subcompose("label") {
            Text(
                text = label,
                fontSize = fontSize,
                fontWeight = look.labelWeight,
                letterSpacing = look.letterSpacing,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }.single().measure(loose.copy(maxWidth = (maxWidth - dotWidth - leastTags).coerceAtLeast(0)))
        val shown = AppTags.fit(chips.map { it.width }, { more(it).width }, maxWidth - dotWidth - text.width - lead, gap)

        // Each item with the space before it: the label and dot from the start, the tags from the end.
        val start = buildList {
            add(text to 0)
            dot?.let { add(it to lead) }
        }
        val end = buildList {
            chips.take(shown).forEachIndexed { i, chip -> add(chip to if (i == 0) lead else gap) }
            if (shown < n) add(more(n - shown) to gap)
        }
        val all = start + end
        // With tags, the row takes the full width so they sit at its end.
        val width = if (end.isEmpty()) all.sumOf { (p, before) -> before + p.width }.coerceIn(constraints.minWidth, maxWidth) else maxWidth
        val height = all.maxOf { it.first.height }.coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            var x = 0
            start.forEach { (p, before) ->
                x += before
                p.placeRelative(x, (height - p.height) / 2)
                x += p.width
            }
            x = width - end.sumOf { (p, before) -> before + p.width }
            end.forEach { (p, before) ->
                x += before
                p.placeRelative(x, (height - p.height) / 2)
                x += p.width
            }
        }
    }
}

/** One tag as a small outlined chip, capped so one long tag can't take the row. */
@Composable
private fun TagChip(text: String, fontSize: TextUnit, content: Color, onClick: (() -> Unit)?) {
    Text(
        text = text,
        fontSize = fontSize,
        letterSpacing = LocalLook.current.letterSpacing,
        color = content.copy(alpha = 0.75f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .widthIn(max = TAG_CHIP_MAX_WIDTH)
            .clip(TAG_CHIP_SHAPE)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .border(1.dp, content.copy(alpha = 0.4f), TAG_CHIP_SHAPE)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

private const val TAG_CHIP_SCALE = 0.65f
private val TAG_CHIP_MAX_WIDTH = 112.dp
private val TAG_CHIP_SHAPE = RoundedCornerShape(2.dp)
private val TAG_LEAD = 10.dp
private val TAG_GAP = 6.dp
private val SHORTCUT_ICON_SIZE = 20.dp
private val NOTIFICATION_DOT = 6.dp
private const val SHORTCUTS_TIMEOUT_MS = 300L

/** [app]'s icon at [iconSize]: in colour, or with [mono] its one-colour shape in the content colour. */
@Composable
fun AppIcon(app: IconSource, icons: IconCache, iconSize: Dp, mono: Boolean) {
    // A fresh state per app and mode, so the other mode's icon is never drawn under this mode's filter.
    val icon: AppIcon? = key(app, mono) {
        produceState(icons.peek(app, mono)) { value = icons.load(app, mono) }.value
    }
    val size = Modifier.size(iconSize)
    val tint = LocalContentColor.current
    icon?.let {
        val filter = if (it.mask) ColorFilter.tint(tint) else null
        Box(size) {
            Image(bitmap = it.bitmap, contentDescription = null, modifier = size, colorFilter = filter)
            it.badge?.let { badge -> Image(bitmap = badge, contentDescription = null, modifier = size) }
        }
    } ?: Spacer(size)
}

private val GREYSCALE = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** A tag in the list: opens its apps on tap; long-press to remove it from every app. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TagRow(
    tag: ListEntry.Tag,
    fontSize: TextUnit,
    onOpen: (ListEntry.Tag) -> Unit,
    onDelete: (ListEntry.Tag) -> Unit,
    modifier: Modifier = Modifier,
    onEnter: Boolean = false,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val look = LocalLook.current
    val faded = LocalContentColor.current.copy(alpha = 0.6f)
    Box(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .enterMark(onEnter)
                .combinedClickable(onClick = { onOpen(tag) }, onLongClick = { menuOpen = true })
                .padding(horizontal = 24.dp, vertical = look.rowPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Where an app has its icon, so tags line up with apps but read as something else.
            Box(
                modifier = if (look.showIcons) Modifier.size(look.iconSize) else Modifier,
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "#", fontSize = fontSize, fontWeight = look.labelWeight, color = glyphColor(onEnter))
            }
            Spacer(Modifier.width(if (look.showIcons) 16.dp else 8.dp))
            Text(
                text = cased(tag.name),
                fontSize = fontSize,
                fontWeight = look.labelWeight,
                letterSpacing = look.letterSpacing,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(10.dp))
            Text(text = tag.apps.size.toString(), fontSize = fontSize * 0.7f, color = faded)
        }
        LookMenu(menuOpen, onDismissRequest = { menuOpen = false }, offset = ROW_MENU_OFFSET) {
            MenuContent(emptyList(), destructive = MenuEntry(stringResource(R.string.menu_delete_tag)) { onDelete(tag) })
        }
    }
}

/** Sends the search text to the default browser. Laid out like [TagRow], so it lines up with apps. */
@Composable
fun WebSearchRow(query: String, onSearch: () -> Unit, modifier: Modifier = Modifier, onEnter: Boolean = false) {
    val look = LocalLook.current
    val faded = LocalContentColor.current.copy(alpha = 0.7f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .enterMark(onEnter)
            .clickable(onClick = onSearch)
            .padding(horizontal = 24.dp, vertical = look.rowPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = if (look.showIcons) Modifier.size(look.iconSize) else Modifier,
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "↗", fontSize = look.listSize, color = glyphColor(onEnter))
        }
        Spacer(Modifier.width(if (look.showIcons) 16.dp else 8.dp))
        Text(
            text = cased(stringResource(R.string.search_web, query)),
            fontSize = look.listSize,
            letterSpacing = look.letterSpacing,
            color = faded,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A tag's #, the web row's ↗ or an app's notification dot: red, or ink on a row that has the red [enterMark], so each row has one red mark. */
@Composable
private fun glyphColor(onEnter: Boolean): Color =
    if (onEnter) LocalContentColor.current else MaterialTheme.colorScheme.primary

/**
 * Marks the row that Enter in the search field opens, when [on]: a red tick in the margin before it, and
 * the same in words for TalkBack (#195).
 */
@Composable
private fun Modifier.enterMark(on: Boolean): Modifier {
    if (!on) return this
    val description = stringResource(R.string.search_enter)
    val color = MaterialTheme.colorScheme.primary
    return semantics { stateDescription = description }
        .drawBehind {
            val tick = Size(ENTER_TICK_WIDTH.toPx(), ENTER_TICK_HEIGHT.toPx())
            // Centred in the row's 24dp margin, on the right in right-to-left layouts.
            val middle = ENTER_TICK_CENTER.toPx()
            val x = if (layoutDirection == LayoutDirection.Rtl) size.width - middle else middle
            drawRect(color, Offset(x - tick.width / 2, (size.height - tick.height) / 2), tick)
        }
}

private val ENTER_TICK_WIDTH = 2.dp
private val ENTER_TICK_HEIGHT = 16.dp
private val ENTER_TICK_CENTER = 12.dp
