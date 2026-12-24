// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import uk.damiendye.launcher.R
import uk.damiendye.launcher.core.AppKey
import uk.damiendye.launcher.core.ShortcutBar
import uk.damiendye.launcher.data.DefaultShortcuts
import uk.damiendye.launcher.data.LauncherPrefs
import uk.damiendye.launcher.data.ShortcutBarStore

/** Changes to the shortcut bar, the same from the home screen and from Settings (F25, F26). */
class ShortcutEditor(
    private val activity: LauncherActivity,
    private val requestCode: Int,
    private val onChanged: () -> Unit,
) {
    private val store = ShortcutBarStore(LauncherPrefs.open(activity))

    fun load(): ShortcutBar = store.load { DefaultShortcuts(activity).resolve() }

    fun save(bar: ShortcutBar) {
        if (bar == load()) return
        store.save(bar)
        onChanged()
    }

    fun showMenu(app: AppKey, title: String) {
        val bar = load()
        val actions = buildList<Pair<Int, () -> Unit>> {
            add(R.string.shortcut_replace to { pick(replaces = app) })
            if (app != bar.apps.first()) add(R.string.shortcut_move_left to { save(load().move(app, -1)) })
            if (app != bar.apps.last()) add(R.string.shortcut_move_right to { save(load().move(app, 1)) })
            add(R.string.shortcut_remove to { save(load().remove(app)) })
            if (!bar.isFull) add(R.string.shortcut_add to { pick(replaces = null) })
        }
        activity.showMenu(title, actions)
    }

    fun add() = pick(replaces = null)

    private fun pick(replaces: AppKey?) =
        activity.startActivityForResult(AppPickerActivity.intent(activity, replaces), requestCode)

    fun onActivityResult(resultCode: Int, data: Intent?) {
        val chosen = AppPickerActivity.chosen(data)
        if (resultCode != Activity.RESULT_OK || chosen == null) return
        val bar = load()
        val replaces = AppPickerActivity.replaces(data)
        if (chosen in bar.apps) {
            if (chosen != replaces) Toast.makeText(activity, R.string.shortcut_already_there, Toast.LENGTH_SHORT).show()
            return
        }
        save(if (replaces != null) bar.replace(replaces, chosen) else bar.add(chosen))
    }
}
