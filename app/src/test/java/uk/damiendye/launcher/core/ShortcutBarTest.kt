// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** F25 and F27 to F30: the user-defined app shortcuts at the bottom of the home screen. */
class ShortcutBarTest {

    private val personal = 0L
    private val work = 10L

    private fun app(name: String, profile: Long = personal) =
        AppKey(packageName = "com.example.$name", className = "com.example.$name.Main", profileId = profile)

    private val phone = app("phone")
    private val messages = app("messages")
    private val browser = app("browser")
    private val camera = app("camera")
    private val bar = ShortcutBar(listOf(phone, messages, browser))

    @Test
    fun `new shortcuts go at the end`() {
        assertEquals(listOf(phone, messages, browser, camera), bar.add(camera).apps)
    }

    @Test
    fun `the bar holds five shortcuts and no more`() {
        assertEquals(5, ShortcutBar.MAX_SHORTCUTS)
        assertFalse(bar.isFull)

        val full = bar.add(camera).add(app("maps"))
        assertTrue(full.isFull)
        assertEquals(full, full.add(app("music")))
    }

    @Test
    fun `the same app is not added twice`() {
        assertEquals(bar, bar.add(phone))
    }

    @Test
    fun `personal and work copies of an app are different shortcuts`() {
        val workPhone = app("phone", work)
        assertEquals(listOf(phone, messages, browser, workPhone), bar.add(workPhone).apps)
    }

    @Test
    fun `replace keeps the position`() {
        assertEquals(listOf(phone, camera, browser), bar.replace(messages, camera).apps)
    }

    @Test
    fun `replace works on a full bar`() {
        val full = bar.add(camera).add(app("maps"))
        assertEquals(app("music"), full.replace(phone, app("music")).apps.first())
    }

    @Test
    fun `replacing with an app already in the bar changes nothing`() {
        assertEquals(bar, bar.replace(phone, browser))
    }

    @Test
    fun `remove can empty the bar`() {
        assertEquals(listOf(phone, browser), bar.remove(messages).apps)
        assertEquals(ShortcutBar(), bar.remove(phone).remove(messages).remove(browser))
    }

    @Test
    fun `move goes left and right and stops at both ends`() {
        assertEquals(listOf(messages, phone, browser), bar.move(messages, -1).apps)
        assertEquals(listOf(phone, browser, messages), bar.move(messages, 1).apps)
        assertEquals(bar, bar.move(phone, -1))
        assertEquals(bar, bar.move(browser, 1))
    }

    @Test
    fun `apps not in the bar change nothing`() {
        assertEquals(bar, bar.remove(camera))
        assertEquals(bar, bar.move(camera, 1))
        assertEquals(bar, bar.replace(camera, app("maps")))
    }

    @Test
    fun `uninstalling a package removes all its shortcuts in that profile only`() {
        val dialer = phone.copy(className = "com.example.phone.Contacts")
        val workPhone = app("phone", work)
        val mixed = ShortcutBar(listOf(phone, dialer, workPhone, browser))

        assertEquals(listOf(workPhone, browser), mixed.removePackage("com.example.phone", personal).apps)
    }

    @Test
    fun `uninstalls missed while not running are caught up`() {
        val result = bar.reconcile(installed = setOf(phone, browser, camera), pausedProfiles = emptySet())
        assertEquals(listOf(phone, browser), result.apps)
    }

    @Test
    fun `shortcuts of a paused work profile are kept`() {
        val workMail = app("mail", work)
        val mixed = ShortcutBar(listOf(phone, workMail))

        assertEquals(mixed, mixed.reconcile(installed = setOf(phone), pausedProfiles = setOf(work)))
        assertEquals(
            listOf(phone),
            mixed.reconcile(installed = setOf(phone), pausedProfiles = emptySet()).apps,
        )
    }

    @Test
    fun `shortcuts of a removed work profile are dropped`() {
        // The profile is not paused: it no longer exists at all, whatever state it was in before.
        val mixed = ShortcutBar(listOf(phone, app("mail", work)))
        assertEquals(listOf(phone), mixed.reconcile(installed = setOf(phone), pausedProfiles = emptySet()).apps)
    }

    @Test
    fun `defaults leave out missing and repeated apps`() {
        // No messages app, and one app that is both browser and camera.
        assertEquals(listOf(phone, browser), ShortcutBar.ofDefaults(listOf(phone, null, browser, browser)).apps)
        assertEquals(ShortcutBar(), ShortcutBar.ofDefaults(listOf(null, null, null, null)))
    }

    @Test
    fun `order and profiles survive encoding`() {
        val mixed = bar.add(app("phone", work)).add(AppKey("com.example.odd", "com.example.odd.Outer\$Inner", personal))
        assertEquals(mixed, ShortcutBar.decode(mixed.encode()))
        assertEquals(ShortcutBar(), ShortcutBar.decode(ShortcutBar().encode()))
    }

    @Test
    fun `bad entries are skipped and good ones kept`() {
        val stored = "com.example.phone/com.example.phone.Main/0;rubbish;a/b/c;//0;" +
            "com.example.browser/com.example.browser.Main/0"
        assertEquals(listOf(phone, browser), ShortcutBar.decode(stored).apps)
    }

    @Test
    fun `stored text cannot exceed the limit or repeat an app`() {
        val stored = (listOf("one", "one") + ('a'..'h').map { "app$it" })
            .joinToString(";") { "com.example.$it/com.example.$it.Main/0" }
        val apps = ShortcutBar.decode(stored).apps
        assertEquals(ShortcutBar.MAX_SHORTCUTS, apps.size)
        assertEquals(apps.distinct(), apps)
    }
}
