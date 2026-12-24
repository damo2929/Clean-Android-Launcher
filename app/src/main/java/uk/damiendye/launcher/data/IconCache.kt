// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.data

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.View
import java.util.concurrent.Executor
import uk.damiendye.launcher.R
import uk.damiendye.launcher.core.AppKey

/** App icons, drawn once at the size they are shown, off the main thread (N5). */
class IconCache(context: Context, private val worker: Executor) {
    private data class Key(val app: AppKey, val sizePx: Int)

    private val main = Handler(Looper.getMainLooper())
    private val cache = object : LruCache<Key, Bitmap>(
        context.getSystemService(ActivityManager::class.java).memoryClass * 1024 * 1024 / 8,
    ) {
        override fun sizeOf(key: Key, value: Bitmap) = value.byteCount
    }

    /**
     * Hands the icon to [show], straight away if it is cached. Otherwise [show] gets null first, and
     * then the icon, unless [view] has been reused for another app in the meantime.
     */
    fun bind(view: View, app: AppEntry, sizePx: Int, show: (Bitmap?) -> Unit) {
        val key = Key(app.key, sizePx)
        view.setTag(R.id.icon_key, key)
        val cached = cache.get(key)
        show(cached)
        if (cached != null) return
        worker.execute {
            // Scrolled past already: don't spend time drawing it.
            if (view.getTag(R.id.icon_key) != key) return@execute
            val icon = cache.get(key) ?: draw(app, sizePx).also { cache.put(key, it) }
            main.post { if (view.getTag(R.id.icon_key) == key) show(icon) }
        }
    }

    fun drop(packageName: String) =
        cache.snapshot().keys.filter { it.app.packageName == packageName }.forEach { cache.remove(it) }

    fun clear() = cache.evictAll()

    private fun draw(app: AppEntry, sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        app.info.getBadgedIcon(0).apply {
            setBounds(0, 0, sizePx, sizePx)
            draw(Canvas(bitmap))
        }
        return bitmap
    }
}
