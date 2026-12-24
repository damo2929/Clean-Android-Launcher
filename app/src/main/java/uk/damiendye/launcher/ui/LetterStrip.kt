// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import kotlin.math.ceil
import uk.damiendye.launcher.R

/** The letters down the side of the app list. Tap one, or slide along them, to jump there (F36). */
class LetterStrip(context: Context, attributes: AttributeSet?) : View(context, attributes) {

    var onLetter: (String) -> Unit = {}

    var letters: List<String> = emptyList()
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    private var current: String? = null

    private val fullTextSize =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12f, resources.displayMetrics)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = fullTextSize
        color = context.themeColour(R.attr.onSurface)
    }

    override fun onDraw(canvas: Canvas) {
        if (letters.isEmpty()) return
        val slot = height.toFloat() / letters.size
        // On a low screen some letters are left out of the drawing, but can still be reached.
        val step = ceil(fullTextSize * 1.1f / slot).toInt().coerceAtLeast(1)
        val baseline = (paint.descent() + paint.ascent()) / 2
        for (index in letters.indices step step) {
            canvas.drawText(letters[index], width / 2f, slot * (index + 0.5f) - baseline, paint)
        }
    }

    @SuppressLint("ClickableViewAccessibility") // The headings in the list do this job for TalkBack.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if (letters.isEmpty() || height == 0) return false
                val index = (event.y / height * letters.size).toInt().coerceIn(letters.indices)
                if (letters[index] != current) {
                    current = letters[index]
                    onLetter(letters[index])
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> current = null
        }
        return true
    }
}
