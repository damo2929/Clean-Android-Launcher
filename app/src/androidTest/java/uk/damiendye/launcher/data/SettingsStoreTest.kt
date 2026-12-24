// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uk.damiendye.launcher.TestPrefs
import uk.damiendye.launcher.core.Settings
import uk.damiendye.launcher.core.ThemeMode

/** F18, F19, F21 and F23. */
@RunWith(AndroidJUnit4::class)
class SettingsStoreTest {
    @get:Rule val prefs = TestPrefs()

    @Test
    fun firstRunUsesTheDefaults() {
        assertEquals(
            Settings(columns = 5, themeMode = ThemeMode.SYSTEM, deviceColours = true),
            SettingsStore(prefs.open()).load(),
        )
    }

    @Test
    fun settingsAreReadBackByANewStore() {
        val chosen = Settings(columns = 7, themeMode = ThemeMode.DARK, deviceColours = false)
        SettingsStore(prefs.open()).save(chosen)
        assertEquals(chosen, SettingsStore(prefs.open()).load())
    }

    @Test
    fun outOfRangeColumnsAreCorrected() {
        val store = SettingsStore(prefs.open())
        store.save(Settings(columns = 99))
        assertEquals(8, store.load().columns)
    }
}
