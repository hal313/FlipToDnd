package com.fliptodnd

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Short vibrations that confirm the phone was noticed going face down (two taps)
 * or being picked up (one tap).
 *
 * They are sent as alarm-type vibrations so that a DND the user already had on, or
 * silent mode, doesn't swallow them. They can still be blocked by DND set to total
 * silence, which also blocks alarms.
 */
class Haptics(context: Context) {
    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }

    fun faceDown() = play(VibrationEffect.createWaveform(longArrayOf(0, 40, 90, 40), -1))

    fun pickedUp() = play(VibrationEffect.createOneShot(70, VibrationEffect.DEFAULT_AMPLITUDE))

    private fun play(effect: VibrationEffect) {
        val v = vibrator?.takeIf { it.hasVibrator() } ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(
                effect,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
        }
    }
}
