// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import uk.damiendye.launcher.core.AppCell.App
import uk.damiendye.launcher.core.AppCell.Heading
import uk.damiendye.launcher.core.AppCell.HeadingSpace
import uk.damiendye.launcher.core.AppCell.Space

/** F34 and F35: grouping the app list by starting letter. */
class AppSectionsTest {

    private val swedish = Locale.forLanguageTag("sv")

    private fun letter(label: String, locale: Locale = Locale.UK) = AppSections.letterOf(label, locale)

    private fun group(vararg labels: String, locale: Locale = Locale.UK) =
        AppSections.group(labels.toList(), locale) { it }.map { it.letter to it.apps }

    @Test
    fun `letter is the first one, in capitals`() {
        assertEquals("M", letter("Maps"))
        assertEquals("M", letter("maps"))
        assertEquals("M", letter("  Maps"))
    }

    @Test
    fun `accented letters follow the device language`() {
        assertEquals("E", letter("Éclair"))
        assertEquals("E", letter("E\u0301clair"))
        assertEquals("A", letter("Äpfel", Locale.GERMAN))
        assertEquals("Ä", letter("Äpple", swedish))
    }

    @Test
    fun `other alphabets keep their own letters`() {
        assertEquals("Я", letter("яндекс", Locale.forLanguageTag("ru")))
    }

    @Test
    fun `numbers, symbols and emoji go under the hash sign`() {
        for (label in listOf("1Password", "+Plus", "\uD83D\uDE00 Fun", "", "   ")) assertEquals("#", letter(label))
    }

    @Test
    fun `apps are grouped in order`() {
        assertEquals(
            listOf("#" to listOf("1Password"), "C" to listOf("Calendar", "camera"), "M" to listOf("Maps")),
            group("1Password", "Calendar", "camera", "Maps"),
        )
        assertEquals(emptyList<Any>(), group())
    }

    @Test
    fun `a letter never gets two headings, and the hash sign is first`() {
        assertEquals(
            listOf("#" to listOf("1Password", "★ Star"), "A" to listOf("Alarm", "Avis"), "B" to listOf("Bank")),
            group("Alarm", "1Password", "Bank", "Avis", "★ Star"),
        )
    }

    @Test
    fun `sorted Swedish apps have one heading for each letter`() {
        val sorted = AppFilter.sort(listOf("Äpple", "Zebra", "Apa"), swedish) { it }
        assertEquals(listOf("A", "Z", "Ä"), group(*sorted.toTypedArray(), locale = swedish).map { it.first })
    }

    @Test
    fun `headings and groups each start a new row`() {
        val sections = AppSections.group(listOf("Aa", "Ab", "Ac", "Ad", "Ba"), Locale.UK) { it }
        assertEquals(
            listOf(
                Heading("A"), HeadingSpace, HeadingSpace,
                App("Aa"), App("Ab"), App("Ac"),
                App("Ad"), Space, Space,
                Heading("B"), HeadingSpace, HeadingSpace,
                App("Ba"), Space, Space,
            ),
            AppSections.cells(sections, columns = 3),
        )
    }

    @Test
    fun `rows line up for every column count`() {
        val sections = AppSections.group(('A'..'H').flatMap { c -> List(c - 'A' + 1) { "$c$it" } }, Locale.UK) { it }
        for (columns in 3..8) {
            val cells = AppSections.cells(sections, columns)
            assertEquals(0, cells.size % columns)
            cells.forEachIndexed { index, cell -> if (cell is Heading) assertEquals(0, index % columns) }
            assertEquals(36, cells.count { it is App })
        }
    }
}
