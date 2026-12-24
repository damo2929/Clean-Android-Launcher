// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import uk.damiendye.launcher.R
import uk.damiendye.launcher.data.LauncherPrefs

/** F19 and F20: a theme chosen in Settings reaches the home screen, every time. */
@RunWith(AndroidJUnit4::class)
class ThemeSwitchTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Before @After
    fun followDevice() {
        choose(SYSTEM) // Android remembers the night mode itself, so clearing the settings is not enough.
        LauncherPrefs.open(context).edit().clear().commit()
    }

    private fun choose(index: Int) {
        ActivityScenario.launch(SettingsActivity::class.java).use { settings ->
            settings.onActivity { it.findViewById<ViewGroup>(R.id.theme).getChildAt(index).performClick() }
            instrumentation.waitForIdleSync()
        }
    }

    private fun Configuration.isNight() =
        uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    /** What the home screen really looks like, not just what it was told. */
    private fun ActivityScenario<MainActivity>.isDrawnDark(): Boolean {
        var dark = false
        onActivity {
            val background = it.findViewById<View>(R.id.app_list).background
            dark = (background as android.graphics.drawable.ColorDrawable).color.let(android.graphics.Color::luminance) < 0.5f
        }
        return dark
    }

    @Test
    fun homeFollowsEveryChange() {
        val device = Resources.getSystem().configuration.isNight()
        ActivityScenario.launch(MainActivity::class.java).use { home ->
            val steps = listOf(DARK to true, LIGHT to false, DARK to true, SYSTEM to device, LIGHT to false, DARK to true)
            steps.forEachIndexed { step, (choice, dark) ->
                choose(choice)
                val deadline = SystemClock.uptimeMillis() + 5_000
                while (home.isDrawnDark() != dark && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50)
                assertEquals("step $step", dark, home.isDrawnDark())
            }
        }
    }

    private companion object {
        const val SYSTEM = 0
        const val LIGHT = 1
        const val DARK = 2
    }
}
