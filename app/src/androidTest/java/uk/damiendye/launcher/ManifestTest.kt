// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** N2 and N4: nothing in the manifest allows network access or background work. */
@RunWith(AndroidJUnit4::class)
class ManifestTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val info = context.packageManager.getPackageInfo(
        context.packageName,
        PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS,
    )

    /** An exact list, so any new permission has to be a deliberate decision. */
    @Test
    fun onlyTheUninstallPermissionIsRequested() {
        assertEquals(
            listOf("android.permission.REQUEST_DELETE_PACKAGES"),
            info.requestedPermissions.orEmpty().toList(),
        )
    }

    @Test
    fun thereAreNoBackgroundComponents() {
        assertEquals(0, info.services.orEmpty().size)
        assertEquals(0, info.receivers.orEmpty().size)
        assertEquals(0, info.providers.orEmpty().size)
    }
}
