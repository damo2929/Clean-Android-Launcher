// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uk.damiendye.launcher.TestPrefs
import uk.damiendye.launcher.core.PlacedWidget
import uk.damiendye.launcher.core.WidgetLayout

/** F9: widgets and their order are kept. */
@RunWith(AndroidJUnit4::class)
class WidgetLayoutStoreTest {
    @get:Rule val prefs = TestPrefs()

    @Test
    fun firstRunHasNoWidgets() {
        assertEquals(WidgetLayout(), WidgetLayoutStore(prefs.open()).load())
    }

    @Test
    fun widgetsAreReadBackInOrderByANewStore() {
        val layout = WidgetLayout(listOf(PlacedWidget(9, 120), PlacedWidget(4, 200)))
        WidgetLayoutStore(prefs.open()).save(layout)
        assertEquals(layout, WidgetLayoutStore(prefs.open()).load())
    }
}
