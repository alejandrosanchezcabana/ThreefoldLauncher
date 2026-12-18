package app.threefoldlauncher.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import app.threefoldlauncher.style.LocalLook
import app.threefoldlauncher.style.cased

/**
 * A note in sentence case and the look's prose typeface; a [status] line (one that only reports a
 * state) is cased and set like a label.
 */
@Composable
fun Note(text: String, status: Boolean = false) {
    val look = LocalLook.current
    Text(
        text = if (status) cased(text) else text,
        style = MaterialTheme.typography.bodySmall,
        fontFamily = if (status) look.fontFamily else look.proseFamily,
        letterSpacing = if (status) look.letterSpacing else TextUnit.Unspecified,
        color = LocalContentColor.current.copy(alpha = 0.6f),
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
    )
}
