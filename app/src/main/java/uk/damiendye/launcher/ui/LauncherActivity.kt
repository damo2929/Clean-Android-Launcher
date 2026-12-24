// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.app.Activity
import android.app.ActivityOptions
import android.app.AlertDialog
import android.app.Dialog
import android.app.UiModeManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import uk.damiendye.launcher.LauncherApp
import uk.damiendye.launcher.R
import uk.damiendye.launcher.core.Settings
import uk.damiendye.launcher.core.ThemeMode
import uk.damiendye.launcher.core.ThemeResolver
import uk.damiendye.launcher.data.LauncherPrefs
import uk.damiendye.launcher.data.SettingsStore

/** What every screen shares: the chosen theme, no animations, and drawing behind the system bars. */
abstract class LauncherActivity : Activity() {

    protected val app get() = application as LauncherApp
    protected val settingsStore by lazy { SettingsStore(LauncherPrefs.open(this)) }

    private var menu: Dialog? = null

    /** The settings this screen was drawn with. */
    protected lateinit var settings: Settings

    protected val isDark: Boolean
        get() = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    /** Starts one of our own screens, or another app, with no animation of ours. */
    protected val noAnimation: Bundle get() = ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()

    override fun onCreate(savedInstanceState: Bundle?) {
        settings = settingsStore.load()
        // Android normally remembers this itself, so it is only sent again if the two disagree.
        if (ThemeResolver.isDark(settings.themeMode, isDark) != isDark) applyNightMode(settings.themeMode)
        if (settings.deviceColours) theme.applyStyle(R.style.ThemeOverlay_DeviceColours, true)
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
    }

    @Suppress("DEPRECATION") // Replaced by overrideActivityTransition on Android 14+.
    override fun finish() {
        super.finish()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) overridePendingTransition(0, 0)
    }

    override fun onDestroy() {
        closeMenu()
        super.onDestroy()
    }

    /** A plain list of actions. A dialog, because popup menus always animate. */
    fun showMenu(title: String?, actions: List<Pair<Int, () -> Unit>>) {
        closeMenu()
        menu = AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(actions.map { getString(it.first) }.toTypedArray()) { _, index -> actions[index].second() }
            .show()
    }

    fun closeMenu() {
        menu?.dismiss()
        menu = null
    }

    /** Sets the whole app's night mode, so hosted widgets follow it too. Android then redraws the screens itself. */
    protected fun applyNightMode(mode: ThemeMode) =
        getSystemService(UiModeManager::class.java).setApplicationNightMode(
            when (mode) {
                ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
            },
        )

    /** Draws behind the system bars, and keeps the contents of [views] clear of them and of the keyboard. */
    protected fun drawBehindSystemBars(vararg views: View) {
        window.setDecorFitsSystemWindows(false)
        window.decorView.setOnApplyWindowInsetsListener { _, insets ->
            val bars = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime(),
            )
            views.forEach { it.setPadding(bars.left, bars.top, bars.right, bars.bottom) }
            insets
        }
        setSystemBarIcons(dark = !isDark)
    }

    /** Dark icons for a light background, or light icons for a dark one. */
    protected fun setSystemBarIcons(dark: Boolean) {
        val both = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        window.insetsController?.setSystemBarsAppearance(if (dark) both else 0, both)
    }

    protected fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
