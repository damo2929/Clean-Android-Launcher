// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import uk.damiendye.launcher.ui.SettingsActivity

/** F11, F13 and F17. */
@RunWith(AndroidJUnit4::class)
class AppSourceTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val source = AppSource(context)

    @Test
    fun listsTheSystemSettingsApp() {
        val settings = Intent(Settings.ACTION_SETTINGS).resolveActivity(context.packageManager).packageName
        assertTrue(source.load().any { it.key.packageName == settings })
    }

    @Test
    fun listsLauncherSettings() {
        assertTrue(hasLauncherSettings())
    }

    @Test
    fun everyAppHasANameAndAppearsOnce() {
        val apps = source.load()
        assertFalse(apps.any { it.label.isBlank() })
        assertEquals(apps.map { it.key }.distinct(), apps.map { it.key })
    }

    /** Hides and restores the launcher's own Settings entry, the one app change a test may make by itself. */
    @Test
    fun reportsAppChanges() {
        val changed = CountDownLatch(1)
        onMain { source.start { changed.countDown() } }
        try {
            setSettingsEntry(PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
            // Usually well under a second, but Android delays these messages just after it has started.
            val start = SystemClock.elapsedRealtime()
            assertTrue("no change reported", changed.await(60, TimeUnit.SECONDS))
            Log.i("AppSourceTest", "change reported after ${SystemClock.elapsedRealtime() - start} ms")
            assertFalse(hasLauncherSettings())
        } finally {
            onMain { source.stop() }
            setSettingsEntry(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        }
    }

    private fun hasLauncherSettings() =
        source.load().any { it.key.className == SettingsActivity::class.java.name }

    private fun setSettingsEntry(state: Int) = context.packageManager.setComponentEnabledSetting(
        ComponentName(context, SettingsActivity::class.java), state, PackageManager.DONT_KILL_APP,
    )

    private fun onMain(block: () -> Unit) =
        InstrumentationRegistry.getInstrumentation().runOnMainSync(block)
}
