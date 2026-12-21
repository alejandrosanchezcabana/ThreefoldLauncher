package app.threefoldlauncher.widgets

import kotlin.math.ceil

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

        /** Android's own sizing rule for those widgets: n cells are 70n − 30 dp. */
        private fun cells(dp: Float): Int = ceil((dp + 30) / 70).toInt().coerceAtLeast(1)
    }
}
