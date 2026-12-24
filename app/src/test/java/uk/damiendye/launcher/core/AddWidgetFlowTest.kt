// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** F4 and F5: every way out of adding a widget either adds it or releases its id. */
class AddWidgetFlowTest {

    /** Stands in for AppWidgetHost and AppWidgetManager. */
    private class FakeBinder(val bindAllowed: Boolean, val setup: Boolean) : WidgetBinder<String> {
        private var nextId = 10
        val bound = mutableListOf<Pair<Int, String>>()
        val released = mutableListOf<Int>()

        override fun allocateId() = nextId++
        override fun bind(id: Int, provider: String): Boolean {
            if (bindAllowed) bound += id to provider
            return bindAllowed
        }
        override fun needsSetup(id: Int) = setup
        override fun release(id: Int) { released += id }
    }

    @Test
    fun `simple widget is added straight away`() {
        val binder = FakeBinder(bindAllowed = true, setup = false)
        val flow = AddWidgetFlow(binder)

        assertEquals(AddWidgetStep.Added(10), flow.start("clock"))
        assertEquals(listOf(10 to "clock"), binder.bound)
        assertEquals(emptyList<Int>(), binder.released)
        assertNull(flow.pendingId)
    }

    @Test
    fun `widget with set-up is added only after set-up`() {
        val binder = FakeBinder(bindAllowed = true, setup = true)
        val flow = AddWidgetFlow(binder)

        assertEquals(AddWidgetStep.Configure(10), flow.start("mail"))
        assertEquals(10, flow.pendingId)
        assertEquals(AddWidgetStep.Added(10), flow.onSetupResult(ok = true))
        assertEquals(emptyList<Int>(), binder.released)
        assertNull(flow.pendingId)
    }

    @Test
    fun `cancelling set-up releases the id`() {
        val binder = FakeBinder(bindAllowed = true, setup = true)
        val flow = AddWidgetFlow(binder)
        flow.start("mail")

        assertEquals(AddWidgetStep.Cancelled, flow.onSetupResult(ok = false))
        assertEquals(listOf(10), binder.released)
        assertNull(flow.pendingId)
    }

    @Test
    fun `permission is requested when binding is refused`() {
        val flow = AddWidgetFlow(FakeBinder(bindAllowed = false, setup = false))

        assertEquals(AddWidgetStep.RequestPermission(10), flow.start("clock"))
        assertEquals(10, flow.pendingId)
        assertEquals(AddWidgetStep.Added(10), flow.onPermissionResult(granted = true))
    }

    @Test
    fun `set-up still runs after permission is granted`() {
        val flow = AddWidgetFlow(FakeBinder(bindAllowed = false, setup = true))
        flow.start("mail")

        assertEquals(AddWidgetStep.Configure(10), flow.onPermissionResult(granted = true))
        assertEquals(10, flow.pendingId)
    }

    @Test
    fun `refusing permission releases the id`() {
        val binder = FakeBinder(bindAllowed = false, setup = true)
        val flow = AddWidgetFlow(binder)
        flow.start("mail")

        assertEquals(AddWidgetStep.Cancelled, flow.onPermissionResult(granted = false))
        assertEquals(listOf(10), binder.released)
        assertNull(flow.pendingId)
    }

    @Test
    fun `flow continues after the launcher was killed during set-up`() {
        val binder = FakeBinder(bindAllowed = true, setup = true)
        val restored = AddWidgetFlow(binder, pendingId = 42)

        assertEquals(AddWidgetStep.Added(42), restored.onSetupResult(ok = true))
    }

    @Test
    fun `starting again releases the unfinished widget`() {
        val binder = FakeBinder(bindAllowed = true, setup = true)
        val flow = AddWidgetFlow(binder)
        flow.start("mail")

        assertEquals(AddWidgetStep.Configure(11), flow.start("music"))
        assertEquals(listOf(10), binder.released)
    }

    @Test
    fun `a result with nothing pending is ignored`() {
        val binder = FakeBinder(bindAllowed = true, setup = true)
        val flow = AddWidgetFlow(binder)

        assertEquals(AddWidgetStep.Cancelled, flow.onSetupResult(ok = true))
        assertEquals(AddWidgetStep.Cancelled, flow.onPermissionResult(granted = true))
        assertEquals(emptyList<Int>(), binder.released)
    }
}
