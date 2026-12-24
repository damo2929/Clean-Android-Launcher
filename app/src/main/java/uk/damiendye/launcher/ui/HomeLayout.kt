// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.LinearLayout
import uk.damiendye.launcher.core.SwipeUp
import uk.damiendye.launcher.core.SwipeUp.State

/** The home screen's contents. Notices a swipe up, wherever on the screen it starts (F40, F41). */
class HomeLayout(context: Context, attributes: AttributeSet?) : LinearLayout(context, attributes) {

    var canSwipe: () -> Boolean = { true }
    var onSwipeUp: () -> Unit = {}

    private val swipe = SwipeUp(
        slop = ViewConfiguration.get(context).scaledTouchSlop.toFloat(),
        distance = SWIPE_DP * resources.displayMetrics.density,
        holdMs = ViewConfiguration.getLongPressTimeout().toLong(),
    )

    /** Once this returns true, whatever was touched gets a cancel, so an icon under the finger does not open. */
    override fun onInterceptTouchEvent(event: MotionEvent): Boolean = follow(event)

    /** Reached after a swipe was recognised, or when nothing under the finger wanted the touch. */
    @SuppressLint("ClickableViewAccessibility") // The Apps button does the same (F40).
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked != MotionEvent.ACTION_DOWN) follow(event)
        return true
    }

    private fun follow(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN ->
                if (mayStart(event)) swipe.start(event.x, event.y, event.eventTime) else swipe.cancel()
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                val state = swipe.move(event.x, event.y, event.eventTime)
                if (state == State.OPENED) onSwipeUp()
                return state == State.SWIPING || state == State.OPENED
            }
            else -> swipe.cancel() // A second finger, or Android took the touch over.
        }
        return false
    }

    private fun mayStart(event: MotionEvent): Boolean {
        val edge = rootWindowInsets?.getInsets(WindowInsets.Type.mandatorySystemGestures())?.bottom ?: 0
        return canSwipe() && event.y < height - edge && !scrollsUnder(this, event.x, event.y)
    }

    /** Whether anything under the finger, in the launcher or in a widget, can still scroll up. */
    private fun scrollsUnder(view: View, x: Float, y: Float): Boolean {
        if (view.canScrollVertically(1)) return true
        if (view !is ViewGroup) return false
        for (i in 0 until view.childCount) {
            val child = view.getChildAt(i)
            val childX = x + view.scrollX - child.x
            val childY = y + view.scrollY - child.y
            val inside = childX >= 0 && childX < child.width && childY >= 0 && childY < child.height
            if (inside && child.visibility == VISIBLE && scrollsUnder(child, childX, childY)) return true
        }
        return false
    }

    private companion object {
        const val SWIPE_DP = 48
    }
}
