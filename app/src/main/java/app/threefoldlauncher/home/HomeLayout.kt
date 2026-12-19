package app.threefoldlauncher.home

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How Main is laid out, by the window's size class (Android's standard breakpoints). By the window, not
 * the device: a phone on its side can be [Expanded], and a tablet's split window [Compact].
 */
enum class HomeLayout {
    /** A phone upright: one column across the window. */
    Compact,

    /** A foldable or a tablet upright: the same column, at most [COLUMN_MAX] wide, centred with its rail. */
    Medium,

    /**
     * Two panes: clock and widgets at the start; favorites, the list, the rail and search at the end. Also for a
     * medium width that's short, where a clock and widgets on top would leave the favorites no room.
     */
    Expanded,
    ;

    companion object {
        /** The widest one column gets. Two panes are at most twice this, so a very wide window keeps them together. */
        val COLUMN_MAX = 560.dp

        private val MEDIUM_FROM = 600.dp
        private val EXPANDED_FROM = 840.dp
        private val SHORT_UNDER = 480.dp

        fun of(width: Dp, height: Dp): HomeLayout = when {
            width >= EXPANDED_FROM -> Expanded
            width >= MEDIUM_FROM && height < SHORT_UNDER -> Expanded
            width >= MEDIUM_FROM -> Medium
            else -> Compact
        }
    }
}
