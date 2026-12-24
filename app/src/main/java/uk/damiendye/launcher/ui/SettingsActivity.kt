// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings as SystemSettings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import uk.damiendye.launcher.R
import uk.damiendye.launcher.core.GridConfig
import uk.damiendye.launcher.core.Settings
import uk.damiendye.launcher.core.ThemeMode

/** F17 to F22, and the shortcut editor (F26). */
class SettingsActivity : LauncherActivity() {

    private lateinit var shortcuts: ShortcutEditor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        drawBehindSystemBars(findViewById(R.id.root))

        val columns = (GridConfig.MIN_COLUMNS..GridConfig.MAX_COLUMNS).toList()
        choices(R.id.columns, columns.map(Int::toString), columns.indexOf(settings.columns)) {
            save(settings.copy(columns = columns[it]))
            showSample()
        }
        showSample()

        val modes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)
        val modeNames = listOf(
            R.string.settings_theme_device, R.string.settings_theme_light, R.string.settings_theme_dark,
        ).map(::getString)
        choices(R.id.theme, modeNames, modes.indexOf(settings.themeMode)) {
            save(settings.copy(themeMode = modes[it]))
            applyNightMode(modes[it])
        }

        val onOff = listOf(getString(R.string.settings_on), getString(R.string.settings_off))
        choices(R.id.device_colours, onOff, if (settings.deviceColours) 0 else 1) {
            save(settings.copy(deviceColours = it == 0))
            recreate()
        }

        shortcuts = ShortcutEditor(this, PICK_SHORTCUT, onChanged = ::showShortcuts)
        findViewById<View>(R.id.default_home).setOnClickListener { openHomeSettings() }
    }

    override fun onStart() {
        super.onStart()
        showShortcuts() // An app may have been uninstalled in the meantime.
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == PICK_SHORTCUT) shortcuts.onActivityResult(resultCode, data)
    }

    private fun save(new: Settings) {
        settings = new
        settingsStore.save(new)
    }

    /** A row of buttons of which one is selected. */
    private fun choices(row: Int, names: List<String>, selected: Int, onChoose: (Int) -> Unit) {
        val buttons = names.map(::tile)
        buttons.forEachIndexed { index, button ->
            button.isSelected = index == selected
            button.setPadding(0, 0, 0, 0)
            button.setOnClickListener {
                if (button.isSelected) return@setOnClickListener
                buttons.forEach { it.isSelected = it === button }
                onChoose(index)
            }
            val params = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            params.setMargins(dp(2), 0, dp(2), 0)
            findViewById<ViewGroup>(row).addView(button, params)
        }
    }

    private fun tile(name: String) = Button(this, null, 0, R.style.Tile).apply { text = name }

    /** A row of dots at the size icons will have. */
    private fun showSample() {
        val sample = findViewById<LinearLayout>(R.id.columns_sample)
        val iconPx = dp(GridConfig.iconSizeDp(resources.configuration.screenWidthDp / settings.columns))
        sample.removeAllViews()
        repeat(settings.columns) {
            val cell = android.widget.FrameLayout(this)
            val dot = View(this).apply { setBackgroundResource(R.drawable.sample_icon) }
            cell.addView(dot, android.widget.FrameLayout.LayoutParams(iconPx, iconPx, Gravity.CENTER))
            sample.addView(cell, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        }
    }

    private fun showShortcuts() {
        val list = findViewById<LinearLayout>(R.id.shortcuts)
        list.removeAllViews()
        fun row(name: String, onClick: () -> Unit) {
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            params.bottomMargin = dp(6)
            list.addView(tile(name).apply { setOnClickListener { onClick() } }, params)
        }
        val bar = shortcuts.load()
        for (key in bar.apps) {
            val name = app.appSource.find(key)?.label ?: key.packageName
            row(name) { shortcuts.showMenu(key, name) }
        }
        if (!bar.isFull) row("+ " + getString(R.string.shortcut_add)) { shortcuts.add() }
    }

    private fun openHomeSettings() = try {
        startActivity(Intent(SystemSettings.ACTION_HOME_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(SystemSettings.ACTION_SETTINGS))
    }

    private companion object { const val PICK_SHORTCUT = 1 }
}
