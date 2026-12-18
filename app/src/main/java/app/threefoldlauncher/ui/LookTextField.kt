package app.threefoldlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.threefoldlauncher.style.LocalLook
import app.threefoldlauncher.style.SearchStyle
import app.threefoldlauncher.style.cased

/**
 * The one text field, drawn in the current look's search style (DESIGN.md § Shape and line): a
 * tinted pill, an underline, or an underline with end ticks. An optional [label] sits above it as
 * a small caption, [hint] shows inside while it's empty, and [error] is a line of prose below it,
 * in ink. The line (or the pill's outline, when [outlinePill]) turns red only while the field has
 * focus, when [accentOnFocus] is set.
 *
 * The IME action submits through [onSubmit]; [trailing] (an Add, say) sits at the end of the field.
 */
@Composable
fun LookTextField(
    state: TextFieldState,
    onSubmit: (() -> Unit)?,
    modifier: Modifier = Modifier,
    label: String? = null,
    hint: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Done,
    keyboardType: KeyboardType = KeyboardType.Text,
    pillColor: Color = LocalContentColor.current.copy(alpha = PILL_ALPHA),
    accentOnFocus: Boolean = true,
    outlinePill: Boolean = true,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val color = LocalContentColor.current
    // Disabled text, caption and hint are ink at DISABLED_ALPHA itself, not faded again on top of
    // their own alphas, so they stay at least 3:1 (#198).
    val ink = if (enabled) color else color.copy(alpha = DISABLED_ALPHA)
    fun faded(alpha: Float) = if (enabled) color.copy(alpha = alpha) else ink
    val look = LocalLook.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // A disabled field's edge and tint fade well below the enabled ones (no contrast floor applies to an
    // inactive control's edge), so the field reads as off even when it's empty and its text is readable.
    val lineColor = when {
        !enabled -> color.copy(alpha = DISABLED_LINE_ALPHA)
        focused && accentOnFocus -> MaterialTheme.colorScheme.primary
        else -> color.copy(alpha = LINE_ALPHA)
    }
    val pill = if (enabled) pillColor else pillColor.copy(alpha = pillColor.alpha / 2)
    BasicTextField(
        state = state,
        enabled = enabled,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = TextStyle(color = ink, fontSize = TEXT_SIZE, fontFamily = look.fontFamily),
        cursorBrush = SolidColor(color),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        onKeyboardAction = onSubmit?.let { submit -> KeyboardActionHandler { submit() } },
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .semantics { if (error != null) error(error) },
        decorator = TextFieldDecorator { inner ->
            // The vertical margin sits inside the decoration box so taps there still focus the
            // field: the visible field is 48dp, and the touch target taller still.
            val shape = Modifier
                .fillMaxWidth()
                .let {
                    when (look.search) {
                        SearchStyle.Pill -> it.background(pill, PILL_SHAPE).let { pill ->
                            // A tint alone is too faint an edge on a sheet: outline it like the line styles.
                            if (outlinePill) pill.border(1.dp, lineColor, PILL_SHAPE) else pill
                        }
                        SearchStyle.Line, SearchStyle.Ticks -> it.drawBehind {
                            val stroke = 1.dp.toPx()
                            val y = size.height - stroke
                            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), stroke)
                            if (look.search == SearchStyle.Ticks) {
                                val tick = 6.dp.toPx()
                                drawLine(lineColor, Offset(stroke / 2, y - tick), Offset(stroke / 2, y), stroke)
                                drawLine(lineColor, Offset(size.width - stroke / 2, y - tick), Offset(size.width - stroke / 2, y), stroke)
                            }
                        }
                    }
                }
                .heightIn(min = 48.dp)
                .padding(start = TEXT_INSET, end = if (trailing != null) 4.dp else TEXT_INSET)
            Column(Modifier.padding(vertical = 10.dp)) {
                if (label != null) {
                    Text(
                        text = cased(label),
                        color = faded(CAPTION_ALPHA),
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = look.letterSpacing,
                        modifier = Modifier.padding(start = TEXT_INSET, bottom = 2.dp),
                    )
                }
                Row(modifier = shape, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        if (hint != null && state.text.isEmpty()) {
                            Text(
                                text = cased(hint),
                                color = faded(HINT_ALPHA),
                                fontSize = TEXT_SIZE,
                                letterSpacing = look.letterSpacing,
                            )
                        }
                        inner()
                    }
                    trailing?.invoke(this)
                }
                if (error != null) {
                    // Prose, in ink: red is kept for live, selected and actionable (#220).
                    Text(
                        text = error,
                        color = color,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = look.proseFamily,
                        modifier = Modifier.padding(start = TEXT_INSET, top = 4.dp),
                    )
                }
            }
        },
    )
}

private val TEXT_SIZE = 18.sp
private val PILL_SHAPE = RoundedCornerShape(24.dp)
private val TEXT_INSET = 20.dp
private const val LINE_ALPHA = 0.5f
private const val DISABLED_LINE_ALPHA = 0.2f
private const val HINT_ALPHA = 0.6f
private const val CAPTION_ALPHA = 0.6f
/** The pill's tint off the wallpaper, in a sheet or dialog. */
internal const val PILL_ALPHA = 0.08f
