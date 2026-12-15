package app.threefoldlauncher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.threefoldlauncher.R

/*
 * Button roles (DESIGN.md § Colour). Red is a signal, so it marks one thing per screen:
 * - Primary: the screen's one main action, `primary` (red).
 * - Quiet: navigation (Back, ‹ Scenes), secondary actions (Add time, Cancel) and a Delete that
 *   still asks first. Ink at 85%.
 * - Destructive: the confirm button of a dialog that deletes or replaces something. `error` (red),
 *   and only inside that dialog.
 * A disabled button of any role is ink at [DISABLED_ALPHA], readable but plainly not the live colour
 * (Material's own 38% is too faint, #198). Every button has a 48dp touch target.
 */

/** The screen's one main action: `primary` (red), ink at [DISABLED_ALPHA] while disabled. */
@Composable
fun PrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = TextButton(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    colors = ButtonDefaults.textButtonColors(disabledContentColor = disabledInk()),
    content = content,
)

/** Navigation or a secondary action: the ink colour at 85%, never red. */
@Composable
fun QuietButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = TextButton(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    // The scheme's ink, not the ambient content colour: AlertDialog gives its button row `primary`.
    colors = ButtonDefaults.textButtonColors(
        contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = QUIET_ALPHA),
        disabledContentColor = disabledInk(),
    ),
    content = content,
)

/** The confirm button of a dialog that deletes or replaces something: the error role. */
@Composable
fun DestructiveButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) = TextButton(
    onClick = onClick,
    modifier = modifier,
    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
    content = content,
)

/** The ⋯ handle that opens a row's menu: a quiet glyph in a 48dp square, read as "More options". */
@Composable
fun MoreButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.menu_more)
    Box(
        modifier
            .size(MIN_TARGET)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text("⋯", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha = QUIET_ALPHA))
    }
}

@Composable
private fun disabledInk() = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)

/** Ink share of a quiet button's label. */
const val QUIET_ALPHA = .85f

/** Ink share of a disabled control (a button's label, a text field): at least 3:1 on the sheet and dialog surfaces. */
const val DISABLED_ALPHA = .6f

/** The smallest touch target for any action. */
val MIN_TARGET = 48.dp
