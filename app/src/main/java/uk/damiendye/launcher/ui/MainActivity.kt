// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.annotation.SuppressLint
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import android.window.OnBackInvokedDispatcher
import uk.damiendye.launcher.R
import uk.damiendye.launcher.core.AppKey
import uk.damiendye.launcher.data.AppEntry

/** The home screen, with the app list as a second view that is shown or hidden instantly. */
class MainActivity : LauncherActivity() {

    private lateinit var home: HomeLayout
    private lateinit var appList: View
    private lateinit var appGrid: AppGrid
    private lateinit var shortcutBar: LinearLayout
    private lateinit var widgets: HomeWidgets
    private lateinit var shortcuts: ShortcutEditor

    private var visible = false
    /** Apps changed while the home screen was hidden. The work waits until it is shown again (N2). */
    private var appsOutOfDate = true
    /** The profiles the list was loaded with. Adding, pausing or removing one is not reported app by app (F16). */
    private var loadedProfiles: Map<Long, Boolean> = emptyMap()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        home = findViewById(R.id.home)
        appList = findViewById(R.id.app_list)
        shortcutBar = findViewById(R.id.shortcut_bar)
        drawBehindSystemBars(home, appList)

        appGrid = AppGrid(appList, app.icons, onClick = { entry, view -> launch(entry.key, view) }, ::showAppMenu)
        appGrid.setColumns(settings.columns)
        appGrid.setApps(app.apps)

        shortcuts = ShortcutEditor(this, PICK_SHORTCUT, onChanged = ::showShortcuts)
        showShortcuts()

        val widgetArea = findViewById<LinearLayout>(R.id.widget_area)
        val hint = findViewById<View>(R.id.hint)
        widgets = HomeWidgets(
            this, widgetArea, findViewById(R.id.widget_overlay), findViewById(R.id.edit_bar), BIND_WIDGET, SET_UP_WIDGET,
            pendingId = savedInstanceState?.getInt(PENDING_WIDGET, 0)?.takeIf { it != 0 },
            onLayoutChanged = { hint.visibility = if (it.widgets.isEmpty()) View.VISIBLE else View.GONE },
        )
        widgetArea.setOnLongClickListener { showHomeMenu(); true }
        hint.setOnLongClickListener { showHomeMenu(); true }

        home.canSwipe = { !widgets.isEditing }
        home.onSwipeUp = ::openAppList
        findViewById<View>(R.id.apps_button).apply {
            setOnClickListener { openAppList() }
            setOnLongClickListener { showHomeMenu(); true }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, ::goHome)
        }
        app.appSource.start(
            onPackage = { packageName, profileId, removed ->
                app.icons.drop(packageName)
                if (removed) shortcuts.save(shortcuts.load().removePackage(packageName, profileId))
            },
            onChange = {
                appsOutOfDate = true
                if (visible) reloadApps()
            },
        )
    }

    override fun onStart() {
        super.onStart()
        val latest = settingsStore.load()
        // A change of theme needs nothing here: Android has already redrawn this screen for it.
        val redraw = latest.deviceColours != settings.deviceColours
        if (latest.columns != settings.columns) appGrid.setColumns(latest.columns)
        settings = latest
        if (redraw) {
            recreate()
            return
        }
        visible = true
        showShortcuts()
        widgets.start()
        updateSystemBarIcons()
        if (appsOutOfDate || app.appSource.profiles() != loadedProfiles) reloadApps()
    }

    override fun onStop() {
        super.onStop()
        if (visible) widgets.stop()
        visible = false
        goHome()
    }

    override fun onDestroy() {
        app.appSource.stop()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        widgets.pendingId?.let { outState.putInt(PENDING_WIDGET, it) }
    }

    /** The Home button was pressed while the launcher is already open (N6). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        goHome()
        findViewById<ScrollView>(R.id.widget_scroll).scrollTo(0, 0)
    }

    // Android 12; newer versions use the callback registered in onCreate. There is no call to
    // super, because Back must never close the home screen.
    @SuppressLint("GestureBackNavigation", "MissingSuperCall")
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() = goHome()

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val ok = resultCode == RESULT_OK
        when (requestCode) {
            PICK_WIDGET -> if (ok) WidgetPickerActivity.chosen(data)?.let(widgets::add)
            BIND_WIDGET -> widgets.onPermissionResult(ok)
            SET_UP_WIDGET -> widgets.onSetupResult(ok)
            PICK_SHORTCUT -> shortcuts.onActivityResult(resultCode, data)
        }
    }

    private fun openAppList() {
        widgets.stopEditing()
        appList.visibility = View.VISIBLE
        home.visibility = View.INVISIBLE
        updateSystemBarIcons()
    }

    /** Closes whatever is open on top of the home screen. */
    private fun goHome() {
        closeMenu()
        widgets.stopEditing()
        if (appList.visibility != View.VISIBLE) return
        appGrid.reset()
        appList.visibility = View.GONE
        home.visibility = View.VISIBLE
        updateSystemBarIcons()
    }

    /** Over the wallpaper the icons must suit the wallpaper; over the app list, the theme. */
    private fun updateSystemBarIcons() {
        val dark = when {
            appList.visibility == View.VISIBLE -> !isDark
            else -> {
                val colours = WallpaperManager.getInstance(this).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                (colours?.colorHints ?: 0) and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
            }
        }
        setSystemBarIcons(dark)
    }

    private fun reloadApps() {
        appsOutOfDate = false
        loadedProfiles = app.appSource.profiles()
        val paused = loadedProfiles.filterValues { it }.keys
        app.worker.execute {
            val source = app.appSource
            val loaded = source.load()
            runOnUiThread {
                app.apps = loaded
                if (isDestroyed) return@runOnUiThread
                appGrid.setApps(loaded)
                widgets.refresh()
                // Catches uninstalls that happened while the launcher was not running (F29).
                val bar = shortcuts.load()
                val installed = bar.apps.filterTo(mutableSetOf(), source::isInstalled)
                shortcuts.save(bar.reconcile(installed, paused))
                showShortcuts()
            }
        }
    }

    private fun showShortcuts() {
        shortcutBar.removeAllViews()
        for (key in shortcuts.load().apps) {
            val entry = app.appSource.find(key)
            val name = entry?.label ?: key.packageName
            val icon = ImageView(this).apply {
                contentDescription = name
                setBackgroundResource(R.drawable.pressed)
                scaleType = ImageView.ScaleType.CENTER
                setOnClickListener { launch(key, it) }
                setOnLongClickListener { shortcuts.showMenu(key, name); true }
            }
            if (entry != null) {
                app.icons.bind(icon, entry, dp(SHORTCUT_ICON_DP), icon::setImageBitmap)
            } else {
                // Installed but not available right now, for example in a paused work profile.
                icon.setImageDrawable(packageManager.defaultActivityIcon)
                icon.alpha = 0.4f
            }
            val params = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            params.gravity = Gravity.CENTER
            shortcutBar.addView(icon, params)
        }
    }

    private fun launch(key: AppKey, from: View) {
        val bounds = Rect().also(from::getGlobalVisibleRect)
        if (!app.appSource.launch(key, bounds, noAnimation)) cannotOpen()
    }

    private fun cannotOpen() = Toast.makeText(this, R.string.app_cannot_open, Toast.LENGTH_SHORT).show()

    private fun showAppMenu(entry: AppEntry) = showMenu(
        entry.label,
        buildList {
            add(R.string.app_info to { if (!app.appSource.showAppInfo(entry.key, noAnimation)) cannotOpen() })
            if (!entry.isSystem) add(R.string.app_uninstall to { uninstall(entry.key) })
        },
    )

    private fun uninstall(key: AppKey) = startActivity(
        Intent(Intent.ACTION_DELETE, Uri.fromParts("package", key.packageName, null))
            .putExtra(Intent.EXTRA_USER, app.appSource.userOf(key.profileId)),
    )

    @Suppress("DEPRECATION") // The replacement needs an extra library.
    private fun showHomeMenu() = showMenu(
        null,
        buildList {
            add(R.string.menu_add_widget to {
                startActivityForResult(Intent(this@MainActivity, WidgetPickerActivity::class.java), PICK_WIDGET)
            })
            if (!widgets.isEmpty) add(R.string.menu_edit_widgets to { widgets.edit() })
            if (!shortcuts.load().isFull) add(R.string.shortcut_add to { shortcuts.add() })
            add(R.string.menu_settings to {
                startActivity(
                    // Clears anything left open on top of the settings, such as Android's default-home screen.
                    Intent(this@MainActivity, SettingsActivity::class.java).addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP,
                    ),
                    noAnimation,
                )
            })
        },
    )

    private companion object {
        const val PICK_WIDGET = 1
        const val BIND_WIDGET = 2
        const val SET_UP_WIDGET = 3
        const val PICK_SHORTCUT = 4
        const val PENDING_WIDGET = "pending_widget"
        const val SHORTCUT_ICON_DP = 48
    }
}
