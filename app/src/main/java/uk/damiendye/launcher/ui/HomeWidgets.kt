// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.app.Activity
import android.app.ActivityOptions
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.TransactionTooLargeException
import android.util.SizeF
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs
import uk.damiendye.launcher.R
import uk.damiendye.launcher.core.AddWidgetFlow
import uk.damiendye.launcher.core.AddWidgetStep
import uk.damiendye.launcher.core.AppKey
import uk.damiendye.launcher.core.PlacedApp
import uk.damiendye.launcher.core.PlacedWidget
import uk.damiendye.launcher.core.WidgetBinder
import uk.damiendye.launcher.core.WidgetLayout
import uk.damiendye.launcher.data.LauncherPrefs
import uk.damiendye.launcher.data.WidgetLayoutStore

/** The widgets and apps on the home screen: showing, adding, editing (F3 to F10, F31, F32, F42 to F47). */
class HomeWidgets(
    private val activity: Activity,
    private val area: LinearLayout,
    private val overlay: WidgetEditOverlay,
    private val editBar: View,
    private val permissionRequest: Int,
    private val setupRequest: Int,
    pendingId: Int?,
    private val appView: (AppKey) -> View,
    private val onLayoutChanged: (WidgetLayout) -> Unit,
) {
    private val store = WidgetLayoutStore(LauncherPrefs.open(activity))
    private val manager = AppWidgetManager.getInstance(activity)
    private val host = AppWidgetHost(activity.applicationContext, HOST_ID)
    private val hostViews = HashMap<Int, AppWidgetHostView>()
    private val flow = AddWidgetFlow(Binder(), pendingId)

    private var layout = store.load()
    private var pendingProvider: AppWidgetProviderInfo? = null

    val pendingId: Int? get() = flow.pendingId

    val hasWidgets: Boolean get() = layout.widgets.isNotEmpty()

    val apps: List<AppKey> get() = layout.apps

    val isEditing: Boolean get() = overlay.visibility == View.VISIBLE

    init {
        layout.orphans(host.appWidgetIds.toSet(), pendingId).forEach(host::deleteAppWidgetId)
        setUpEditing()
        render()
    }

    /** Starts editing with one widget selected (F32). */
    fun edit(id: Int? = layout.widgets.firstOrNull()?.id) {
        if (id == null) return
        overlay.selected = id
        overlay.visibility = View.VISIBLE
        editBar.visibility = View.VISIBLE
    }

    fun stopEditing() {
        overlay.selected = null
        overlay.visibility = View.GONE
        editBar.visibility = View.GONE
    }

    private fun setUpEditing() {
        overlay.gridWidth = { area.width - area.paddingLeft - area.paddingRight }
        overlay.boundsOf = ::boundsInOverlay
        overlay.widgetAt = { x, y ->
            layout.widgets.firstOrNull { boundsInOverlay(it.id)?.contains(x, y) == true }?.id
        }
        overlay.onSelect = { overlay.selected = it }
        overlay.onResize = { id, columns, heightDp -> change(layout.resizeTo(id, columns, heightDp)) }

        fun on(button: Int, action: (Int) -> Unit) =
            editBar.findViewById<View>(button).setOnClickListener { overlay.selected?.let(action) }
        on(R.id.move_earlier) { change(layout.move(it, -1)) }
        on(R.id.move_later) { change(layout.move(it, 1)) }
        on(R.id.narrower) { change(layout.widen(it, -1)) }
        on(R.id.wider) { change(layout.widen(it, 1)) }
        on(R.id.shorter) { change(layout.resize(it, -1)) }
        on(R.id.taller) { change(layout.resize(it, 1)) }
        on(R.id.remove, ::remove)
        editBar.findViewById<View>(R.id.done_button).setOnClickListener { stopEditing() }
    }

    /** The overlay and the widgets' area cover the same space, so they share coordinates. */
    private fun boundsInOverlay(id: Int): Rect? {
        val frame = area.findViewWithTag<View>(id) ?: return null
        return Rect(0, 0, frame.width, frame.height).also { area.offsetDescendantRectToMyCoords(frame, it) }
    }

    /** Widgets are only listened to while the home screen is visible (N3). */
    fun start() {
        try {
            host.startListening()
        } catch (e: RuntimeException) {
            // Too many pending updates to fit in one call. Android sends them again later.
            if (e.cause !is TransactionTooLargeException) throw e
        }
        refresh()
    }

    fun stop() = host.stopListening()

    /** Shows or clears the "unavailable" placeholder after apps were installed or removed (F10). */
    fun refresh() {
        val outOfDate = layout.widgets.any { (manager.getAppWidgetInfo(it.id) == null) == (it.id in hostViews) }
        if (outOfDate) render()
    }

    fun addApp(app: AppKey) = change(layout.add(app))

    fun moveApp(app: AppKey, delta: Int) = change(layout.move(app, delta))

    fun removeApp(app: AppKey) = change(layout.remove(app))

    fun removePackage(packageName: String, profileId: Long) = change(layout.removePackage(packageName, profileId))

    /** After the app list was loaded: drops apps that are gone, and shows changed names and icons (F45). */
    fun refreshApps(isInstalled: (AppKey) -> Boolean, pausedProfiles: Set<Long>) {
        if (layout.apps.isEmpty()) return
        val new = layout.reconcile(layout.apps.filterTo(mutableSetOf(), isInstalled), pausedProfiles)
        if (new == layout) render() else change(new)
    }

    fun add(provider: AppWidgetProviderInfo) {
        pendingProvider = provider
        handle(flow.start(provider))
    }

    fun onPermissionResult(ok: Boolean) = handle(flow.onPermissionResult(ok))

    fun onSetupResult(ok: Boolean) = handle(flow.onSetupResult(ok))

    private fun handle(step: AddWidgetStep) {
        when (step) {
            is AddWidgetStep.RequestPermission -> pendingProvider?.let { provider ->
                activity.startActivityForResult(
                    Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, step.id)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, provider.profile),
                    permissionRequest,
                )
            }
            is AddWidgetStep.Configure -> openSetup(step.id)
            is AddWidgetStep.Added -> {
                val minHeightPx = manager.getAppWidgetInfo(step.id)?.minHeight ?: 0
                val heightDp = (minHeightPx / activity.resources.displayMetrics.density).toInt()
                change(layout.add(PlacedWidget(step.id, WidgetLayout.clampHeight(heightDp))))
            }
            AddWidgetStep.Cancelled -> Unit
        }
    }

    private fun openSetup(id: Int) {
        val options = ActivityOptions.makeCustomAnimation(activity, 0, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Android 14+ blocks the setup screen unless the visible app allows it here.
            options.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
        }
        try {
            host.startAppWidgetConfigureActivityForResult(activity, id, 0, setupRequest, options.toBundle())
        } catch (_: ActivityNotFoundException) {
            setupFailed()
        } catch (_: SecurityException) {
            setupFailed()
        }
    }

    private fun setupFailed() {
        Toast.makeText(activity, R.string.widget_cannot_add, Toast.LENGTH_SHORT).show()
        onSetupResult(false)
    }

    private fun change(new: WidgetLayout) {
        if (new == layout) return
        layout = new
        store.save(new)
        render()
    }

    private fun remove(id: Int) {
        host.deleteAppWidgetId(id)
        hostViews.remove(id)
        change(layout.remove(id))
        if (hasWidgets) edit() else stopEditing()
    }

    /** Rebuilds the rows. The widgets' own views are kept, so they do not have to load again. */
    private fun render() {
        area.removeAllViews()
        val density = activity.resources.displayMetrics.density
        val apps = layout.apps.associateWith { key -> appView(key).also { it.tag = key } }
        // All the same height, so that stacked apps line up (F47).
        val appHeight = apps.values.maxOfOrNull { it.measure(UNLIMITED, UNLIMITED); it.measuredHeight } ?: 1
        for (columns in layout.rows(appHeight / density)) {
            val row = LinearLayout(activity)
            row.weightSum = WidgetLayout.GRID_COLUMNS.toFloat()
            row.isBaselineAligned = false
            for (items in columns) {
                val column = LinearLayout(activity)
                column.orientation = LinearLayout.VERTICAL
                for (item in items) {
                    val (view, height) = when (item) {
                        is PlacedWidget -> frameFor(item) to Math.round(item.heightDp * density)
                        is PlacedApp -> apps.getValue(item.key) to appHeight
                    }
                    column.addView(view, LinearLayout.LayoutParams(MATCH, height))
                }
                row.addView(column, LinearLayout.LayoutParams(0, WRAP, items.first().columns.toFloat()))
            }
            area.addView(row, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        overlay.invalidate()
        onLayoutChanged(layout)
    }

    private fun frameFor(widget: PlacedWidget): View {
        val frame = WidgetFrame(activity) { edit(widget.id) }
        frame.tag = widget.id
        val content = contentFor(widget.id)
        (content.parent as ViewGroup?)?.removeView(content)
        frame.addView(content, FrameLayout.LayoutParams(MATCH, MATCH))
        return frame
    }

    private fun contentFor(id: Int): View {
        val info = manager.getAppWidgetInfo(id)
        if (info == null) {
            hostViews.remove(id)
            return TextView(activity).apply {
                setText(R.string.widget_unavailable)
                gravity = Gravity.CENTER
                setTextColor(activity.themeColour(R.attr.onSurface))
                setBackgroundResource(R.drawable.tile)
            }
        }
        return hostViews.getOrPut(id) {
            host.createView(activity, id, info).apply {
                addOnLayoutChangeListener { view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                    val changed = right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop
                    if (changed) (view as AppWidgetHostView).reportSize(right - left, bottom - top)
                }
            }
        }
    }

    /** Lets the widget choose a design that fits the space it has. */
    private fun AppWidgetHostView.reportSize(widthPx: Int, heightPx: Int) {
        val density = resources.displayMetrics.density
        updateAppWidgetSize(Bundle(), listOf(SizeF(widthPx / density, heightPx / density)))
    }

    private inner class Binder : WidgetBinder<AppWidgetProviderInfo> {
        override fun allocateId() = host.allocateAppWidgetId()

        override fun bind(id: Int, provider: AppWidgetProviderInfo) =
            manager.bindAppWidgetIdIfAllowed(id, provider.profile, provider.provider, null)

        override fun needsSetup(id: Int): Boolean {
            val info = manager.getAppWidgetInfo(id) ?: return false
            if (info.configure == null) return false
            val optional = AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL or
                AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE
            return info.widgetFeatures and optional != optional
        }

        override fun release(id: Int) = host.deleteAppWidgetId(id)
    }

    /**
     * Notices when a widget is held, whatever the widget itself does with touches. The widget then gets
     * a cancel, so that it does not also react to the finger lifting.
     */
    private class WidgetFrame(context: Context, private val onHold: () -> Unit) : FrameLayout(context) {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var held = false
        private val hold = Runnable {
            held = true
            val now = SystemClock.uptimeMillis()
            val cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, downX, downY, 0)
            super.dispatchTouchEvent(cancel)
            cancel.recycle()
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onHold()
        }

        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    held = false
                    downX = event.x
                    downY = event.y
                    postDelayed(hold, ViewConfiguration.getLongPressTimeout().toLong())
                }
                MotionEvent.ACTION_MOVE ->
                    if (abs(event.x - downX) > slop || abs(event.y - downY) > slop) removeCallbacks(hold)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> removeCallbacks(hold)
            }
            if (!held) super.dispatchTouchEvent(event)
            return true // Always, or the rest of the touch would not be seen.
        }

        override fun onDetachedFromWindow() {
            removeCallbacks(hold)
            super.onDetachedFromWindow()
        }
    }

    private companion object {
        const val HOST_ID = 1
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        const val UNLIMITED = View.MeasureSpec.UNSPECIFIED
    }
}

fun Context.themeColour(attribute: Int): Int {
    val values = theme.obtainStyledAttributes(intArrayOf(attribute))
    try {
        return values.getColor(0, 0)
    } finally {
        values.recycle()
    }
}
