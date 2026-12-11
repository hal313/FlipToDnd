package com.fliptodnd

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.RadioGroup
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var dnd: DndController

    private lateinit var accessStatus: TextView
    private lateinit var grantButton: Button
    private lateinit var enableSwitch: Switch
    private lateinit var modeGroup: RadioGroup
    private lateinit var sensorInfo: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)
        dnd = DndController(this)

        accessStatus = findViewById(R.id.access_status)
        grantButton = findViewById(R.id.grant_button)
        enableSwitch = findViewById(R.id.enable_switch)
        modeGroup = findViewById(R.id.mode_group)
        sensorInfo = findViewById(R.id.sensor_info)

        grantButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        }

        enableSwitch.setOnCheckedChangeListener { _, checked ->
            if (checked == prefs.enabled) return@setOnCheckedChangeListener
            prefs.enabled = checked
            if (checked) {
                requestNotificationPermission()
                FlipService.start(this)
            } else {
                FlipService.stop(this)
            }
        }

        modeGroup.check(
            when (prefs.dndMode) {
                NotificationManager.INTERRUPTION_FILTER_ALARMS -> R.id.mode_alarms
                NotificationManager.INTERRUPTION_FILTER_NONE -> R.id.mode_silence
                else -> R.id.mode_priority
            }
        )
        modeGroup.setOnCheckedChangeListener { _, id ->
            prefs.dndMode = when (id) {
                R.id.mode_alarms -> NotificationManager.INTERRUPTION_FILTER_ALARMS
                R.id.mode_silence -> NotificationManager.INTERRUPTION_FILTER_NONE
                else -> NotificationManager.INTERRUPTION_FILTER_PRIORITY
            }
        }

        val hapticsSwitch = findViewById<Switch>(R.id.haptics_switch)
        hapticsSwitch.isChecked = prefs.haptics
        hapticsSwitch.setOnCheckedChangeListener { _, checked -> prefs.haptics = checked }

        sensorInfo.setText(
            if (FlipService.usesWakeUpSensor(this)) R.string.sensor_wakeup else R.string.sensor_fallback
        )
    }

    override fun onResume() {
        super.onResume()
        val granted = dnd.hasAccess()
        accessStatus.setText(if (granted) R.string.access_granted else R.string.access_missing)
        grantButton.visibility = if (granted) View.GONE else View.VISIBLE
        enableSwitch.isEnabled = granted

        if (!granted && prefs.enabled) {
            // Access was revoked; nothing useful can run.
            prefs.enabled = false
            FlipService.stop(this)
        }
        enableSwitch.isChecked = prefs.enabled
        if (prefs.enabled) FlipService.start(this) // make sure it is running
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }
}
