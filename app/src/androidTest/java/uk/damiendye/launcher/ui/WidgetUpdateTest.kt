// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import uk.damiendye.launcher.R
import uk.damiendye.launcher.TestWidget
import uk.damiendye.launcher.core.PlacedWidget
import uk.damiendye.launcher.core.WidgetLayout
import uk.damiendye.launcher.data.LauncherPrefs
import uk.damiendye.launcher.data.WidgetLayoutStore

/** N3: a widget's own updates are shown at once. Uses a real widget of the test app, [TestWidget]. */
@RunWith(AndroidJUnit4::class)
class WidgetUpdateTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val prefs = LauncherPrefs.open(context)
    private val host = AppWidgetHost(context, 1)
    private val provider = ComponentName(instrumentation.context, TestWidget::class.java)
    private var widgetId = 0

    @Before
    fun addWidget() {
        prefs.edit().clear().commit()
        shell("appwidget grantbind --package ${context.packageName} --user 0")
        widgetId = host.allocateAppWidgetId()
        assertTrue(AppWidgetManager.getInstance(context).bindAppWidgetIdIfAllowed(widgetId, provider))
        WidgetLayoutStore(prefs).save(WidgetLayout(listOf(PlacedWidget(widgetId, 100))))
    }

    @After
    fun removeWidget() {
        host.deleteAppWidgetId(widgetId)
        shell("appwidget revokebind --package ${context.packageName} --user 0")
        prefs.edit().clear().commit()
    }

    private fun shell(command: String) {
        ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command))
            .use { it.readBytes() }
    }

    private fun updateWidget() = context.sendBroadcast(
        Intent("uk.damiendye.launcher.test.UPDATE").setComponent(provider)
            .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES or Intent.FLAG_RECEIVER_FOREGROUND),
    )

    private fun firstText(view: View?): TextView? = when (view) {
        is TextView -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { firstText(view.getChildAt(it)) }
        else -> null
    }

    private fun ActivityScenario<MainActivity>.widget(): TextView? {
        var found: TextView? = null
        onActivity { found = firstText(it.findViewById<View>(R.id.widget_area).findViewWithTag(widgetId)) }
        return found
    }

    /** When the widget on the screen says it was updated, or 0. */
    private fun ActivityScenario<MainActivity>.shown(): Long = widget()?.text.toString().toLongOrNull() ?: 0

    /** Waits for an update made after [since], and gives the time from the update to seeing it. */
    private fun ActivityScenario<MainActivity>.awaitUpdate(since: Long): Long {
        while (shown() < since) {
            assertTrue("the update never arrived", SystemClock.uptimeMillis() < since + 20_000)
            SystemClock.sleep(2)
        }
        return SystemClock.uptimeMillis() - shown()
    }

    private fun withHome(block: (ActivityScenario<MainActivity>) -> Unit) =
        ActivityScenario.launch(MainActivity::class.java).use { home ->
            val start = SystemClock.uptimeMillis()
            updateWidget()
            home.awaitUpdate(start)
            block(home)
        }

    private fun check(what: String, times: List<Long>) {
        Log.i("WidgetUpdateTest", "$what: $times ms")
        val median = times.sorted()[times.size / 2]
        assertTrue("$what took $times ms", median <= LIMIT_MS)
    }

    @Test
    fun updatesAreShownAtOnceOnTheHomeScreen() = withHome { home ->
        check("shown after an update", List(10) {
            SystemClock.sleep(200)
            val now = SystemClock.uptimeMillis()
            updateWidget()
            home.awaitUpdate(now)
        })
    }

    @Test
    fun updatesMadeWhileHiddenAreThereOnReturn() = withHome { home ->
        repeat(3) {
            home.moveToState(Lifecycle.State.CREATED)
            val hidden = SystemClock.uptimeMillis()
            repeat(3) { updateWidget(); SystemClock.sleep(300) }
            val last = SystemClock.uptimeMillis()
            home.moveToState(Lifecycle.State.RESUMED)
            val shown = home.shown()
            Log.i("WidgetUpdateTest", "on return: hidden $hidden, last sent before $last, shown $shown")
            assertTrue("an old state was shown on return", shown > last - 600)
        }
    }

    @Test
    fun tappingAWidgetsButtonUpdatesItAtOnce() = withHome { home ->
        val toUpdate = mutableListOf<Long>()
        check("shown after a tap", List(10) {
            SystemClock.sleep(500)
            val at = IntArray(2)
            val view = home.widget()!!
            home.onActivity { view.getLocationOnScreen(at) }
            val start = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(
                    start, SystemClock.uptimeMillis(), action, at[0] + view.width / 2f, at[1] + view.height / 2f, 0,
                )
                event.source = InputDevice.SOURCE_TOUCHSCREEN
                assertTrue(instrumentation.uiAutomation.injectInputEvent(event, true))
                event.recycle()
            }
            home.awaitUpdate(start)
            (SystemClock.uptimeMillis() - start).also { toUpdate += home.shown() - start }
        })
        Log.i("WidgetUpdateTest", "of which until the widget's app had updated it: $toUpdate ms")
    }

    private companion object {
        const val LIMIT_MS = 250L
    }
}
