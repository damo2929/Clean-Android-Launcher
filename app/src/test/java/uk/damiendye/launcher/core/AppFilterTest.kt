// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/** F11 and F15: sorting and searching the app list by name. */
class AppFilterTest {

    private fun sort(locale: Locale, vararg labels: String) = AppFilter.sort(labels.toList(), locale) { it }
    private fun search(query: String, vararg labels: String) = AppFilter.search(labels.toList(), query) { it }

    @Test
    fun `sort ignores case`() {
        assertEquals(listOf("calendar", "Camera", "Maps"), sort(Locale.UK, "Maps", "Camera", "calendar"))
    }

    @Test
    fun `sort follows the device locale`() {
        // German sorts Ä with A. Swedish sorts it after Z.
        assertEquals(listOf("Äpfel", "Birne", "Zug"), sort(Locale.GERMAN, "Zug", "Birne", "Äpfel"))
        assertEquals(
            listOf("Banan", "Zebra", "Äpple"),
            sort(Locale.forLanguageTag("sv"), "Äpple", "Zebra", "Banan"),
        )
    }

    @Test
    fun `empty query returns every app in order`() {
        assertEquals(listOf("Maps", "Camera"), search("", "Maps", "Camera"))
        assertEquals(listOf("Maps", "Camera"), search("   ", "Maps", "Camera"))
    }

    @Test
    fun `search ignores case and surrounding spaces`() {
        assertEquals(listOf("Camera"), search(" CAM ", "Maps", "Camera"))
    }

    @Test
    fun `search ignores accents in the query and in the name`() {
        assertEquals(listOf("Café Finder"), search("cafe", "Café Finder", "Maps"))
        assertEquals(listOf("Cafe Finder"), search("café", "Cafe Finder", "Maps"))
    }

    @Test
    fun `search matches anywhere in the name`() {
        assertEquals(listOf("Google Maps"), search("map", "Google Maps", "Camera"))
    }

    @Test
    fun `search with no match returns nothing`() {
        assertEquals(emptyList<String>(), search("zzz", "Maps", "Camera"))
    }

    @Test
    fun `query is plain text and not a pattern`() {
        assertEquals(listOf("C++ Editor"), search("c++", "C++ Editor", "Camera"))
        assertEquals(emptyList<String>(), search(".*", "Maps", "Camera"))
    }
}
