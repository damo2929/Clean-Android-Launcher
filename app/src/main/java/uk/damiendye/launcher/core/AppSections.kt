// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** The apps that share a starting letter. */
data class AppSection<T>(val letter: String, val apps: List<T>)

/** One cell of the app grid. */
sealed interface AppCell<out T> {
    data class Heading(val letter: String) : AppCell<Nothing>
    /** The rest of a heading's row. */
    data object HeadingSpace : AppCell<Nothing>
    data class App<T>(val app: T) : AppCell<T>
    /** The rest of a group's last row. */
    data object Space : AppCell<Nothing>
}

/** Groups the app list by starting letter (F34, F35). */
object AppSections {
    /** For names that start with a number, a symbol, or a script with too many characters for headings. */
    const val OTHER = "#"

    private val accents = Regex("\\p{Mn}+")

    fun letterOf(label: String, locale: Locale): String = letterOf(label, locale, baseLetters(locale))

    /** Keeps the order of [apps], but puts "#" first and never repeats a letter. */
    fun <T> group(apps: List<T>, locale: Locale, label: (T) -> String): List<AppSection<T>> {
        val collator = baseLetters(locale)
        return apps.groupBy { letterOf(label(it), locale, collator) }
            .map { (letter, members) -> AppSection(letter, members) }
            .sortedBy { it.letter != OTHER }
    }

    /** Lays the groups out in rows of [columns] cells. */
    fun <T> cells(sections: List<AppSection<T>>, columns: Int): List<AppCell<T>> = buildList {
        for (section in sections) {
            add(AppCell.Heading(section.letter))
            repeat(columns - 1) { add(AppCell.HeadingSpace) }
            section.apps.forEach { add(AppCell.App(it)) }
            while (size % columns != 0) add(AppCell.Space)
        }
    }

    private fun letterOf(label: String, locale: Locale, collator: Collator): String {
        val text = Normalizer.normalize(label.trim(), Normalizer.Form.NFC)
        if (text.isEmpty()) return OTHER
        val first = text.codePointAt(0)
        if (!Character.isLetter(first) || Character.isIdeographic(first)) return OTHER
        val letter = String(Character.toChars(first)).uppercase(locale).firstLetter()
        val plain = Normalizer.normalize(letter, Normalizer.Form.NFD).replace(accents, "")
        // "Ä" is a kind of "A" in German, but a letter of its own in Swedish. The collator knows which.
        return if (plain.isNotEmpty() && collator.compare(plain, letter) == 0) plain else letter
    }

    /** Compares letters without regard to accents, unless the language counts them as separate letters. */
    private fun baseLetters(locale: Locale): Collator =
        Collator.getInstance(locale).apply { strength = Collator.PRIMARY }

    private fun String.firstLetter() = substring(0, Character.charCount(codePointAt(0)))
}
