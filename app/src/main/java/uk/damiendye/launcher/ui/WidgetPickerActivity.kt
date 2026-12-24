// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import java.util.Locale
import uk.damiendye.launcher.R
import uk.damiendye.launcher.core.AppFilter

/** Lists the widgets installed on the device (F3). Returns the chosen one's [AppWidgetProviderInfo]. */
class WidgetPickerActivity : LauncherActivity() {

    private class Choice(val info: AppWidgetProviderInfo, val label: String) {
        var preview: Bitmap? = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val list = ListView(this).apply {
            divider = null
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false // It would fade in and out.
            setSelector(R.drawable.pressed)
            clipToPadding = false
        }
        setContentView(list)
        drawBehindSystemBars(list)

        app.worker.execute {
            val choices = loadChoices()
            runOnUiThread {
                list.adapter = Adapter(choices)
                list.setOnItemClickListener { _, _, position, _ ->
                    setResult(RESULT_OK, Intent().putExtra(CHOSEN, choices[position].info))
                    finish()
                }
                if (choices.isEmpty()) setContentView(
                    TextView(this).apply {
                        setText(R.string.widget_none)
                        gravity = android.view.Gravity.CENTER
                        setTextColor(themeColour(R.attr.onSurface))
                    },
                )
            }
        }
    }

    private fun loadChoices(): List<Choice> {
        val manager = AppWidgetManager.getInstance(this)
        val choices = manager.installedProviders.let { own ->
            val otherProfiles = getSystemService(android.os.UserManager::class.java).userProfiles
                .filter { it != android.os.Process.myUserHandle() }
            own + otherProfiles.flatMap(manager::getInstalledProvidersForProfile)
        }.filterNot {
            it.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER != 0
        }.map { Choice(it, "${appName(it.provider.packageName)}\n${it.loadLabel(packageManager)}") }
        return AppFilter.sort(choices, Locale.getDefault()) { it.label }
    }

    private fun appName(packageName: String): CharSequence = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0))
    } catch (_: PackageManager.NameNotFoundException) {
        packageName
    }

    private inner class Adapter(private val choices: List<Choice>) : BaseAdapter() {
        override fun getCount() = choices.size
        override fun getItem(position: Int) = choices[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, recycled: View?, parent: ViewGroup): View {
            val row = recycled ?: layoutInflater.inflate(R.layout.item_widget, parent, false)
            val choice = choices[position]
            val image = row.findViewById<ImageView>(R.id.preview)
            row.findViewById<TextView>(R.id.label).text = choice.label
            image.setImageBitmap(choice.preview)
            image.tag = choice
            if (choice.preview == null) app.worker.execute {
                if (image.tag !== choice || isDestroyed) return@execute
                val preview = drawPreview(choice.info) ?: return@execute
                runOnUiThread {
                    choice.preview = preview
                    if (image.tag === choice) image.setImageBitmap(preview)
                }
            }
            return row
        }
    }

    /** Previews can be huge, so only a copy at the size shown is kept. */
    private fun drawPreview(info: AppWidgetProviderInfo): Bitmap? {
        val drawable = info.loadPreviewImage(this, 0) ?: info.loadIcon(this, 0) ?: return null
        val width = drawable.intrinsicWidth.coerceAtLeast(1)
        val height = drawable.intrinsicHeight.coerceAtLeast(1)
        val scale = minOf(dp(96).toFloat() / width, dp(72).toFloat() / height)
        val bitmap = Bitmap.createBitmap(
            (width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        drawable.setBounds(0, 0, bitmap.width, bitmap.height)
        drawable.draw(Canvas(bitmap))
        return bitmap
    }

    companion object {
        private const val CHOSEN = "chosen"

        @Suppress("DEPRECATION") // The typed version needs Android 13.
        fun chosen(result: Intent?): AppWidgetProviderInfo? = result?.getParcelableExtra(CHOSEN)
    }
}
