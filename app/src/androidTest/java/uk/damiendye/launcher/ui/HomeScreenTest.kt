// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.GridView
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import uk.damiendye.launcher.R
import uk.damiendye.launcher.core.AppSections
import uk.damiendye.launcher.core.Settings
import uk.damiendye.launcher.core.ShortcutBar
import uk.damiendye.launcher.data.AppSource
import uk.damiendye.launcher.data.LauncherPrefs
import uk.damiendye.launcher.data.SettingsStore
import uk.damiendye.launcher.data.ShortcutBarStore

/** F18, F24, F34, F36, F37 and N6. Clears the launcher's real settings, so run it on an emulator. */
@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val prefs = LauncherPrefs.open(context)

    @Before @After
    fun clearSettings() { prefs.edit().clear().commit() }

    private fun withHome(block: (ActivityScenario<MainActivity>) -> Unit) =
        ActivityScenario.launch<MainActivity>(homeIntent()).use(block)

    /** As the Home button does it. Opened like an ordinary app, Android 12 would keep it apart from the home screen. */
    private fun homeIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        .setClass(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun ActivityScenario<MainActivity>.appListVisibility(): Int {
        var visibility = -1
        onActivity { visibility = it.findViewById<View>(R.id.app_list).visibility }
        return visibility
    }

    private fun ActivityScenario<MainActivity>.openAppList() =
        onActivity { it.findViewById<View>(R.id.apps_button).performClick() }

    private fun pressHome() {
        context.startActivity(homeIntent())
        instrumentation.waitForIdleSync()
    }

    @Test
    fun appListOpensAndBackClosesIt() = withHome { home ->
        assertEquals(View.GONE, home.appListVisibility())
        home.openAppList()
        assertEquals(View.VISIBLE, home.appListVisibility())

        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        instrumentation.waitForIdleSync()
        assertEquals(View.GONE, home.appListVisibility())
    }

    @Test
    fun homeButtonClosesTheAppListWithoutRecreatingTheScreen() = withHome { home ->
        var before: MainActivity? = null
        home.onActivity { before = it }
        home.openAppList()

        pressHome()

        assertEquals(View.GONE, home.appListVisibility())
        home.onActivity { assertSame(before, it) }
    }

    /** A menu is a window of its own, so the home screen loses the focus while one is open. */
    private fun ActivityScenario<MainActivity>.waitForFocus(wanted: Boolean): Boolean {
        val deadline = SystemClock.uptimeMillis() + 5_000
        var focused = !wanted
        while (focused != wanted && SystemClock.uptimeMillis() < deadline) {
            onActivity { focused = it.hasWindowFocus() }
            if (focused != wanted) SystemClock.sleep(50)
        }
        return focused == wanted
    }

    @Test
    fun homeButtonClosesAnOpenMenu() = withHome { home ->
        assertTrue("the home screen is not in front", home.waitForFocus(true))
        home.onActivity { it.findViewById<View>(R.id.apps_button).performLongClick() }
        assertTrue("the menu did not open", home.waitForFocus(false))

        pressHome()
        assertTrue("the menu is still open", home.waitForFocus(true))
    }

    @Test
    fun appListUsesTheChosenNumberOfColumns() {
        SettingsStore(prefs).save(Settings(columns = 7))
        withHome { home ->
            home.openAppList()
            instrumentation.waitForIdleSync()
            home.onActivity { assertEquals(7, it.findViewById<GridView>(R.id.app_grid).numColumns) }
        }
    }

    @Test
    fun shortcutBarShowsTheChosenApps() {
        val chosen = AppSource(context).load().take(2)
        ShortcutBarStore(prefs).save(ShortcutBar(chosen.map { it.key }))
        withHome { home ->
            home.onActivity { activity ->
                val bar = activity.findViewById<ViewGroup>(R.id.shortcut_bar)
                val names = (0 until bar.childCount).map { bar.getChildAt(it).contentDescription.toString() }
                assertEquals(chosen.map { it.label }, names)
            }
        }
    }

    /** Opens the app list and waits for the apps, which load in the background. */
    private fun ActivityScenario<MainActivity>.openLoadedAppList() {
        openAppList()
        val deadline = SystemClock.uptimeMillis() + 10_000
        var loaded = false
        while (!loaded && SystemClock.uptimeMillis() < deadline) {
            instrumentation.waitForIdleSync()
            onActivity { loaded = it.findViewById<GridView>(R.id.app_grid).childCount > 0 }
            if (!loaded) SystemClock.sleep(50)
        }
        assertTrue("the app list stayed empty", loaded)
    }

    private fun GridView.shownTexts() =
        (0 until childCount).map { getChildAt(it) }.filter { it.isShown }.map { (it as TextView).text.toString() }

    private fun expectedLetters() = AppSections
        .group(AppSource(context).load(), Locale.getDefault()) { it.label }.map { it.letter }

    private fun tapLetter(strip: LetterStrip, index: Int) {
        val y = strip.height * (index + 0.5f) / strip.letters.size
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val now = SystemClock.uptimeMillis()
            MotionEvent.obtain(now, now, action, strip.width / 2f, y, 0).let {
                strip.dispatchTouchEvent(it)
                it.recycle()
            }
        }
    }

    @Test
    fun appListStartsWithALetterHeading() = withHome { home ->
        home.openLoadedAppList()
        home.onActivity {
            val letters = expectedLetters()
            assertEquals(letters, it.findViewById<LetterStrip>(R.id.letter_strip).letters)
            assertEquals(letters.first(), it.findViewById<GridView>(R.id.app_grid).shownTexts().first())
        }
    }

    @Test
    fun tappingALetterJumpsToIt() {
        // Few columns make a long list, so there is something to jump over.
        SettingsStore(prefs).save(Settings(columns = 3))
        instrumentation.setInTouchMode(true) // As it is after any real tap.
        withHome { home ->
            home.openLoadedAppList()
            val letters = expectedLetters()
            home.onActivity { tapLetter(it.findViewById(R.id.letter_strip), letters.lastIndex) }
            instrumentation.waitForIdleSync()
            home.onActivity {
                val shown = it.findViewById<GridView>(R.id.app_grid).shownTexts()
                assertTrue("${letters.last()} is not in $shown", letters.last() in shown)
                assertFalse("the list did not move", letters.first() in shown)
                tapLetter(it.findViewById(R.id.letter_strip), 1)
            }
            instrumentation.waitForIdleSync()
            home.onActivity {
                assertEquals(letters[1], it.findViewById<GridView>(R.id.app_grid).shownTexts().first())
            }
        }
    }

    @Test
    fun searchResultsHaveNoHeadingsOrStrip() = withHome { home ->
        home.openLoadedAppList()
        val app = AppSource(context).load().last()
        home.onActivity { it.findViewById<EditText>(R.id.app_search).setText(app.label) }
        instrumentation.waitForIdleSync()
        home.onActivity {
            assertEquals(app.label, it.findViewById<GridView>(R.id.app_grid).shownTexts().first())
            assertEquals(View.GONE, it.findViewById<View>(R.id.letter_strip).visibility)
            it.findViewById<EditText>(R.id.app_search).setText("")
        }
        instrumentation.waitForIdleSync()
        home.onActivity { assertEquals(View.VISIBLE, it.findViewById<View>(R.id.letter_strip).visibility) }
    }
}
