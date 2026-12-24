// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.content.Context
import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.widget.ScrollView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import uk.damiendye.launcher.R
import uk.damiendye.launcher.core.PlacedWidget
import uk.damiendye.launcher.core.WidgetLayout
import uk.damiendye.launcher.data.LauncherPrefs
import uk.damiendye.launcher.data.WidgetLayoutStore

/** F40 and F41, with real touches. Clears the launcher's settings, so use an emulator. */
@RunWith(AndroidJUnit4::class)
class SwipeUpGestureTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val prefs = LauncherPrefs.open(context)
    private val density = context.resources.displayMetrics.density
    private val widget = PlacedWidget(9001, 200, 6)

    @Before @After
    fun clearSettings() { prefs.edit().clear().commit() }

    private fun withHome(vararg widgets: PlacedWidget, block: (ActivityScenario<MainActivity>) -> Unit) {
        WidgetLayoutStore(prefs).save(WidgetLayout(widgets.toList()))
        ActivityScenario.launch(MainActivity::class.java).use {
            val deadline = SystemClock.uptimeMillis() + 5_000
            var focused = false
            while (!focused && SystemClock.uptimeMillis() < deadline) {
                instrumentation.waitForIdleSync()
                it.onActivity { home -> focused = home.hasWindowFocus() }
                if (!focused) SystemClock.sleep(50)
            }
            assertTrue("the launcher is not in front; is the screen locked?", focused)
            block(it)
        }
    }

    private fun <T : Any> ActivityScenario<MainActivity>.read(block: (MainActivity) -> T): T {
        lateinit var value: T
        onActivity { value = block(it) }
        return value
    }

    private fun ActivityScenario<MainActivity>.appListIsOpen() =
        read { it.findViewById<View>(R.id.app_list).visibility == View.VISIBLE }

    private fun ActivityScenario<MainActivity>.boundsOf(id: Int) = read {
        val at = IntArray(2)
        val view = it.findViewById<View>(id)
        view.getLocationOnScreen(at)
        Rect(at[0], at[1], at[0] + view.width, at[1] + view.height)
    }

    private fun touch(action: Int, downTime: Long, x: Float, y: Float) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        assertTrue(instrumentation.uiAutomation.injectInputEvent(event, true))
        event.recycle()
    }

    private fun swipe(x: Float, y: Float, dx: Float = 0f, dy: Float = 0f, holdMs: Long = 0, lift: Boolean = true) {
        val start = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, start, x, y)
        SystemClock.sleep(holdMs)
        for (step in 1..10) touch(MotionEvent.ACTION_MOVE, start, x + dx * step / 10, y + dy * step / 10)
        if (lift) touch(MotionEvent.ACTION_UP, start, x + dx, y + dy)
        instrumentation.waitForIdleSync()
    }

    private fun swipeUp(from: Rect, lift: Boolean = true) =
        swipe(from.exactCenterX(), from.exactCenterY(), dy = -150 * density, lift = lift)

    @Test
    fun swipingUpOnAnEmptyHomeScreenOpensTheAppList() = withHome { home ->
        swipeUp(home.boundsOf(R.id.widget_scroll))
        assertTrue(home.appListIsOpen())
    }

    @Test
    fun itOpensBeforeTheFingerLifts() = withHome { home ->
        val area = home.boundsOf(R.id.widget_scroll)
        swipeUp(area, lift = false)
        val open = home.appListIsOpen()
        touch(MotionEvent.ACTION_UP, SystemClock.uptimeMillis(), area.exactCenterX(), area.exactCenterY())
        assertTrue(open)
    }

    @Test
    fun swipingUpFromTheShortcutsOpensTheAppListAndNoApp() = withHome { home ->
        val bar = home.boundsOf(R.id.shortcut_bar)
        swipe(bar.left + 30 * density, bar.top + 10 * density, dy = -150 * density)
        assertTrue(home.appListIsOpen())
        assertTrue("an app was opened", home.read { it.hasWindowFocus() })
    }

    @Test
    fun swipingUpOnAWidgetThatDoesNotScrollOpensTheAppList() = withHome(widget) { home ->
        val area = home.boundsOf(R.id.widget_scroll)
        swipe(area.exactCenterX(), area.top + 180 * density, dy = -150 * density)
        assertTrue(home.appListIsOpen())
    }

    @Test
    fun otherDirectionsDoNothing() = withHome { home ->
        val area = home.boundsOf(R.id.widget_scroll)
        swipe(area.exactCenterX(), area.exactCenterY(), dy = 150 * density)
        assertEquals(false, home.appListIsOpen())
        swipe(area.exactCenterX(), area.exactCenterY(), dx = 100 * density, dy = -60 * density)
        assertEquals(false, home.appListIsOpen())
    }

    @Test
    fun aPageThatCanScrollScrollsFirst() {
        val tall = (0 until 8).map { PlacedWidget(9001 + it, 200, 6) }
        withHome(*tall.toTypedArray()) { home ->
            val area = home.boundsOf(R.id.widget_scroll)
            swipeUp(area)
            assertEquals(false, home.appListIsOpen())
            assertTrue("the page did not scroll", home.read { it.findViewById<ScrollView>(R.id.widget_scroll).scrollY } > 0)

            home.onActivity { it.findViewById<ScrollView>(R.id.widget_scroll).scrollTo(0, Int.MAX_VALUE / 2) }
            SystemClock.sleep(500) // Any leftover movement from the first swipe.
            home.onActivity { it.findViewById<ScrollView>(R.id.widget_scroll).scrollTo(0, Int.MAX_VALUE / 2) }
            swipeUp(area)
            assertTrue("at the end of the page it should open", home.appListIsOpen())
        }
    }

    @Test
    fun nothingHappensWhileEditingWidgets() = withHome(widget) { home ->
        val area = home.boundsOf(R.id.widget_scroll)
        val hold = ViewConfiguration.getLongPressTimeout() + 300L
        // The same touch that starts editing must not open the list either.
        swipe(area.exactCenterX(), area.top + 100 * density, dy = -90 * density, holdMs = hold)
        assertEquals(View.VISIBLE, home.read { it.findViewById<View>(R.id.edit_bar).visibility })
        assertEquals(false, home.appListIsOpen())
        swipe(area.exactCenterX(), area.bottom - 20 * density, dy = -150 * density)
        assertEquals(false, home.appListIsOpen())
    }

    /** The touches are given to the view directly, because Android would take real ones from here itself. */
    @Test
    fun theBottomEdgeIsLeftToAndroid() = withHome { home ->
        home.onActivity {
            val view = it.findViewById<View>(R.id.home)
            val edge = view.rootWindowInsets.getInsets(WindowInsets.Type.mandatorySystemGestures()).bottom
            assertTrue("this device has no gesture area", edge > 0)
            val start = SystemClock.uptimeMillis()
            val y = view.height - edge / 2f
            for ((action, up) in listOf(
                MotionEvent.ACTION_DOWN to 0f, MotionEvent.ACTION_MOVE to 200 * density, MotionEvent.ACTION_UP to 200 * density,
            )) {
                val event = MotionEvent.obtain(start, start + 50, action, view.width / 2f, y - up, 0)
                view.dispatchTouchEvent(event)
                event.recycle()
            }
        }
        assertEquals(false, home.appListIsOpen())
    }
}
