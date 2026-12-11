package com.fliptodnd

import android.app.NotificationManager
import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("flip_to_dnd", Context.MODE_PRIVATE)

    /** The user wants the face-down watcher running. */
    var enabled: Boolean
        get() = sp.getBoolean("enabled", false)
        set(v) = sp.edit().putBoolean("enabled", v).apply()

    /** Which DND level to use: priority only, alarms only or total silence. */
    var dndMode: Int
        get() = sp.getInt("dnd_mode", NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        set(v) = sp.edit().putInt("dnd_mode", v).apply()

    /** Vibrate when the phone goes face down and when it is picked up. */
    var haptics: Boolean
        get() = sp.getBoolean("haptics", true)
        set(v) = sp.edit().putBoolean("haptics", v).apply()

    var weChangedDnd: Boolean
        get() = sp.getBoolean("we_changed", false)
        set(v) = sp.edit().putBoolean("we_changed", v).commit().let { }

    var previousFilter: Int
        get() = sp.getInt("previous_filter", NotificationManager.INTERRUPTION_FILTER_ALL)
        set(v) = sp.edit().putInt("previous_filter", v).commit().let { }

    var appliedFilter: Int
        get() = sp.getInt("applied_filter", NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        set(v) = sp.edit().putInt("applied_filter", v).commit().let { }
}
