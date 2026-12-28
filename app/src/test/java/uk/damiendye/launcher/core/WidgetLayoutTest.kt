// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** F6 to F9, F31, F33 and F42 to F47: arrange, change and store the home screen's widgets and apps. */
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
        assertEquals(listOf(listOf(clock), listOf(mail), listOf(music)), layout.lines())
        assertEquals(emptyList<List<PlacedWidget>>(), WidgetLayout().lines())
    }

    @Test
    fun `narrow widgets share a row until it is full`() {
        val a = PlacedWidget(1, 100, 3)
        val b = PlacedWidget(2, 100, 3)
        val c = PlacedWidget(3, 100, 2)
        val d = PlacedWidget(4, 100, 5)
        assertEquals(listOf(listOf(a, b), listOf(c), listOf(d)), WidgetLayout(listOf(a, b, c, d)).lines())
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

    // Apps on the home screen (F42 to F46).

    private val phone = AppKey("com.phone", "com.phone.Main", 0)
    private val maps = AppKey("com.maps", "com.maps.Main", 0)
    private val workMail = AppKey("com.mail", "com.mail.Main", 10)
    private val mixed = WidgetLayout(listOf(clock, PlacedApp(phone), PlacedApp(maps), mail, PlacedApp(workMail)))

    @Test
    fun `a new app goes last, after widgets and other apps`() {
        assertEquals(layout.items + PlacedApp(phone) + PlacedApp(maps), layout.add(phone).add(maps).items)
    }

    @Test
    fun `an app already there is not added twice`() {
        assertEquals(mixed, mixed.add(phone))
    }

    @Test
    fun `removing an app leaves everything else`() {
        assertEquals(listOf(clock, PlacedApp(maps), mail, PlacedApp(workMail)), mixed.remove(phone).items)
        assertEquals(layout, layout.remove(phone))
    }

    @Test
    fun `apps and widgets move past each other and stop at both ends`() {
        assertEquals(listOf(PlacedApp(phone), clock), mixed.move(phone, -1).items.take(2))
        assertEquals(listOf(PlacedApp(phone), clock), mixed.move(1, 1).items.take(2))
        assertEquals(mixed, mixed.move(workMail, 1))
        assertEquals(mixed, mixed.move(phone, -1).move(phone, 1))
    }

    @Test
    fun `an app takes one column, beside widgets if there is room`() {
        val narrow = PlacedWidget(1, 100, 5)
        val apps = (1..8).map { PlacedApp(AppKey("p$it", "c", 0)) }
        assertEquals(
            listOf(listOf(narrow, apps[0]), apps.subList(1, 7), listOf(apps[7])),
            WidgetLayout(listOf(narrow) + apps).lines(),
        )
    }

    /** The rows, for layouts in which nothing is stacked. */
    private fun WidgetLayout.lines() = rows(APP_HEIGHT).map { row -> row.map { it.single() } }

    private val many = (1..20).map { PlacedApp(AppKey("p$it", "c", 0)) }

    /** The rows as text: "w" for a widget, and an app's number. Stacked apps are joined by "/". */
    private fun drawn(vararg items: HomeItem) = WidgetLayout(items.toList()).rows(APP_HEIGHT).map { row ->
        row.joinToString(" ") { column ->
            column.joinToString("/") { if (it is PlacedApp) it.key.packageName.drop(1) else "w" }
        }
    }

    private fun apps(range: IntRange) = many.slice(range.first - 1 until range.last).toTypedArray()

    @Test
    fun `apps fill the space beside a tall widget, line by line`() {
        val tall = PlacedWidget(1, 200, 3)
        assertEquals(listOf("w 1/4 2/5 3"), drawn(tall, *apps(1..5)))
        assertEquals(listOf("w 1/4 2/5 3/6", "7 8"), drawn(tall, *apps(1..8)))
    }

    @Test
    fun `apps fill the space under apps on the other side of a widget`() {
        assertEquals(listOf("1/3 2/4 w", "5"), drawn(*apps(1..2), PlacedWidget(1, 200, 4), *apps(3..5)))
        assertEquals(listOf("1/3 w 2/4"), drawn(*apps(1..1), PlacedWidget(1, 200, 4), *apps(2..4)))
    }

    @Test
    fun `only whole lines fit beside a widget, and the tallest widget counts`() {
        assertEquals(listOf("w 1", "2"), drawn(PlacedWidget(1, 179, 5), *apps(1..2)))
        assertEquals(listOf("w 1/2"), drawn(PlacedWidget(1, 180, 5), *apps(1..2)))
        assertEquals(listOf("w 1", "2"), drawn(PlacedWidget(1, 40, 5), *apps(1..2)))
        assertEquals(
            listOf("w w 1/2/3", "4"),
            drawn(PlacedWidget(1, 40, 3), PlacedWidget(2, 270, 2), *apps(1..4)),
        )
    }

    @Test
    fun `apps without a widget, or after a full width one, do not stack`() {
        assertEquals(listOf("1 2 3 4 5 6", "7 8"), drawn(*apps(1..8)))
        assertEquals(listOf("w", "1 2"), drawn(PlacedWidget(1, 400, 6), *apps(1..2)))
    }

    @Test
    fun `a widget after stacked apps starts a new row`() {
        val tall = PlacedWidget(1, 200, 4)
        assertEquals(listOf("w 1/3 2", "w 4"), drawn(tall, *apps(1..3), PlacedWidget(2, 100, 1), *apps(4..4)))
    }

    @Test
    fun `apps and widgets survive encoding in order`() {
        assertEquals(mixed, WidgetLayout.decode(mixed.encode()))
    }

    @Test
    fun `broken app entries are skipped`() {
        assertEquals(WidgetLayout(listOf(clock)), WidgetLayout.decode("app:;app:a/b;app:a/b/x;1:100;app"))
    }

    @Test
    fun `widgets lists only the widgets, and apps are never orphans`() {
        assertEquals(listOf(clock, mail), mixed.widgets)
        assertEquals(setOf(8), mixed.orphans(hostIds = setOf(1, 2, 8), pendingId = null))
    }

    @Test
    fun `uninstalling a package drops its apps in that profile only`() {
        assertEquals(mixed.remove(phone), mixed.removePackage("com.phone", 0))
        assertEquals(mixed, mixed.removePackage("com.mail", 0))
    }

    @Test
    fun `reconcile drops missing apps but keeps widgets and paused profiles`() {
        assertEquals(mixed.remove(maps), mixed.reconcile(setOf(phone), pausedProfiles = setOf(10L)))
        assertEquals(mixed.remove(maps).remove(workMail), mixed.reconcile(setOf(phone), pausedProfiles = emptySet()))
    }

    private companion object {
        const val APP_HEIGHT = 90f
    }
}
