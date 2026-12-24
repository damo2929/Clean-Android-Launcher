// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher

import android.app.Application
import android.content.ComponentCallbacks2
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import uk.damiendye.launcher.data.AppEntry
import uk.damiendye.launcher.data.AppSource
import uk.damiendye.launcher.data.IconCache

/** Holds what should outlive a screen, so rotating or changing theme does not load everything again. */
class LauncherApp : Application() {

    /** One background thread, which ends by itself when there is nothing to do (N2). */
    val worker: Executor = ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, LinkedBlockingQueue<Runnable>())
        .apply { allowCoreThreadTimeOut(true) }

    val appSource by lazy { AppSource(this) }
    val icons by lazy { IconCache(this, worker) }

    /** The last loaded app list. Main thread only. */
    var apps: List<AppEntry> = emptyList()

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) icons.clear()
    }
}
