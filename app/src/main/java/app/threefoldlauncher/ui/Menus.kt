package app.threefoldlauncher.ui

import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.threefoldlauncher.style.LocalLook
import app.threefoldlauncher.style.cased

/**
 * One entry of a [LookMenu]. [label] is cased by the menu; [icon] sits before it. [singleLine] cuts a label
 * the launcher doesn't write itself (an app's shortcut) to one line; the others wrap.
 */
class MenuEntry(
    val label: String,
    val icon: (@Composable () -> Unit)? = null,
    val singleLine: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * What a [LookMenu] shows: [groups] of related entries, with a hairline between them, then [destructive]
 * (remove, delete, uninstall) last, always behind a hairline of its own. Empty groups leave no hairline.
 */
class MenuContent(groups: List<List<MenuEntry>>, destructive: MenuEntry? = null) {
    val groups: List<List<MenuEntry>> = (groups + listOf(listOfNotNull(destructive))).filter { it.isNotEmpty() }
}

/**
 * Every long-press and ⋯ menu in the launcher (#188): the brand surface with a 1dp hairline edge, so it
 * doesn't melt into a dark wallpaper, and no shadow. It opens under (or over) the box it's in; a full-width
 * row passes [ROW_MENU_OFFSET] so the menu lines up with the row's content. Picking an entry closes it.
 *
 * It follows the predictive back gesture ([BackShrink]), which Material's own menu doesn't.
 */
@Composable
fun LookMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    offset: DpOffset = DpOffset.Zero,
    content: @Composable () -> MenuContent,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val shape = MenuDefaults.shape
    val back = remember { BackShrink() }
    LaunchedEffect(expanded) { if (expanded) back.reset() }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        // The surface is drawn here, not by DropdownMenu, so the edge shrinks with the content.
        modifier = Modifier
            .graphicsLayer {
                scaleX = back.scale
                scaleY = back.scale
            }
            .testTag(TestTags.MENU)
            .background(MenuDefaults.containerColor, shape)
            .border(1.dp, ink.copy(alpha = EDGE_ALPHA), shape),
        offset = offset,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        containerColor = Color.Transparent,
        shape = shape,
    ) {
        back.Follow(enabled = expanded, onBack = onDismissRequest)
        CloseOnLiftOutside(onDismissRequest)
        content().groups.forEachIndexed { index, group ->
            if (index > 0) {
                HorizontalDivider(Modifier.testTag(TestTags.MENU_DIVIDER), thickness = 1.dp, color = ink.copy(alpha = DIVIDER_ALPHA))
            }
            group.forEach { entry ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = cased(entry.label),
                            letterSpacing = LocalLook.current.letterSpacing,
                            maxLines = if (entry.singleLine) 1 else Int.MAX_VALUE,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = entry.icon,
                    onClick = {
                        onDismissRequest()
                        entry.onClick()
                    },
                )
            }
        }
    }
}

/** Lines a full-width row's menu up with the row's content, past its 24dp side padding. */
val ROW_MENU_OFFSET = DpOffset(24.dp, 0.dp)

private const val EDGE_ALPHA = .5f
/**
 * Material closes a menu the moment a finger lands outside it, and that's where the back gesture starts, so the
 * menu was gone before it could follow the gesture. This closes it when the finger lifts instead. A back gesture
 * takes the touch away first (a cancel), and leaves the menu to [BackShrink].
 */
@Composable
private fun CloseOnLiftOutside(onDismissRequest: () -> Unit) {
    val dismiss by rememberUpdatedState(onDismissRequest)
    // The menu's own window, where Material looks for touches outside it.
    val window = LocalView.current.rootView
    DisposableEffect(window) {
        var outside = false
        window.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> outside = event.isOutside(view)
                MotionEvent.ACTION_UP -> if (outside) {
                    outside = false
                    view.performClick()
                    dismiss()
                    return@setOnTouchListener true
                }
                MotionEvent.ACTION_CANCEL -> if (outside) {
                    outside = false
                    return@setOnTouchListener true
                }
            }
            outside
        }
        onDispose { window.setOnTouchListener(null) }
    }
}

private fun MotionEvent.isOutside(view: View) = x < 0 || y < 0 || x >= view.width || y >= view.height

private const val DIVIDER_ALPHA = .18f
