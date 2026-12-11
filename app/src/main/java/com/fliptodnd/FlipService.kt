package com.fliptodnd

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager

/**
 * Foreground service that watches the accelerometer and toggles DND.
 *
 * It prefers the "wake-up" accelerometer, which can wake the phone from sleep on its
 * own, so flipping a phone that is already asleep still works. Phones without one
 * fall back to the normal accelerometer plus a partial wake lock.
 */
class FlipService : Service(), SensorEventListener {

    companion object {
        private const val CHANNEL_ID = "flip_watch"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "com.fliptodnd.STOP"
        private const val SAMPLE_PERIOD_US = 100_000        // 10 Hz
        private const val MAX_BATCH_LATENCY_US = 1_000_000  // let the sensor hub batch up to 1 s

        fun start(context: Context) {
            context.startForegroundService(Intent(context, FlipService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FlipService::class.java))
        }

        fun usesWakeUpSensor(context: Context): Boolean =
            context.getSystemService(SensorManager::class.java)
                .getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true) != null
    }

    private lateinit var sensorManager: SensorManager
    private lateinit var dnd: DndController
    private lateinit var prefs: Prefs
    private lateinit var haptics: Haptics
    private var wakeLock: PowerManager.WakeLock? = null

    private val detector = FaceDownDetector(
        onFaceDown = {
            // Vibrate before DND goes on so the new DND can't mute it.
            if (prefs.haptics) haptics.faceDown()
            dnd.engage()
            updateNotification()
        },
        onPickedUp = {
            dnd.release()
            // Vibrate after DND is lifted, for the same reason.
            if (prefs.haptics) haptics.pickedUp()
            updateNotification()
        },
    )

    // When the screen turns on, ask the sensor hub for any batched samples right away
    // so DND is lifted as soon as the phone is picked up.
    private val screenOnReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            sensorManager.flush(this@FlipService)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(SensorManager::class.java)
        dnd = DndController(this)
        prefs = Prefs(this)
        haptics = Haptics(this)
        createChannel()

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        // If we were killed while face down, assume we still are; if the phone has been
        // picked up since, the detector reports it within a moment and DND is restored.
        if (dnd.isActiveByUs) detector.assumeFaceDown()

        val wakeUp = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true)
        val sensor = wakeUp ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensor == null) {
            stopSelf()
            return
        }
        if (wakeUp == null) {
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FlipToDnd:sensor")
                .apply { acquire() }
        }
        sensorManager.registerListener(this, sensor, SAMPLE_PERIOD_US, MAX_BATCH_LATENCY_US)
        registerReceiver(screenOnReceiver, IntentFilter(Intent.ACTION_SCREEN_ON))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Prefs(this).enabled = false
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        sensorManager.unregisterListener(this)
        runCatching { unregisterReceiver(screenOnReceiver) }
        wakeLock?.let { if (it.isHeld) it.release() }
        // Never leave the phone stuck in DND because the watcher stopped.
        dnd.release()
        super.onDestroy()
    }

    override fun onSensorChanged(event: SensorEvent) {
        detector.onSample(
            event.values[0], event.values[1], event.values[2],
            event.timestamp / 1_000_000,
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = getString(R.string.channel_description)
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, FlipService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = if (detector.isFaceDown && dnd.isActiveByUs) {
            getString(R.string.notification_active)
        } else {
            getString(R.string.notification_watching)
        }
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, getString(R.string.stop), stop).build())
            .build()
    }

    private fun updateNotification() {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
    }
}
