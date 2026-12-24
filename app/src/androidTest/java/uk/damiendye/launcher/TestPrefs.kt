// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import org.junit.rules.ExternalResource

/** A preferences file used only by tests, so they never touch the launcher's own settings. */
class TestPrefs : ExternalResource() {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    fun open(): SharedPreferences = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    override fun before() = wipe()
    override fun after() = wipe()

    /** commit() waits for saves still being written, which would otherwise bring the deleted file back. */
    private fun wipe() {
        open().edit().clear().commit()
        context.deleteSharedPreferences(NAME)
    }

    private companion object { const val NAME = "launcher_test" }
}
