// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import uk.damiendye.launcher.R
import uk.damiendye.launcher.core.AppKey

/** Chooses the app for a shortcut. Returns [CHOSEN], and [REPLACES] unchanged if it was given. */
class AppPickerActivity : LauncherActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.app_list)
        val root = findViewById<View>(android.R.id.content)
        drawBehindSystemBars(root)

        val grid = AppGrid(root, app.icons, onClick = { chosen, _ ->
            setResult(
                RESULT_OK,
                Intent().putExtra(CHOSEN, chosen.key.encode())
                    .putExtra(REPLACES, intent.getStringExtra(REPLACES)),
            )
            finish()
        })
        grid.setColumns(settings.columns)
        if (app.apps.isNotEmpty()) {
            grid.setApps(app.apps)
        } else {
            app.worker.execute {
                val loaded = app.appSource.load()
                runOnUiThread { grid.setApps(loaded) }
            }
        }
    }

    companion object {
        private const val CHOSEN = "chosen"
        private const val REPLACES = "replaces"

        fun intent(from: LauncherActivity, replaces: AppKey?): Intent =
            Intent(from, AppPickerActivity::class.java).putExtra(REPLACES, replaces?.encode())

        fun chosen(result: Intent?): AppKey? = AppKey.decode(result?.getStringExtra(CHOSEN))
        fun replaces(result: Intent?): AppKey? = AppKey.decode(result?.getStringExtra(REPLACES))
    }
}
