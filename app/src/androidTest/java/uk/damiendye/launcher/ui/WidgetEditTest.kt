// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.content.Context
import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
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

/**
 * F8, F31 and F32, with real touches. The ids belong to no real widget, so the placeholder is shown;
 * it is arranged and edited just like a widget. Clears the launcher's settings, so use an emulator.
 */
@RunWith(AndroidJUnit4::class)
class WidgetEditTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val prefs = LauncherPrefs.open(context)
    private val store = WidgetLayoutStore(prefs)
    private val density = context.resources.displayMetrics.density

    private val left = PlacedWidget(9001, 200, 3)
    private val right = PlacedWidget(9002, 200, 3)

    @Before @After
    fun clearSettings() { prefs.edit().clear().commit() }

    private fun withWidgets(vararg widgets: PlacedWidget, block: (ActivityScenario<MainActivity>) -> Unit) {
        store.save(WidgetLayout(widgets.toList()))
        ActivityScenario.launch(MainActivity::class.java).use {
            it.waitForFocus()
            block(it)
        }
    }

    /** Touches are refused until the launcher is really in front. */
    private fun ActivityScenario<MainActivity>.waitForFocus() {
        val deadline = SystemClock.uptimeMillis() + 5_000
        var focused = false
        while (!focused && SystemClock.uptimeMillis() < deadline) {
            instrumentation.waitForIdleSync()
            onActivity { focused = it.hasWindowFocus() }
            if (!focused) SystemClock.sleep(50)
        }
        assertTrue("the launcher is not in front; is the screen locked?", focused)
    }

    private fun ActivityScenario<MainActivity>.boundsOf(widget: PlacedWidget): Rect {
        val bounds = Rect()
        onActivity {
            val at = IntArray(2)
            val view = it.findViewById<View>(R.id.widget_area).findViewWithTag<View>(widget.id)
            view.getLocationOnScreen(at)
            bounds.set(at[0], at[1], at[0] + view.width, at[1] + view.height)
        }
        return bounds
    }

    private fun ActivityScenario<MainActivity>.isEditing(): Boolean {
        var editing = false
        onActivity { editing = it.findViewById<View>(R.id.edit_bar).visibility == View.VISIBLE }
        return editing
    }

    private fun ActivityScenario<MainActivity>.click(button: Int) {
        onActivity { it.findViewById<View>(button).performClick() }
        instrumentation.waitForIdleSync()
    }

    private fun touch(action: Int, downTime: Long, x: Float, y: Float) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        // Not sendPointerSync: a home screen's touches go to the wallpaper as well, which it refuses.
        assertTrue(instrumentation.uiAutomation.injectInputEvent(event, true))
        event.recycle()
    }

    private fun hold(bounds: Rect) {
        val start = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, start, bounds.exactCenterX(), bounds.exactCenterY())
        SystemClock.sleep(ViewConfiguration.getLongPressTimeout() + 300L)
        touch(MotionEvent.ACTION_UP, start, bounds.exactCenterX(), bounds.exactCenterY())
        instrumentation.waitForIdleSync()
    }

    private fun drag(x: Float, y: Float, dx: Float, dy: Float) {
        val start = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, start, x, y)
        for (step in 1..10) touch(MotionEvent.ACTION_MOVE, start, x + dx * step / 10, y + dy * step / 10)
        touch(MotionEvent.ACTION_UP, start, x + dx, y + dy)
        instrumentation.waitForIdleSync()
    }

    @Test
    fun halfWidthWidgetsSitSideBySide() = withWidgets(left, right) { home ->
        val a = home.boundsOf(left)
        val b = home.boundsOf(right)
        assertEquals(a.top, b.top)
        assertTrue("$b is not beside $a", b.left >= a.right)
        assertEquals(a.width().toFloat(), b.width().toFloat(), 1f)
    }

    @Test
    fun holdingAWidgetStartsEditingIt() = withWidgets(left, right) { home ->
        hold(home.boundsOf(right))
        assertTrue(home.isEditing())
        home.click(R.id.narrower)
        assertEquals(listOf(3, 2), store.load().widgets.map { it.columns })
    }

    @Test
    fun draggingTheCornerChangesBothSizes() = withWidgets(left) { home ->
        val bounds = home.boundsOf(left)
        hold(bounds)
        val column = bounds.width() / 3f
        drag(bounds.right.toFloat(), bounds.bottom.toFloat(), dx = column, dy = 60 * density)
        assertEquals(PlacedWidget(9001, 260, 4), store.load().widgets.single())
        assertEquals(4 * column, home.boundsOf(left).width().toFloat(), 3f)
    }

    @Test
    fun draggingTheSideChangesOnlyTheWidth() = withWidgets(left.copy(heightDp = 110)) { home ->
        val bounds = home.boundsOf(left)
        hold(bounds)
        drag(bounds.right.toFloat(), bounds.exactCenterY(), dx = -bounds.width() / 3f, dy = 60 * density)
        assertEquals(PlacedWidget(9001, 110, 2), store.load().widgets.single())
    }

    @Test
    fun draggingTheBottomChangesOnlyTheHeight() = withWidgets(left) { home ->
        val bounds = home.boundsOf(left)
        hold(bounds)
        drag(bounds.exactCenterX(), bounds.bottom.toFloat(), dx = bounds.width() / 3f, dy = -60 * density)
        assertEquals(PlacedWidget(9001, 140, 3), store.load().widgets.single())
    }

    /** A full-width widget's handle is at the screen edge, where the system Back gesture starts. */
    @Test
    fun fullWidthWidgetsCanBeNarrowed() = withWidgets(left.copy(columns = 6)) { home ->
        val bounds = home.boundsOf(left)
        hold(bounds)
        drag(bounds.right - 4f, bounds.exactCenterY(), dx = -bounds.width() / 2f, dy = 0f)
        assertEquals(3, store.load().widgets.single().columns)
    }

    @Test
    fun tappingAnotherWidgetSelectsIt() = withWidgets(left, right) { home ->
        hold(home.boundsOf(left))
        val other = home.boundsOf(right)
        drag(other.exactCenterX(), other.exactCenterY(), 0f, 0f)
        home.click(R.id.taller)
        assertEquals(listOf(200, 220), store.load().widgets.map { it.heightDp })
    }

    @Test
    fun removingTheLastWidgetEndsEditing() = withWidgets(left) { home ->
        hold(home.boundsOf(left))
        home.click(R.id.remove)
        assertEquals(WidgetLayout(), store.load())
        assertEquals(false, home.isEditing())
    }
}
