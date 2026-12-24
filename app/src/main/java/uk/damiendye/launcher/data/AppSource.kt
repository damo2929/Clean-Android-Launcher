// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.data

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import java.util.Locale
import uk.damiendye.launcher.core.AppFilter
import uk.damiendye.launcher.core.AppKey

class AppEntry(val key: AppKey, val label: String, val info: LauncherActivityInfo) {
    /** Apps built into the device cannot be uninstalled. */
    val isSystem: Boolean get() = info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0
}

/** The apps on this device, in every profile of the user (F11 to F13, F16). */
class AppSource(context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private var callback: LauncherApps.Callback? = null

    /** Every launchable app, sorted by name. Takes a while, so call it off the main thread. */
    fun load(): List<AppEntry> {
        val apps = launcherApps.profiles
            .flatMap { launcherApps.getActivityList(null, it) }
            .map(::entry)
            .distinctBy { it.key }
        return AppFilter.sort(apps, Locale.getDefault()) { it.label }
    }

    /** One app, or null if it cannot be launched now. Quick enough for the main thread. */
    fun find(key: AppKey): AppEntry? {
        val user = userOf(key.profileId) ?: return null
        return try {
            launcherApps.resolveActivity(Intent().setComponent(key.component()), user)?.let(::entry)
        } catch (_: SecurityException) {
            null
        }
    }

    /** The first launchable activity of a package in the user's own profile, preferring [className]. */
    fun findInPackage(packageName: String, className: String): AppKey? {
        val activities = launcherApps.getActivityList(packageName, android.os.Process.myUserHandle())
        return (activities.firstOrNull { it.componentName.className == className } ?: activities.firstOrNull())
            ?.let { entry(it).key }
    }

    /** True while the package is on the device, even if its storage is missing or it is switched off (F29). */
    fun isInstalled(key: AppKey): Boolean {
        val user = userOf(key.profileId) ?: return false
        return try {
            val info = launcherApps.getApplicationInfo(key.packageName, PackageManager.MATCH_UNINSTALLED_PACKAGES, user)
            info != null && info.flags and ApplicationInfo.FLAG_INSTALLED != 0
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: SecurityException) {
            true // The profile cannot be asked right now, so assume nothing changed.
        }
    }

    /** Every profile, and whether it is paused: switched off or still locked. */
    fun profiles(): Map<Long, Boolean> = launcherApps.profiles.associate {
        users.getSerialNumberForUser(it) to (users.isQuietModeEnabled(it) || !users.isUserUnlocked(it))
    }

    /** Returns false if the app could not be opened. */
    fun launch(key: AppKey, sourceBounds: Rect?, options: Bundle?): Boolean =
        withUser(key) { launcherApps.startMainActivity(key.component(), it, sourceBounds, options) }

    fun showAppInfo(key: AppKey, options: Bundle?): Boolean =
        withUser(key) { launcherApps.startAppDetailsActivity(key.component(), it, null, options) }

    fun userOf(profileId: Long): UserHandle? = users.getUserForSerialNumber(profileId)

    /**
     * Listens until [stop]; both callbacks run on the main thread. [onPackage] is told which package
     * changed and whether it was uninstalled; [onChange] then says the list is out of date.
     */
    fun start(
        onPackage: (packageName: String, profileId: Long, removed: Boolean) -> Unit = { _, _, _ -> },
        onChange: () -> Unit,
    ) {
        stop()
        val listener = object : LauncherApps.Callback() {
            private fun changed(packages: Array<out String>, user: UserHandle, removed: Boolean = false) {
                val profile = users.getSerialNumberForUser(user)
                packages.forEach { onPackage(it, profile, removed) }
                onChange()
            }

            override fun onPackageRemoved(packageName: String, user: UserHandle) =
                changed(arrayOf(packageName), user, removed = true)
            override fun onPackageAdded(packageName: String, user: UserHandle) = changed(arrayOf(packageName), user)
            override fun onPackageChanged(packageName: String, user: UserHandle) = changed(arrayOf(packageName), user)
            override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
                changed(packageNames, user)
            override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) =
                changed(packageNames, user)
            override fun onPackagesSuspended(packageNames: Array<out String>, user: UserHandle) =
                changed(packageNames, user)
            override fun onPackagesUnsuspended(packageNames: Array<out String>, user: UserHandle) =
                changed(packageNames, user)
        }
        launcherApps.registerCallback(listener, Handler(Looper.getMainLooper()))
        callback = listener
    }

    fun stop() {
        callback?.let(launcherApps::unregisterCallback)
        callback = null
    }

    private fun entry(info: LauncherActivityInfo): AppEntry {
        val name = info.componentName
        val key = AppKey(name.packageName, name.className, users.getSerialNumberForUser(info.user))
        return AppEntry(key, info.label?.toString().orEmpty().ifBlank { name.packageName }, info)
    }

    private fun withUser(key: AppKey, action: (UserHandle) -> Unit): Boolean {
        val user = userOf(key.profileId) ?: return false
        return try {
            action(user)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun AppKey.component() = ComponentName(packageName, className)
}
