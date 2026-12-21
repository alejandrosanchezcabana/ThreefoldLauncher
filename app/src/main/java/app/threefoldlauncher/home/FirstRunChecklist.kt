package app.threefoldlauncher.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.threefoldlauncher.R
import app.threefoldlauncher.style.LocalLook
import app.threefoldlauncher.ui.theme.Inked

/** The first-run tips as a checklist: each line ticks off once it's in [done]. Prose, so never cased. */
@Composable
fun FirstRunChecklist(done: Set<FirstRunStep>, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FirstRunStep.entries.forEach { step -> Inked { ChecklistLine(step, step in done) } }
    }
}

@Composable
private fun ChecklistLine(step: FirstRunStep, done: Boolean) {
    val color = LocalContentColor.current.copy(alpha = if (done) 0.6f else 0.85f)
    val state = stringResource(if (done) R.string.first_run_done else R.string.first_run_to_do)
    Row(
        Modifier.semantics(mergeDescendants = true) { stateDescription = state },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TickBox(done, color)
        Text(
            text = stringResource(step.label),
            color = color,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = LocalLook.current.proseFamily,
        )
    }
}

/** A hairline box, ticked when [done]. In ink, not red: it reports a state, and there are several of them. */
@Composable
private fun TickBox(done: Boolean, color: Color) {
    // In sp, so it grows with the text beside it.
    val side = with(LocalDensity.current) { 14.sp.toDp() }
    Canvas(Modifier.size(side)) {
        val stroke = 1.dp.toPx()
        drawRoundRect(
            color,
            topLeft = Offset(stroke / 2, stroke / 2),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(stroke),
        )
        if (done) {
            val corner = Offset(size.width * .43f, size.height * .7f)
            drawLine(color, Offset(size.width * .25f, size.height * .52f), corner, stroke * 1.5f, StrokeCap.Round)
            drawLine(color, corner, Offset(size.width * .75f, size.height * .3f), stroke * 1.5f, StrokeCap.Round)
        }
    }
}
