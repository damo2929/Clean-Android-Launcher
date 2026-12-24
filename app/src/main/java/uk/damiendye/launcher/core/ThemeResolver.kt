// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

enum class ThemeMode { SYSTEM, LIGHT, DARK }

object ThemeResolver {
    fun isDark(mode: ThemeMode, systemIsDark: Boolean): Boolean = when (mode) {
        ThemeMode.SYSTEM -> systemIsDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // Explicit names, so R8 renaming or a refactor can never change what is stored.
    fun toStored(mode: ThemeMode): String = when (mode) {
        ThemeMode.SYSTEM -> "system"
        ThemeMode.LIGHT -> "light"
        ThemeMode.DARK -> "dark"
    }

    fun fromStored(stored: String?): ThemeMode =
        ThemeMode.entries.firstOrNull { toStored(it) == stored } ?: ThemeMode.SYSTEM
}
