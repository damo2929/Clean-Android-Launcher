// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

import kotlin.math.roundToInt

/** Something on the home screen, and how many of the grid's columns it takes. */
sealed interface HomeItem {
    val columns: Int
}

/** A widget on the home screen: its AppWidget id and the size the user gave it. */
data class PlacedWidget(
    val id: Int,
    val heightDp: Int,
    override val columns: Int = WidgetLayout.GRID_COLUMNS,
) : HomeItem

/** An app on the home screen (F42). Always one column wide. */
data class PlacedApp(val key: AppKey) : HomeItem {
    override val columns: Int get() = 1
}

/** The home screen's widgets and apps, in one order. They fill rows from the top. Every change returns a new layout. */
data class WidgetLayout(val items: List<HomeItem> = emptyList()) {

    val widgets: List<PlacedWidget> get() = items.filterIsInstance<PlacedWidget>()

    val apps: List<AppKey> get() = items.filterIsInstance<PlacedApp>().map { it.key }

    fun add(widget: PlacedWidget) = WidgetLayout(remove(widget.id).items + widget)

    fun remove(id: Int) = WidgetLayout(items.filterNot { it is PlacedWidget && it.id == id })

    /** Moves a widget [delta] places later (negative: earlier). */
    fun move(id: Int, delta: Int) =
        WidgetLayout(items.moved(items.indexOfFirst { it is PlacedWidget && it.id == id }, delta))

    /** An app can only be there once (F46). */
    fun add(app: AppKey) = if (app in apps) this else WidgetLayout(items + PlacedApp(app))

    fun remove(app: AppKey) = WidgetLayout(items - PlacedApp(app))

    fun move(app: AppKey, delta: Int) = WidgetLayout(items.moved(items.indexOf(PlacedApp(app)), delta))

    fun removePackage(packageName: String, profileId: Long) =
        keepApps { it.packageName != packageName || it.profileId != profileId }

    /** Drops apps that are gone, by the same rule as [ShortcutBar.reconcile] (F29, F45). */
    fun reconcile(installed: Set<AppKey>, pausedProfiles: Set<Long>) =
        keepApps { it in installed || it.profileId in pausedProfiles }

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

    /**
     * The rows, each as its columns from left to right: a widget, or apps stacked from top to bottom.
     * An item goes beside the one before it if there is room. Once the first line is full, apps go on further
     * lines beside a tall widget (F47), as long as a whole line fits. Otherwise a new row starts.
     */
    fun rows(appHeightDp: Float): List<List<List<HomeItem>>> {
        val rows = mutableListOf<List<MutableList<HomeItem>>>()
        var row = mutableListOf<MutableList<HomeItem>>()
        var used = GRID_COLUMNS
        var stacked = 0
        for (item in items) {
            if (item is PlacedApp && used == GRID_COLUMNS) {
                val stacks = row.filter { it.first() is PlacedApp }
                val tallest = row.maxOfOrNull { (it.first() as? PlacedWidget)?.heightDp ?: 0 } ?: 0
                val linesBelow = (tallest / appHeightDp).toInt() - 1
                if (stacked < stacks.size * linesBelow) {
                    stacks[stacked++ % stacks.size] += item
                    continue
                }
            }
            if (used + item.columns > GRID_COLUMNS) {
                row = mutableListOf()
                rows += row
                used = 0
                stacked = 0
            }
            row += mutableListOf(item)
            used += item.columns
        }
        return rows
    }

    /** Ids Android still holds for us that belong to no widget, left behind by an interrupted add. */
    fun orphans(hostIds: Set<Int>, pendingId: Int?): Set<Int> =
        hostIds.filterTo(mutableSetOf()) { id -> id != pendingId && widgets.none { it.id == id } }

    /** "id:heightDp:columns" for a widget and "app:package/class/profile" for an app, joined by ";" */
    fun encode(): String = items.joinToString(";") {
        when (it) {
            is PlacedWidget -> "${it.id}:${it.heightDp}:${it.columns}"
            is PlacedApp -> APP_PREFIX + it.key.encode()
        }
    }

    private fun change(id: Int, transform: (PlacedWidget) -> PlacedWidget) =
        WidgetLayout(items.map { if (it is PlacedWidget && it.id == id) transform(it) else it })

    private fun keepApps(keep: (AppKey) -> Boolean) = WidgetLayout(items.filter { it !is PlacedApp || keep(it.key) })

    companion object {
        const val GRID_COLUMNS = 6
        const val MIN_HEIGHT_DP = 40
        const val MAX_HEIGHT_DP = 720
        const val RESIZE_STEP_DP = 20
        private const val APP_PREFIX = "app:"

        fun clampHeight(heightDp: Int): Int = heightDp.coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP)

        fun clampColumns(columns: Int): Int = columns.coerceIn(1, GRID_COLUMNS)

        /** The nearest allowed height. */
        fun snapHeight(heightDp: Int): Int =
            clampHeight((heightDp / RESIZE_STEP_DP.toFloat()).roundToInt() * RESIZE_STEP_DP)

        /** The nearest number of columns for a [width], where [total] is the width of all the columns. */
        fun columnsFor(width: Float, total: Float): Int =
            if (total <= 0) GRID_COLUMNS else clampColumns((width / total * GRID_COLUMNS).roundToInt())

        fun decode(stored: String?): WidgetLayout =
            WidgetLayout(stored.orEmpty().split(';').mapNotNull(::decodeItem))

        private fun decodeItem(stored: String): HomeItem? =
            if (stored.startsWith(APP_PREFIX)) AppKey.decode(stored.removePrefix(APP_PREFIX))?.let(::PlacedApp)
            else decodeWidget(stored)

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
