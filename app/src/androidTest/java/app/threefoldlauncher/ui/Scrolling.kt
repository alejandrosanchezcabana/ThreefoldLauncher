package app.threefoldlauncher.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.onAncestors
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction

/**
 * Brings a node of a sideways row on screen when the row itself sits in a column that scrolls.
 * performScrollTo only moves the nearest one, the row, so on a small screen (CI's is 320×640dp) the
 * node can stay below the fold, where a click misses it.
 */
fun SemanticsNodeInteraction.performScrollToInColumn(): SemanticsNodeInteraction {
    performScrollTo()
    val column = onAncestors().filterToOne(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
    val node = fetchSemanticsNode()
    val view = column.fetchSemanticsNode()
    val fromMiddle = node.positionInRoot.y + node.size.height / 2f - (view.positionInRoot.y + view.size.height / 2f)
    // Only what the column can take: the rest would go on to drag the sheet it's in, and leave it there.
    val range = view.config[SemanticsProperties.VerticalScrollAxisRange]
    val offset = range.value()
    val delta = fromMiddle.coerceIn(-offset, range.maxValue() - offset)
    if (delta != 0f) column.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, delta) }
    return this
}
