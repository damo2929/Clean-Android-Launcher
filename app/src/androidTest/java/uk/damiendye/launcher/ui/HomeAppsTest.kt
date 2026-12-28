// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.content.Context
import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.GridView
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import uk.damiendye.launcher.R
import uk.damiendye.launcher.core.AppKey
import uk.damiendye.launcher.core.PlacedApp
import uk.damiendye.launcher.core.PlacedWidget
import uk.damiendye.launcher.core.WidgetLayout
import uk.damiendye.launcher.data.AppSource
import uk.damiendye.launcher.data.LauncherPrefs
import uk.damiendye.launcher.data.WidgetLayoutStore

/** F42 to F47, with real touches. Clears the launcher's settings, so use an emulator. */
@RunWith(AndroidJUnit4::class)
class HomeAppsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val prefs = LauncherPrefs.open(context)
    private val store = WidgetLayoutStore(prefs)
    private val source = AppSource(context)

    /** Belongs to no real widget, so its placeholder is shown. */
    private val widget = PlacedWidget(9001, 200, 3)

    @Before @After
    fun clearSettings() { prefs.edit().clear().commit() }

    private fun withHome(layout: WidgetLayout, block: (ActivityScenario<MainActivity>) -> Unit) {
        store.save(layout)
        ActivityScenario.launch(MainActivity::class.java).use { home ->
            waitUntil("the launcher is not in front; is the screen locked?") { home.read { it.hasWindowFocus() } }
            block(home)
        }
    }

    private fun waitUntil(problem: String, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (!condition()) {
            assertTrue(problem, SystemClock.uptimeMillis() < deadline)
            SystemClock.sleep(50)
        }
    }

    private fun <T> ActivityScenario<MainActivity>.read(value: (MainActivity) -> T): T {
        var result: T? = null
        onActivity { result = value(it) }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

    private fun MainActivity.appView(key: AppKey): TextView? =
        findViewById<View>(R.id.widget_area).findViewWithTag(key)

    private fun View.onScreen(): Rect {
        val at = IntArray(2).also(::getLocationOnScreen)
        return Rect(at[0], at[1], at[0] + width, at[1] + height)
    }

    private fun touch(action: Int, downTime: Long, at: Rect) {
        val event = MotionEvent.obtain(
            downTime, SystemClock.uptimeMillis(), action, at.exactCenterX(), at.exactCenterY(), 0,
        )
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        assertTrue(instrumentation.uiAutomation.injectInputEvent(event, true))
        event.recycle()
    }

    private fun hold(at: Rect) {
        val start = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, start, at)
        SystemClock.sleep(ViewConfiguration.getLongPressTimeout() + 300L)
        touch(MotionEvent.ACTION_UP, start, at)
        instrumentation.waitForIdleSync()
    }

    private fun menuItem(text: Int): AccessibilityNodeInfo? {
        val wanted = context.getString(text)
        return instrumentation.uiAutomation.rootInActiveWindow
            ?.findAccessibilityNodeInfosByText(wanted)?.firstOrNull { it.text?.toString() == wanted }
    }

    private fun choose(text: Int) {
        waitUntil("the menu has no \"${context.getString(text)}\"") { menuItem(text) != null }
        val at = Rect().also { menuItem(text)!!.getBoundsInScreen(it) }
        val start = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, start, at)
        touch(MotionEvent.ACTION_UP, start, at)
        instrumentation.waitForIdleSync()
    }

    /** Opens the app list and gives the first app in it: its name and where it is. */
    private fun ActivityScenario<MainActivity>.firstAppInList(): Pair<String, Rect> {
        onActivity { it.findViewById<View>(R.id.apps_button).performClick() }
        fun find() = read { activity ->
            val grid = activity.findViewById<GridView>(R.id.app_grid)
            // The first row is a letter heading.
            (grid.getChildAt(grid.numColumns.coerceAtLeast(1)) as TextView?)
                ?.takeIf { it.isShown && it.text.isNotEmpty() && it.height > 0 }
                ?.let { it.text.toString() to it.onScreen() }
        }
        waitUntil("the app list stayed empty") { find() != null }
        instrumentation.waitForIdleSync()
        return find()!!
    }

    @Test
    fun holdingAnAppOffersToAddItToTheHomeScreen() = withHome(WidgetLayout(listOf(widget))) { home ->
        val (name, at) = home.firstAppInList()
        hold(at)
        choose(R.string.app_add_to_home)

        waitUntil("the app was not added") { store.load().items.size == 2 }
        assertEquals(widget, store.load().items.first())
        val key = store.load().apps.single()
        assertEquals(name, source.find(key)?.label)
        assertEquals(name, home.read { it.appView(key)?.text.toString() })
        assertEquals("the app list closed", View.VISIBLE, home.read { it.findViewById<View>(R.id.app_list).visibility })

        // It is there now, so the menu does not offer it again.
        waitUntil("the menu did not close") { home.read { it.hasWindowFocus() } }
        hold(at)
        waitUntil("the menu did not open") { menuItem(R.string.app_info) != null }
        assertNull(menuItem(R.string.app_add_to_home))
    }

    @Test
    fun appsSitInOneRowBesideAWidget() {
        val keys = source.load().take(2).map { it.key }
        withHome(WidgetLayout(listOf(widget) + keys.map(::PlacedApp))) { home ->
            instrumentation.waitForIdleSync()
            val (a, b) = keys.map { key -> home.read { it.appView(key)!!.onScreen() } }
            val beside = home.read { it.findViewById<View>(R.id.widget_area).findViewWithTag<View>(widget.id).onScreen() }
            assertEquals(beside.top, a.top)
            assertEquals(a.top, b.top)
            assertTrue("$a is not beside $beside", a.left >= beside.right)
            assertTrue("$b is not beside $a", b.left >= a.right)
        }
    }

    @Test
    fun appsStackBesideATallWidget() {
        val keys = source.load().take(5).map { it.key }
        val tall = PlacedWidget(9001, 300, 4)
        withHome(WidgetLayout(listOf(tall) + keys.map(::PlacedApp))) { home ->
            instrumentation.waitForIdleSync()
            val beside = home.read { it.findViewById<View>(R.id.widget_area).findViewWithTag<View>(tall.id).onScreen() }
            val at = keys.map { key -> home.read { it.appView(key)!!.onScreen() } }
            // Two columns are free: the third app is under the first, and the fourth under the second.
            assertEquals(at[0].top, at[1].top)
            assertEquals(at[0].left, at[2].left)
            assertEquals(at[0].bottom, at[2].top)
            assertEquals(at[1].left, at[3].left)
            assertEquals(at[2].top, at[3].top)
            assertEquals(at[2].bottom, at[4].top)
            assertTrue("${at[4]} is not beside $beside", at.all { it.left >= beside.right && it.bottom <= beside.bottom })
        }
    }

    @Test
    fun tappingAnAppOpensIt() {
        // The launcher's own settings are an app in the list too (F17).
        val settings = source.load().map { it.key }.single { it.className == SettingsActivity::class.java.name }
        withHome(WidgetLayout(listOf(PlacedApp(settings)))) { home ->
            val monitor = instrumentation.addMonitor(SettingsActivity::class.java.name, null, false)
            home.onActivity { it.appView(settings)!!.performClick() }
            val opened = instrumentation.waitForMonitorWithTimeout(monitor, 10_000)
            instrumentation.removeMonitor(monitor)
            assertNotNull("the app did not open", opened)
            instrumentation.runOnMainSync { opened.finish() }
        }
    }

    @Test
    fun holdingAHomeAppMovesAndRemovesIt() {
        val (first, second) = source.load().take(2).map { it.key }
        withHome(WidgetLayout(listOf(PlacedApp(first), PlacedApp(second)))) { home ->
            instrumentation.waitForIdleSync()
            hold(home.read { it.appView(second)!!.onScreen() })
            choose(R.string.widget_move_earlier)
            waitUntil("the app did not move") { store.load().apps == listOf(second, first) }

            waitUntil("the menu did not close") { home.read { it.hasWindowFocus() } }
            hold(home.read { it.appView(second)!!.onScreen() })
            choose(R.string.home_app_remove)
            waitUntil("the app was not removed") { store.load().apps == listOf(first) }
            assertNull(home.read { it.appView(second) })
        }
    }

    @Test
    fun uninstalledAppsAreRemovedWhenTheListLoads() {
        val real = source.load().first().key
        val gone = AppKey("uk.damiendye.gone", "uk.damiendye.gone.Main", real.profileId)
        withHome(WidgetLayout(listOf(PlacedApp(gone), PlacedApp(real)))) {
            waitUntil("the missing app is still there") { store.load().apps == listOf(real) }
        }
    }
}
