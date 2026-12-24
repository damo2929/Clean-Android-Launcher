// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

/** Moves the item at [from] by [delta] places, stopping at both ends. A negative [from] changes nothing. */
internal fun <T> List<T>.moved(from: Int, delta: Int): List<T> {
    if (from !in indices) return this
    val to = (from + delta).coerceIn(indices)
    return toMutableList().apply { add(to, removeAt(from)) }
}
