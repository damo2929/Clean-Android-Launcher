// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.app.Activity
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.GridView
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import uk.damiendye.launcher.R

/** N1: the launcher has no animations of its own. */
@RunWith(AndroidJUnit4::class)
class NoAnimationTest {

    private fun assertNoWindowAnimation(activity: Activity) {
        val attributes = activity.theme.obtainStyledAttributes(intArrayOf(android.R.attr.windowAnimationStyle))
        try {
            assertEquals(0, attributes.getResourceId(0, 0))
        } finally {
            attributes.recycle()
        }
    }

    @Test
    fun homeHasNoWindowAnimation() {
        ActivityScenario.launch(MainActivity::class.java).use { it.onActivity(::assertNoWindowAnimation) }
    }

    @Test
    fun settingsHasNoWindowAnimation() {
        ActivityScenario.launch(SettingsActivity::class.java).use { it.onActivity(::assertNoWindowAnimation) }
    }

    @Test
    fun appGridHasNoLayoutAnimationOrRipple() {
        ActivityScenario.launch(MainActivity::class.java).use { home ->
            home.onActivity {
                val grid = it.findViewById<GridView>(R.id.app_grid)
                assertNull(grid.layoutAnimation)
                assertNull(grid.layoutTransition)
                assertFalse(grid.selector is RippleDrawable)
            }
        }
    }

    /** Android's own buttons lift when pressed, and its lists ripple. */
    @Test
    fun nothingAnimatesWhenPressed() {
        fun check(view: View) {
            val name = "${view.javaClass.simpleName} ${view.contentDescription ?: (view as? TextView)?.text}"
            assertNull("$name lifts when pressed", view.stateListAnimator)
            assertFalse("$name has a ripple", view.background is RippleDrawable)
            if (view is ViewGroup) (0 until view.childCount).forEach { check(view.getChildAt(it)) }
        }
        ActivityScenario.launch(MainActivity::class.java).use { home -> home.onActivity { check(it.findViewById(R.id.root)) } }
        ActivityScenario.launch(SettingsActivity::class.java).use { s -> s.onActivity { check(it.findViewById(R.id.root)) } }
    }
}
