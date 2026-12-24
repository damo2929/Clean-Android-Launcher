// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** Sorts and searches apps by name (F11, F15). */
object AppFilter {
    private val accents = Regex("\\p{Mn}+")

    fun <T> sort(apps: List<T>, locale: Locale, label: (T) -> String): List<T> {
        val collator = Collator.getInstance(locale)
        // Collation keys make each comparison cheap, so the labels are only analysed once.
        return apps.map { it to collator.getCollationKey(label(it)) }
            .sortedWith { a, b -> a.second.compareTo(b.second) }
            .map { it.first }
    }

    fun <T> search(apps: List<T>, query: String, label: (T) -> String): List<T> {
        val wanted = fold(query.trim())
        return if (wanted.isEmpty()) apps else apps.filter { wanted in fold(label(it)) }
    }

    /** Lower case without accents: "Café" becomes "cafe". */
    private fun fold(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(accents, "").lowercase(Locale.ROOT)
}
