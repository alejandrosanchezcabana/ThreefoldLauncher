package app.threefoldlauncher.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.threefoldlauncher.style.LocalLook

/**
 * The launcher's switch (#185), in place of Material's, whose filled red pill breaks the one-red-mark
 * rule. A 1dp ink outline around an empty track and an ink thumb that slides to the end when on,
 * with one 5dp red dot in the track it leaves (the control's one red mark). Near-square in the looks
 * with square corners (Industrial), round in the others.
 *
 * Like Material's, a null [onCheckedChange] draws the switch alone, for a row that is itself
 * toggleable (with `Role.Switch`) and carries the semantics. Otherwise the switch is toggleable on its
 * own, with a 48dp touch target.
 */
@Composable
fun IndustrialSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier) {
    val square = LocalLook.current.squareCorners
    val trackShape: Shape = if (square) RoundedCornerShape(2.dp) else RoundedCornerShape(50)
    val thumbShape: Shape = if (square) RoundedCornerShape(2.dp) else CircleShape
    val ink = MaterialTheme.colorScheme.onSurface
    // Critically damped, so the thumb settles without overshoot (DESIGN.md § Motion and feedback).
    val thumbStart by animateDpAsState(
        targetValue = if (checked) TRACK_WIDTH - THUMB - INSET * 2 else 0.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "thumb",
    )
    val interactive = if (onCheckedChange != null) {
        // Laid out at least 48dp square. minimumInteractiveComponentSize left the switch's node 36dp
        // wide (IndustrialSwitchTest), so the size is set outright.
        Modifier
            .sizeIn(minWidth = MIN_TARGET, minHeight = MIN_TARGET)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
    } else {
        Modifier
    }
    Box(modifier.then(interactive), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(TRACK_WIDTH, TRACK_HEIGHT)
                .border(1.dp, ink.copy(alpha = QUIET_ALPHA), trackShape)
                .padding(INSET),
        ) {
            if (checked) {
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = (TRACK_WIDTH - THUMB - INSET * 2 - DOT) / 2)
                        .size(DOT)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
            }
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = thumbStart)
                    .size(THUMB)
                    .background(ink, thumbShape),
            )
        }
    }
}

private val TRACK_WIDTH = 36.dp
private val TRACK_HEIGHT = 20.dp

/** Space between the outline and the thumb. */
private val INSET = 4.dp
private val THUMB = TRACK_HEIGHT - INSET * 2
private val DOT = 5.dp
