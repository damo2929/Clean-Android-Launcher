// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import uk.damiendye.launcher.core.AppKey
import uk.damiendye.launcher.core.ShortcutBar

/** The device's own phone, messages, browser and camera apps, for the first run (F27). */
class DefaultShortcuts(context: Context) {
    private val packages = context.packageManager
    private val apps = AppSource(context)

    fun resolve(): ShortcutBar = ShortcutBar.ofDefaults(
        listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://")).addCategory(Intent.CATEGORY_BROWSABLE),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        ).map(::appFor),
    )

    private fun appFor(intent: Intent): AppKey? {
        val matches = packages.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        // With no default chosen, Android answers with its own "choose an app" screen, which is not in
        // the matches. Then prefer an app that came with the device.
        val chosen = packages.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
        val candidates = matches.map { it.activityInfo }.sortedByDescending {
            when {
                it.packageName == chosen?.packageName -> 2
                it.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0 -> 1
                else -> 0
            }
        }
        return candidates.firstNotNullOfOrNull { apps.findInPackage(it.packageName, it.name) }
    }
}
