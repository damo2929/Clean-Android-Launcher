// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test
import uk.damiendye.launcher.core.SwipeUp.State

/** F40 and F41: telling a swipe up from every other touch. */
class SwipeUpTest {
    private val swipe = SwipeUp(slop = 10f, distance = 50f, holdMs = 400).apply { start(100f, 500f, 1_000) }

    private fun move(dx: Float, up: Float, afterMs: Long = 50) = swipe.move(100f + dx, 500f - up, 1_000 + afterMs)

    @Test
    fun `opens once the finger has moved far enough`() {
        assertEquals(State.WATCHING, move(0f, 8f))
        assertEquals(State.SWIPING, move(0f, 30f))
        assertEquals(State.OPENED, move(0f, 50f))
    }

    @Test
    fun `one fast movement is enough`() = assertEquals(State.OPENED, move(5f, 200f))

    @Test
    fun `opens only once`() {
        move(0f, 60f)
        assertEquals(State.IGNORED, move(0f, 90f))
    }

    @Test
    fun `swiping down is ignored, even if the finger then goes up`() {
        assertEquals(State.IGNORED, move(0f, -20f))
        assertEquals(State.IGNORED, move(0f, 200f))
    }

    @Test
    fun `swiping sideways is ignored`() {
        assertEquals(State.IGNORED, move(40f, 30f))
        assertEquals(State.IGNORED, move(40f, 200f))
    }

    @Test
    fun `a long press followed by a swipe is ignored`() {
        assertEquals(State.WATCHING, move(0f, 2f, afterMs = 100))
        assertEquals(State.IGNORED, move(0f, 200f, afterMs = 450))
    }

    @Test
    fun `a slow swipe that began in time still opens`() {
        assertEquals(State.SWIPING, move(0f, 20f, afterMs = 300))
        assertEquals(State.OPENED, move(0f, 60f, afterMs = 900))
    }

    @Test
    fun `a cancelled touch is ignored until the next one starts`() {
        swipe.cancel()
        assertEquals(State.IGNORED, move(0f, 200f))
        swipe.start(100f, 500f, 1_000)
        assertEquals(State.OPENED, move(0f, 200f))
    }
}
