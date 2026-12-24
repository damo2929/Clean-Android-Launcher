// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

import kotlin.math.roundToInt

/** A widget on the home screen: its AppWidget id and the size the user gave it. */
data class PlacedWidget(val id: Int, val heightDp: Int, val columns: Int = WidgetLayout.GRID_COLUMNS)

/** The home screen's widgets, in order. They fill rows from the top. Every change returns a new layout. */
data class WidgetLayout(val widgets: List<PlacedWidget> = emptyList()) {

    fun add(widget: PlacedWidget) = WidgetLayout(widgets.filterNot { it.id == widget.id } + widget)

    fun remove(id: Int) = WidgetLayout(widgets.filterNot { it.id == id })

    /** Moves a widget [delta] places later (negative: earlier). */
    fun move(id: Int, delta: Int) = WidgetLayout(widgets.moved(widgets.indexOfFirst { it.id == id }, delta))

    /** Makes a widget taller by [steps] fixed steps (negative: shorter). */
    fun resize(id: Int, steps: Int) =
        change(id) { it.copy(heightDp = clampHeight(it.heightDp + steps * RESIZE_STEP_DP)) }

    /** Makes a widget wider by [delta] columns (negative: narrower). */
    fun widen(id: Int, delta: Int) = change(id) { it.copy(columns = clampColumns(it.columns + delta)) }

    /** Sets the size from a drag. A null means that direction was not dragged, so it stays exactly as it was. */
    fun resizeTo(id: Int, columns: Int?, heightDp: Int?) = change(id) {
        it.copy(
            columns = columns?.let(::clampColumns) ?: it.columns,
            heightDp = heightDp?.let(::snapHeight) ?: it.heightDp,
        )
    }

    /** A widget goes beside the one before it if there is room, and otherwise starts a new row. */
    fun rows(): List<List<PlacedWidget>> {
        val rows = mutableListOf<MutableList<PlacedWidget>>()
        var used = GRID_COLUMNS
        for (widget in widgets) {
            if (used + widget.columns > GRID_COLUMNS) {
                rows += mutableListOf<PlacedWidget>()
                used = 0
            }
            rows.last() += widget
            used += widget.columns
        }
        return rows
    }

    /** Ids Android still holds for us that belong to no widget, left behind by an interrupted add. */
    fun orphans(hostIds: Set<Int>, pendingId: Int?): Set<Int> =
        hostIds.filterTo(mutableSetOf()) { id -> id != pendingId && widgets.none { it.id == id } }

    /** "id:heightDp:columns;id:heightDp:columns" */
    fun encode(): String = widgets.joinToString(";") { "${it.id}:${it.heightDp}:${it.columns}" }

    private fun change(id: Int, transform: (PlacedWidget) -> PlacedWidget) =
        WidgetLayout(widgets.map { if (it.id == id) transform(it) else it })

    companion object {
        const val GRID_COLUMNS = 6
        const val MIN_HEIGHT_DP = 40
        const val MAX_HEIGHT_DP = 720
        const val RESIZE_STEP_DP = 20

        fun clampHeight(heightDp: Int): Int = heightDp.coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP)

        fun clampColumns(columns: Int): Int = columns.coerceIn(1, GRID_COLUMNS)

        /** The nearest allowed height. */
        fun snapHeight(heightDp: Int): Int =
            clampHeight((heightDp / RESIZE_STEP_DP.toFloat()).roundToInt() * RESIZE_STEP_DP)

        /** The nearest number of columns for a [width], where [total] is the width of all the columns. */
        fun columnsFor(width: Float, total: Float): Int =
            if (total <= 0) GRID_COLUMNS else clampColumns((width / total * GRID_COLUMNS).roundToInt())

        fun decode(stored: String?): WidgetLayout =
            WidgetLayout(stored.orEmpty().split(';').mapNotNull(::decodeWidget))

        private fun decodeWidget(stored: String): PlacedWidget? {
            val parts = stored.split(':')
            if (parts.size !in 2..3) return null
            val id = parts[0].toIntOrNull() ?: return null
            val height = parts[1].toIntOrNull() ?: return null
            // The first version stored no width: those widgets were all full width (F33).
            val columns = if (parts.size == 3) parts[2].toIntOrNull() ?: return null else GRID_COLUMNS
            return PlacedWidget(id, height, clampColumns(columns))
        }
    }
}
