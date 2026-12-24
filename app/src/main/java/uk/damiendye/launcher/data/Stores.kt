// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.data

import android.content.Context
import android.content.SharedPreferences
import uk.damiendye.launcher.core.GridConfig
import uk.damiendye.launcher.core.Settings
import uk.damiendye.launcher.core.ShortcutBar
import uk.damiendye.launcher.core.ThemeResolver
import uk.damiendye.launcher.core.WidgetLayout

/** The launcher's one preferences file. The stores below each own different keys in it. */
object LauncherPrefs {
    fun open(context: Context): SharedPreferences = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
}

class SettingsStore(private val prefs: SharedPreferences) {

    fun load(): Settings {
        val defaults = Settings()
        return Settings(
            columns = GridConfig.clampColumns(prefs.getInt(COLUMNS, defaults.columns)),
            themeMode = ThemeResolver.fromStored(prefs.getString(THEME, null)),
            deviceColours = prefs.getBoolean(DEVICE_COLOURS, defaults.deviceColours),
        )
    }

    fun save(settings: Settings) = prefs.edit()
        .putInt(COLUMNS, settings.columns)
        .putString(THEME, ThemeResolver.toStored(settings.themeMode))
        .putBoolean(DEVICE_COLOURS, settings.deviceColours)
        .apply()

    private companion object {
        const val COLUMNS = "columns"
        const val THEME = "theme"
        const val DEVICE_COLOURS = "device_colours"
    }
}

class WidgetLayoutStore(private val prefs: SharedPreferences) {

    fun load(): WidgetLayout = WidgetLayout.decode(prefs.getString(WIDGETS, null))

    fun save(layout: WidgetLayout) = prefs.edit().putString(WIDGETS, layout.encode()).apply()

    private companion object { const val WIDGETS = "widgets" }
}

class ShortcutBarStore(private val prefs: SharedPreferences) {

    /** On first run asks for the [defaults] and saves them. An emptied bar is stored, so it stays empty (F27). */
    fun load(defaults: () -> ShortcutBar): ShortcutBar =
        prefs.getString(SHORTCUTS, null)?.let(ShortcutBar::decode) ?: defaults().also(::save)

    fun save(bar: ShortcutBar) = prefs.edit().putString(SHORTCUTS, bar.encode()).apply()

    private companion object { const val SHORTCUTS = "shortcuts" }
}
