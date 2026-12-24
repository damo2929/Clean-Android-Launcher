// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** F19 and F20: follow the device, or force light or dark. */
class ThemeResolverTest {

    @Test
    fun `default is to follow the device`() {
        assertEquals(ThemeMode.SYSTEM, Settings().themeMode)
    }

    @Test
    fun `follow device matches the device setting`() {
        assertTrue(ThemeResolver.isDark(ThemeMode.SYSTEM, systemIsDark = true))
        assertFalse(ThemeResolver.isDark(ThemeMode.SYSTEM, systemIsDark = false))
    }

    @Test
    fun `light ignores the device setting`() {
        assertFalse(ThemeResolver.isDark(ThemeMode.LIGHT, systemIsDark = true))
        assertFalse(ThemeResolver.isDark(ThemeMode.LIGHT, systemIsDark = false))
    }

    @Test
    fun `dark ignores the device setting`() {
        assertTrue(ThemeResolver.isDark(ThemeMode.DARK, systemIsDark = true))
        assertTrue(ThemeResolver.isDark(ThemeMode.DARK, systemIsDark = false))
    }

    @Test
    fun `every mode survives being stored`() {
        for (mode in ThemeMode.entries) {
            assertEquals(mode, ThemeResolver.fromStored(ThemeResolver.toStored(mode)))
        }
    }

    @Test
    fun `missing or unknown stored value follows the device`() {
        for (stored in listOf(null, "", "PURPLE")) {
            assertEquals(ThemeMode.SYSTEM, ThemeResolver.fromStored(stored))
        }
    }
}
