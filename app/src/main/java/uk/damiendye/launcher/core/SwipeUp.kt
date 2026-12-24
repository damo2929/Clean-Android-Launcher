// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

import kotlin.math.abs

/**
 * Tells a swipe up from every other touch (F40, F41). Distances are in pixels, and up is a smaller y.
 *
 * @param slop how far a finger may wander before it counts as moving
 * @param distance how far up the finger must go to open the app list
 * @param holdMs a finger that rests this long is a long press, not a swipe
 */
class SwipeUp(private val slop: Float, private val distance: Float, private val holdMs: Long) {

    enum class State { IGNORED, WATCHING, SWIPING, OPENED }

    private var state = State.IGNORED
    private var startX = 0f
    private var startY = 0f
    private var startTime = 0L

    fun start(x: Float, y: Float, time: Long) {
        startX = x
        startY = y
        startTime = time
        state = State.WATCHING
    }

    fun cancel() {
        state = State.IGNORED
    }

    /** Returns [State.OPENED] once per touch: that is the moment to open the app list. */
    fun move(x: Float, y: Float, time: Long): State {
        val up = startY - y
        val sideways = abs(x - startX)
        if (state == State.OPENED) state = State.IGNORED
        if (state == State.WATCHING) {
            if (time - startTime >= holdMs) {
                state = State.IGNORED
            } else if (sideways > slop || abs(up) > slop) {
                state = if (up > sideways) State.SWIPING else State.IGNORED
            }
        }
        if (state == State.SWIPING && up >= distance) state = State.OPENED
        return state
    }
}
