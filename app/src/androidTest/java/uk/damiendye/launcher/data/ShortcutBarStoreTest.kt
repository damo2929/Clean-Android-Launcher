// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uk.damiendye.launcher.TestPrefs
import uk.damiendye.launcher.core.AppKey
import uk.damiendye.launcher.core.ShortcutBar

/** F27 and F28: defaults are used once, then only what the user chose. */
@RunWith(AndroidJUnit4::class)
class ShortcutBarStoreTest {
    @get:Rule val prefs = TestPrefs()

    private val phone = AppKey("com.example.phone", "com.example.phone.Main", 0)
    private val camera = AppKey("com.example.camera", "com.example.camera.Main", 0)

    private fun mustNotAskForDefaults(): ShortcutBar {
        fail("Defaults were requested after the shortcut bar had been set")
        return ShortcutBar()
    }

    @Test
    fun firstRunUsesAndSavesTheDefaults() {
        val defaults = ShortcutBar(listOf(phone, camera))
        assertEquals(defaults, ShortcutBarStore(prefs.open()).load { defaults })
        assertEquals(defaults, ShortcutBarStore(prefs.open()).load(::mustNotAskForDefaults))
    }

    @Test
    fun emptiedBarStaysEmpty() {
        ShortcutBarStore(prefs.open()).save(ShortcutBar())
        assertEquals(ShortcutBar(), ShortcutBarStore(prefs.open()).load(::mustNotAskForDefaults))
    }

    @Test
    fun shortcutsAreReadBackInOrderByANewStore() {
        val bar = ShortcutBar(listOf(camera, phone))
        ShortcutBarStore(prefs.open()).save(bar)
        assertEquals(bar, ShortcutBarStore(prefs.open()).load(::mustNotAskForDefaults))
    }
}
