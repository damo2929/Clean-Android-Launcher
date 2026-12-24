// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs
import kotlin.math.hypot
import uk.damiendye.launcher.R
import uk.damiendye.launcher.core.WidgetLayout

/**
 * Lies over the widgets while they are edited (F8, F32). It outlines the selected widget and turns
 * drags on its handles into a new size. Only the outline moves during a drag; the widget itself is
 * resized once, when the finger lifts.
 */
class WidgetEditOverlay(context: Context, attributes: AttributeSet?) : View(context, attributes) {

    private enum class Handle(val width: Boolean, val height: Boolean) {
        CORNER(true, true), SIDE(true, false), BOTTOM(false, true)
    }

    /** Where a widget is in this view, or null if it is gone. */
    var boundsOf: (id: Int) -> Rect? = { null }
    var widgetAt: (x: Int, y: Int) -> Int? = { _, _ -> null }
    var onSelect: (id: Int) -> Unit = {}
    /** Null means that direction was not dragged. */
    var onResize: (id: Int, columns: Int?, heightDp: Int?) -> Unit = { _, _, _ -> }

    /** The width of all the grid's columns together. */
    var gridWidth: () -> Int = { width }

    var selected: Int? = null
        set(value) {
            field = value
            handle = null
            invalidate()
        }

    private val density = resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3 * density
        color = context.themeColour(R.attr.accent)
    }
    /** Drawn under the line, so that it shows on dark and light wallpapers alike. */
    private val lineEdge = Paint(line).apply {
        strokeWidth = 6 * density
        color = context.themeColour(R.attr.onAccent)
    }
    private val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.themeColour(R.attr.accent) }
    private val knobEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.themeColour(R.attr.onAccent) }

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var handle: Handle? = null
    private var downX = 0f
    private var downY = 0f
    private var columns: Int? = null
    private var heightDp: Int? = null
    private var excluded = emptyList<Rect>()

    private val rtl get() = layoutDirection == LAYOUT_DIRECTION_RTL

    override fun onDraw(canvas: Canvas) {
        val box = selected?.let(boundsOf) ?: return
        excludeFromBackGesture(box)
        if (handle != null) {
            columns?.let {
                val width = gridWidth() * it / WidgetLayout.GRID_COLUMNS
                if (rtl) box.left = box.right - width else box.right = box.left + width
            }
            heightDp?.let { box.bottom = box.top + (it * density).toInt() }
        }
        val inset = lineEdge.strokeWidth / 2
        for (paint in arrayOf(lineEdge, line)) {
            canvas.drawRect(box.left + inset, box.top + inset, box.right - inset, box.bottom - inset, paint)
        }
        for (each in Handle.entries) {
            val (x, y) = position(each, box)
            canvas.drawCircle(x, y, 10 * density, knobEdge)
            canvas.drawCircle(x, y, 8 * density, knob)
        }
    }

    private fun position(handle: Handle, box: Rect): Pair<Float, Float> {
        val side = (if (rtl) box.left else box.right).toFloat()
        return when (handle) {
            Handle.CORNER -> side to box.bottom.toFloat()
            Handle.SIDE -> side to box.exactCenterY()
            Handle.BOTTOM -> box.exactCenterX() to box.bottom.toFloat()
        }
    }

    /** The nearest handle within a fingertip of the touch. */
    private fun handleAt(x: Float, y: Float): Handle? {
        val box = selected?.let(boundsOf) ?: return null
        fun distance(handle: Handle) = position(handle, box).let { (hx, hy) -> hypot(x - hx, y - hy) }
        return Handle.entries.minBy(::distance).takeIf { distance(it) <= 28 * density }
    }

    @SuppressLint("ClickableViewAccessibility") // The edit bar's buttons do the same things (F32).
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                handle = handleAt(event.x, event.y)
                if (handle != null) {
                    parent.requestDisallowInterceptTouchEvent(true) // Or the page would scroll.
                    measureDrag(event)
                }
            }
            MotionEvent.ACTION_MOVE -> if (handle != null) measureDrag(event)
            MotionEvent.ACTION_UP -> {
                val id = selected
                if (handle != null) {
                    handle = null
                    if (id != null && moved(event)) onResize(id, columns, heightDp)
                } else if (!moved(event)) {
                    widgetAt(event.x.toInt(), event.y.toInt())?.let(onSelect)
                }
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                handle = null
                invalidate()
            }
        }
        return true
    }

    private fun moved(event: MotionEvent) = abs(event.x - downX) > slop || abs(event.y - downY) > slop

    private fun measureDrag(event: MotionEvent) {
        val handle = handle ?: return
        val box = selected?.let(boundsOf) ?: return
        val dx = if (rtl) downX - event.x else event.x - downX
        val dy = event.y - downY
        columns = if (!handle.width) null else WidgetLayout.columnsFor(box.width() + dx, gridWidth().toFloat())
        heightDp = if (!handle.height) null else WidgetLayout.snapHeight(((box.height() + dy) / density).toInt())
        invalidate()
    }

    /** A full-width widget's handles are at the screen edge, where Android would see a Back swipe. */
    private fun excludeFromBackGesture(box: Rect) {
        val reach = (28 * density).toInt()
        val rects = listOf(Handle.CORNER, Handle.SIDE).map { position(it, box) }.map { (x, y) ->
            Rect(x.toInt() - reach, y.toInt() - reach, x.toInt() + reach, y.toInt() + reach)
        }
        if (rects == excluded) return
        excluded = rects
        systemGestureExclusionRects = rects
    }
}
