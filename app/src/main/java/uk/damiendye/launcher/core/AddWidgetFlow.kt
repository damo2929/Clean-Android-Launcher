// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.core

/** The Android calls the flow needs, kept behind an interface so the flow can be unit tested. */
interface WidgetBinder<P> {
    fun allocateId(): Int
    /** Returns false when the user has to give permission first. */
    fun bind(id: Int, provider: P): Boolean
    fun needsSetup(id: Int): Boolean
    fun release(id: Int)
}

/** What the caller has to do next. */
sealed interface AddWidgetStep {
    data class RequestPermission(val id: Int) : AddWidgetStep
    data class Configure(val id: Int) : AddWidgetStep
    data class Added(val id: Int) : AddWidgetStep
    data object Cancelled : AddWidgetStep
}

/**
 * Adds one widget: bind, ask permission if needed, set up if needed (F4, F5).
 * Every way out either adds the widget or releases its id. Save [pendingId] and pass it back in
 * to carry on after the launcher's process was killed.
 */
class AddWidgetFlow<P>(private val binder: WidgetBinder<P>, pendingId: Int? = null) {

    var pendingId: Int? = pendingId
        private set

    fun start(provider: P): AddWidgetStep {
        cancel()
        val id = binder.allocateId()
        pendingId = id
        return if (binder.bind(id, provider)) afterBind(id) else AddWidgetStep.RequestPermission(id)
    }

    fun onPermissionResult(granted: Boolean): AddWidgetStep {
        val id = pendingId
        return if (granted && id != null) afterBind(id) else cancel()
    }

    fun onSetupResult(ok: Boolean): AddWidgetStep {
        val id = pendingId
        return if (ok && id != null) added(id) else cancel()
    }

    private fun afterBind(id: Int) = if (binder.needsSetup(id)) AddWidgetStep.Configure(id) else added(id)

    private fun added(id: Int): AddWidgetStep {
        pendingId = null
        return AddWidgetStep.Added(id)
    }

    private fun cancel(): AddWidgetStep {
        pendingId?.let(binder::release)
        pendingId = null
        return AddWidgetStep.Cancelled
    }
}
