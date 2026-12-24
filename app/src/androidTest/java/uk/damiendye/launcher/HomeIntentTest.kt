// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import uk.damiendye.launcher.ui.MainActivity

/** F1: Android offers the launcher as a home app. */
@RunWith(AndroidJUnit4::class)
class HomeIntentTest {
    @Test
    fun homeIntentResolvesToMainActivity() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(context.packageName)
        assertEquals(MainActivity::class.java.name, home.resolveActivity(context.packageManager)?.className)
    }
}
