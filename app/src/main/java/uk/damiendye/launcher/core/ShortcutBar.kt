// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

/** Identifies a launchable app. [profileId] is the user's serial number, which is stable across reboots. */
data class AppKey(val packageName: String, val className: String, val profileId: Long) {

    /** "package/class/profile" */
    fun encode(): String = "$packageName/$className/$profileId"

    companion object {
        fun decode(stored: String?): AppKey? {
            val parts = stored.orEmpty().split('/')
            if (parts.size != 3 || parts[0].isEmpty() || parts[1].isEmpty()) return null
            return AppKey(parts[0], parts[1], parts[2].toLongOrNull() ?: return null)
        }
    }
}

/** The user's app shortcuts at the bottom of the home screen, in order. Every change returns a new bar. */
data class ShortcutBar(val apps: List<AppKey> = emptyList()) {

    val isFull: Boolean get() = apps.size >= MAX_SHORTCUTS

    fun add(app: AppKey) = if (isFull || app in apps) this else ShortcutBar(apps + app)

    fun replace(old: AppKey, new: AppKey) =
        if (new in apps) this else ShortcutBar(apps.map { if (it == old) new else it })

    fun remove(app: AppKey) = ShortcutBar(apps - app)

    /** Moves a shortcut [delta] places towards the end (negative: towards the start). */
    fun move(app: AppKey, delta: Int) = ShortcutBar(apps.moved(apps.indexOf(app), delta))

    fun removePackage(packageName: String, profileId: Long) =
        ShortcutBar(apps.filterNot { it.packageName == packageName && it.profileId == profileId })

    /**
     * Drops apps that are gone, but keeps those whose profile is paused and so cannot be checked (F29).
     * A profile that was removed is not in [pausedProfiles], so its shortcuts go.
     */
    fun reconcile(installed: Set<AppKey>, pausedProfiles: Set<Long>) =
        ShortcutBar(apps.filter { it in installed || it.profileId in pausedProfiles })

    fun encode(): String = apps.joinToString(";") { it.encode() }

    companion object {
        const val MAX_SHORTCUTS = 5

        /** Builds a bar from what was found, leaving out missing (null) and repeated apps. */
        fun ofDefaults(candidates: List<AppKey?>) =
            ShortcutBar(candidates.filterNotNull().distinct().take(MAX_SHORTCUTS))

        fun decode(stored: String?) = ofDefaults(stored.orEmpty().split(';').map(AppKey::decode))
    }
}
