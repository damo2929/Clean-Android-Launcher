// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** F27: the first-run shortcuts are real apps on this device. */
@RunWith(AndroidJUnit4::class)
class DefaultShortcutsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun defaultsAreLaunchableApps() {
        val launchable = AppSource(context).load().map { it.key }.toSet()
        val defaults = DefaultShortcuts(context).resolve().apps

        // Every stock emulator image has at least one of phone, messages, browser and camera.
        assertTrue("no defaults found", defaults.isNotEmpty())
        assertEquals("defaults that cannot be launched", emptyList<Any>(), defaults.filterNot { it in launchable })
    }
}
