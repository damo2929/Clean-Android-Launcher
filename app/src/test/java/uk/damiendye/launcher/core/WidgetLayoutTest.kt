// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** F6 to F9, F31 and F33: remove, reorder, resize, arrange and store the home-screen widgets. */
class WidgetLayoutTest {

    private val clock = PlacedWidget(id = 1, heightDp = 100)
    private val mail = PlacedWidget(id = 2, heightDp = 200)
    private val music = PlacedWidget(id = 3, heightDp = 300)
    private val layout = WidgetLayout(listOf(clock, mail, music))

    private fun WidgetLayout.ids() = widgets.map { it.id }
    private fun WidgetLayout.heightOf(id: Int) = widgets.single { it.id == id }.heightDp

    @Test
    fun `new widgets go at the bottom`() {
        assertEquals(listOf(1, 2), WidgetLayout().add(clock).add(mail).ids())
    }

    @Test
    fun `adding an id again replaces it instead of duplicating it`() {
        val result = layout.add(clock.copy(heightDp = 150))
        assertEquals(listOf(1, 2, 3), result.ids().sorted())
        assertEquals(150, result.heightOf(1))
    }

    @Test
    fun `changes leave the original layout untouched`() {
        layout.remove(1)
        layout.move(1, 1)
        layout.resize(1, 1)
        assertEquals(listOf(clock, mail, music), layout.widgets)
    }

    @Test
    fun `remove drops only that widget`() {
        assertEquals(listOf(1, 3), layout.remove(2).ids())
    }

    @Test
    fun `move goes up and down`() {
        assertEquals(listOf(2, 1, 3), layout.move(2, -1).ids())
        assertEquals(listOf(1, 3, 2), layout.move(2, 1).ids())
    }

    @Test
    fun `move stops at both ends`() {
        assertEquals(layout, layout.move(1, -1))
        assertEquals(layout, layout.move(3, 1))
    }

    @Test
    fun `resize works in fixed steps`() {
        assertEquals(100 + WidgetLayout.RESIZE_STEP_DP, layout.resize(1, 1).heightOf(1))
        assertEquals(300 - WidgetLayout.RESIZE_STEP_DP, layout.resize(3, -1).heightOf(3))
    }

    @Test
    fun `resize stops at the smallest and largest height`() {
        assertEquals(WidgetLayout.MIN_HEIGHT_DP, layout.resize(1, -100).heightOf(1))
        assertEquals(WidgetLayout.MAX_HEIGHT_DP, layout.resize(1, 100).heightOf(1))
    }

    @Test
    fun `unknown ids change nothing`() {
        assertEquals(layout, layout.remove(99))
        assertEquals(layout, layout.move(99, 1))
        assertEquals(layout, layout.resize(99, 1))
        assertEquals(WidgetLayout(), WidgetLayout().move(99, 1))
    }

    @Test
    fun `order and heights survive encoding`() {
        assertEquals(layout, WidgetLayout.decode(layout.encode()))
        assertEquals(WidgetLayout(), WidgetLayout.decode(WidgetLayout().encode()))
    }

    @Test
    fun `missing or corrupt text gives an empty layout`() {
        for (stored in listOf(null, "", ";;", "rubbish")) {
            assertEquals(WidgetLayout(), WidgetLayout.decode(stored))
        }
    }

    @Test
    fun `bad entries are skipped and good ones kept`() {
        assertEquals(WidgetLayout(listOf(clock, music)), WidgetLayout.decode("1:100;x:5;2;2:tall;3:300"))
    }

    @Test
    fun `orphans are host ids that are neither placed nor being added`() {
        assertEquals(setOf(8), layout.orphans(hostIds = setOf(1, 2, 3, 7, 8), pendingId = 7))
        assertEquals(setOf(7, 8), layout.orphans(hostIds = setOf(1, 7, 8), pendingId = null))
    }

    @Test
    fun `new widgets are full width`() {
        assertEquals(6, WidgetLayout.GRID_COLUMNS)
        assertEquals(6, clock.columns)
    }

    @Test
    fun `width changes by column and stops at both limits`() {
        assertEquals(4, layout.widen(1, -2).widgets.first().columns)
        assertEquals(1, layout.widen(1, -100).widgets.first().columns)
        assertEquals(6, layout.widen(1, 100).widgets.first().columns)
        assertEquals(layout, layout.widen(99, -1))
    }

    @Test
    fun `resizeTo sets both sizes, snapped and within limits`() {
        assertEquals(PlacedWidget(1, 140, 3), layout.resizeTo(1, columns = 3, heightDp = 147).widgets.first())
        assertEquals(PlacedWidget(1, 160, 3), layout.resizeTo(1, columns = 3, heightDp = 151).widgets.first())
        assertEquals(
            PlacedWidget(1, WidgetLayout.MIN_HEIGHT_DP, 1),
            layout.resizeTo(1, columns = 0, heightDp = -50).widgets.first(),
        )
        assertEquals(
            PlacedWidget(1, WidgetLayout.MAX_HEIGHT_DP, 6),
            layout.resizeTo(1, columns = 9, heightDp = 5000).widgets.first(),
        )
    }

    @Test
    fun `dragged widths go to the nearest column`() {
        assertEquals(3, WidgetLayout.columnsFor(width = 510f, total = 1000f))
        assertEquals(4, WidgetLayout.columnsFor(width = 600f, total = 1000f))
        assertEquals(1, WidgetLayout.columnsFor(width = -20f, total = 1000f))
        assertEquals(6, WidgetLayout.columnsFor(width = 1200f, total = 1000f))
        assertEquals("not laid out yet", 6, WidgetLayout.columnsFor(width = 0f, total = 0f))
    }

    @Test
    fun `full width widgets each get a row`() {
        assertEquals(listOf(listOf(clock), listOf(mail), listOf(music)), layout.rows())
        assertEquals(emptyList<List<PlacedWidget>>(), WidgetLayout().rows())
    }

    @Test
    fun `narrow widgets share a row until it is full`() {
        val a = PlacedWidget(1, 100, 3)
        val b = PlacedWidget(2, 100, 3)
        val c = PlacedWidget(3, 100, 2)
        val d = PlacedWidget(4, 100, 5)
        assertEquals(listOf(listOf(a, b), listOf(c), listOf(d)), WidgetLayout(listOf(a, b, c, d)).rows())
    }

    @Test
    fun `widths survive encoding`() {
        val mixed = layout.widen(2, -3)
        assertEquals(mixed, WidgetLayout.decode(mixed.encode()))
    }

    @Test
    fun `widgets stored before widths existed are full width`() {
        assertEquals(layout, WidgetLayout.decode("1:100;2:200;3:300"))
    }

    @Test
    fun `impossible stored widths are corrected and broken ones skipped`() {
        val widths = WidgetLayout.decode("1:100:0;2:100:99;3:100:wide;4:100:2:7").widgets.associate { it.id to it.columns }
        assertEquals(mapOf(1 to 1, 2 to 6), widths)
    }
}
