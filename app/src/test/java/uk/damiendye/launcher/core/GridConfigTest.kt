// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** F18: 3 to 8 icons per row, default 5. */
class GridConfigTest {

    @Test
    fun `default is five columns`() {
        assertEquals(5, GridConfig.DEFAULT_COLUMNS)
        assertEquals(5, Settings().columns)
    }

    @Test
    fun `every allowed column count is kept`() {
        for (columns in 3..8) assertEquals(columns, GridConfig.clampColumns(columns))
    }

    @Test
    fun `column counts outside the range go to the nearest limit`() {
        assertEquals(3, GridConfig.clampColumns(2))
        assertEquals(3, GridConfig.clampColumns(-1))
        assertEquals(8, GridConfig.clampColumns(9))
        assertEquals(8, GridConfig.clampColumns(Int.MAX_VALUE))
    }

    @Test
    fun `icons always fit inside their cell`() {
        // 320dp is a small phone, 1280dp a tablet in landscape.
        for (screenDp in listOf(320, 360, 411, 600, 1280)) {
            for (columns in 3..8) {
                val cell = screenDp / columns
                val icon = GridConfig.iconSizeDp(cell)
                assertTrue("icon $icon in cell $cell", icon in 1..cell)
            }
        }
    }

    @Test
    fun `icon size stays between 32 and 72 dp`() {
        assertEquals(32, GridConfig.iconSizeDp(40))
        assertEquals(72, GridConfig.iconSizeDp(400))
    }

    @Test
    fun `wider cells never give smaller icons`() {
        val sizes = (40..400).map(GridConfig::iconSizeDp)
        assertEquals(sizes.sorted(), sizes)
    }
}
