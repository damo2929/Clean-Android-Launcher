// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

data class Settings(
    val columns: Int = GridConfig.DEFAULT_COLUMNS,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Take the colours from the wallpaper. */
    val deviceColours: Boolean = true,
)
