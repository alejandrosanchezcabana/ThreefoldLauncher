package app.threefoldlauncher.widgets

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** A widget in a settings file: its [provider] ("<user serial>/<flattened component>", like an app key) and the [id] it had. */
data class SavedWidget(val id: Int, val provider: String)

/** A cell of Main's widget row in a settings file. */
data class SavedCell(val width: CellWidth, val widgets: List<SavedWidget>)

/** Which widgets sit where, by provider instead of by id, since ids only mean something to the install that made them. */
data class SavedWidgets(
    val row: List<SavedCell> = emptyList(),
    val height: RowHeight = RowHeight.Tall,
    val page: List<SavedWidget> = emptyList(),
    val extraPages: List<List<SavedWidget>> = emptyList(),
) {
    /** Every widget, in the order [toLayout] takes their ids. */
    val all: List<SavedWidget> get() = row.flatMap { it.widgets } + page + extraPages.flatten()

    /** The layout with [ids] in place of [all]'s widgets, one for one. */
    fun toLayout(ids: List<Int>): WidgetLayout {
        require(ids.size == all.size) { "${ids.size} ids for ${all.size} widgets" }
        val next = ids.iterator()
        fun List<SavedWidget>.ids() = map { next.next() }
        val cells = row.map { it.widgets.ids() }
        return WidgetLayout(
            row = cells,
            page = page.ids(),
            widths = cells.zip(row).associate { (cell, saved) -> cell.first() to saved.width },
            height = height,
            extraPages = extraPages.map { it.ids() },
        )
    }

    /**
     * For each of [all], the placed widget in [placed] (id to provider) that can stand for it, keeping its own
     * settings, or null when a new one is needed. The very same widget first, then any other of the same provider.
     */
    fun reuse(placed: Map<Int, String>): List<Int?> {
        val left = placed.toMutableMap()
        val same = all.map { saved -> saved.id.takeIf { left[it] == saved.provider }?.also(left::remove) }
        return all.zip(same) { saved, id ->
            id ?: left.entries.firstOrNull { it.value == saved.provider }?.key?.also(left::remove)
        }
    }

    fun encode(): String = JSONObject()
        .put("height", height.name)
        .put("row", JSONArray(row.map { JSONObject().put("width", it.width.name).put("widgets", it.widgets.toJson()) }))
        .put("page", page.toJson())
        .put("extraPages", JSONArray(extraPages.map { it.toJson() }))
        .toString()

    companion object {
        /** [layout] by [providers] (id to provider). A widget whose provider isn't known, as its app is gone, is left out. */
        fun of(layout: WidgetLayout, providers: Map<Int, String>): SavedWidgets {
            fun List<Int>.saved() = mapNotNull { id -> providers[id]?.let { SavedWidget(id, it) } }
            return SavedWidgets(
                row = layout.row.map { SavedCell(layout.widthOf(it), it.saved()) }.filter { it.widgets.isNotEmpty() },
                height = layout.height,
                page = layout.page.saved(),
                extraPages = layout.extraPages.map { it.saved() },
            )
        }

        /** Far more than anyone places; past these, a file is damaged or made to hang the launcher. */
        const val MAX_WIDGETS = 200
        const val MAX_PAGES = 50
        private const val MAX_PROVIDER_LENGTH = 1_000

        /** Null when [text] isn't what [encode] writes, or holds more than the limits. Unknown sizes read as the defaults. */
        fun decode(text: String): SavedWidgets? = try {
            val json = JSONObject(text)
            SavedWidgets(
                row = json.getJSONArray("row").objects().map { cell ->
                    SavedCell(
                        width = CellWidth.entries.firstOrNull { it.name == cell.optString("width") } ?: CellWidth.Half,
                        widgets = cell.getJSONArray("widgets").widgets(),
                    )
                }.filter { it.widgets.isNotEmpty() },
                height = RowHeight.parse(json.optString("height")),
                page = json.getJSONArray("page").widgets(),
                extraPages = json.getJSONArray("extraPages").let { pages -> List(pages.length()) { pages.getJSONArray(it).widgets() } },
            ).takeIf { it.all.size <= MAX_WIDGETS && it.extraPages.size <= MAX_PAGES }
        } catch (_: JSONException) {
            null
        } catch (_: StackOverflowError) {
            // Deeply nested, as in Backup.decode.
            null
        }

        private fun List<SavedWidget>.toJson() = JSONArray(map { JSONObject().put("id", it.id).put("provider", it.provider) })

        private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }

        private fun JSONArray.widgets(): List<SavedWidget> =
            objects().map { widget ->
                val provider = widget.getString("provider")
                // Never in a component name, and they separate entries where the layout is stored (WidgetIds).
                if (provider.length > MAX_PROVIDER_LENGTH || provider.any { it == ';' || it == '=' }) throw JSONException("Not a widget provider")
                SavedWidget(widget.getInt("id"), provider)
            }
    }
}
