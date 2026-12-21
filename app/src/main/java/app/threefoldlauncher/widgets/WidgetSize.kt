package app.threefoldlauncher.widgets

import kotlin.math.ceil
import kotlin.math.roundToInt

/** A widget's default size in home-screen cells, as the picker shows it. No Android types. */
data class WidgetSize(val columns: Int, val rows: Int) {

    override fun toString() = "$columns×$rows"

    companion object {
        /**
         * The cells the widget asks for ([targetColumns] × [targetRows], 0 when it doesn't say), or else as
         * many as its smallest size in dp takes. Widgets from before Android 12 only give that.
         */
        fun of(targetColumns: Int, targetRows: Int, minWidthDp: Float, minHeightDp: Float) =
            if (targetColumns > 0 && targetRows > 0) {
                WidgetSize(targetColumns, targetRows)
            } else {
                WidgetSize(cells(minWidthDp), cells(minHeightDp))
            }

        /**
         * Android's own sizing rule for those widgets: n cells are 70n − 30 dp. Rounded first: the size comes in
         * whole pixels, so 110dp can read as 110.1dp, which would take a cell more.
         */
        private fun cells(dp: Float): Int = ceil((dp.roundToInt() + 30) / 70f).toInt().coerceAtLeast(1)
    }
}
