// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

/** Limits for the app grid (F18). */
object GridConfig {
    const val MIN_COLUMNS = 3
    const val MAX_COLUMNS = 8
    const val DEFAULT_COLUMNS = 5

    private const val MIN_ICON_DP = 32
    private const val MAX_ICON_DP = 72

    fun clampColumns(columns: Int): Int = columns.coerceIn(MIN_COLUMNS, MAX_COLUMNS)

    /** Icons take 60% of their cell, which leaves room between neighbours. */
    fun iconSizeDp(cellWidthDp: Int): Int = (cellWidthDp * 6 / 10).coerceIn(MIN_ICON_DP, MAX_ICON_DP)
}
