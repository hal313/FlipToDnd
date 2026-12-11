package com.fliptodnd

import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * Turns Do Not Disturb on when the phone goes face down and puts back whatever was
 * there before when it is picked up.
 *
 * Rules:
 *  - If DND is already on when the phone is flipped, we leave it alone and won't
 *    touch it on pickup either (the "previous setting" was already DND).
 *  - If the user changes DND themselves while the phone is face down, we don't
 *    override their choice on pickup.
 *  - The "we changed it" state is saved, so it survives the service being killed.
 */
class DndController(context: Context) {
    private val nm = context.getSystemService(NotificationManager::class.java)
    private val prefs = Prefs(context)

    fun hasAccess(): Boolean = nm.isNotificationPolicyAccessGranted

    /** True if DND is currently on because of us. */
    val isActiveByUs: Boolean get() = prefs.weChangedDnd

    fun engage() {
        if (!hasAccess() || prefs.weChangedDnd) return
        val current = nm.currentInterruptionFilter
        if (current != NotificationManager.INTERRUPTION_FILTER_ALL) return // already silenced

        val target = prefs.dndMode
        nm.setInterruptionFilter(target)
        prefs.previousFilter = current
        prefs.appliedFilter = target
        prefs.weChangedDnd = true
    }

    fun release() {
        if (!prefs.weChangedDnd) return
        prefs.weChangedDnd = false
        if (!hasAccess()) return

        // On Android 15+ an app's setInterruptionFilter() only switches the app's own
        // DND "mode" on and off, so restoring can never cancel a DND the user or a
        // schedule turned on. On older versions, only restore if DND still looks
        // like what we set, i.e. nobody else changed it in the meantime.
        val stillOurs = Build.VERSION.SDK_INT >= 35 ||
            nm.currentInterruptionFilter == prefs.appliedFilter
        if (stillOurs) nm.setInterruptionFilter(prefs.previousFilter)
    }
}
