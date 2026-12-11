package com.fliptodnd

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Turns raw accelerometer samples into "face down" / "picked up" events.
 *
 * Pure logic with no Android dependencies so it is easy to reason about and test.
 *
 * Face down = gravity points out of the screen (z ≈ -9.8 m/s²), the phone is nearly
 * flat, and it is not being moved around. That has to hold for [engageDelayMs]
 * before we report it, so briefly turning the phone over in your hand does nothing.
 *
 * Picked up = the phone is tilted well away from face down for [releaseDelayMs].
 */
class FaceDownDetector(
    private val engageDelayMs: Long = 1500,
    private val releaseDelayMs: Long = 250,
    private val onFaceDown: () -> Unit,
    private val onPickedUp: () -> Unit,
) {
    private companion object {
        const val G = 9.81f
        const val ALPHA = 0.8f              // low-pass smoothing for the gravity estimate
        const val FACE_DOWN_Z = -8.8f       // within roughly 25° of flat, screen down
        const val MAX_SIDEWAYS = 3.0f       // gravity component along the x/y axes
        const val MAX_MOTION = 1.2f         // |‖a‖ - g| while resting on a surface
        const val RELEASE_Z = -6.5f         // tilted more than ~48° from face down
    }

    var isFaceDown = false
        private set

    private var gx = 0f
    private var gy = 0f
    private var gz = 0f
    private var initialized = false

    private var candidateSince = -1L
    private var releaseSince = -1L

    /** Start in the face-down state, e.g. after a restart while DND was on because of us. */
    fun assumeFaceDown() {
        isFaceDown = true
        candidateSince = -1L
        releaseSince = -1L
    }

    /** Feed one sample. [timeMs] must be monotonic (e.g. SensorEvent.timestamp / 1e6). */
    fun onSample(x: Float, y: Float, z: Float, timeMs: Long) {
        if (!initialized) {
            gx = x; gy = y; gz = z
            initialized = true
        } else {
            gx = ALPHA * gx + (1 - ALPHA) * x
            gy = ALPHA * gy + (1 - ALPHA) * y
            gz = ALPHA * gz + (1 - ALPHA) * z
        }

        if (!isFaceDown) {
            val magnitude = sqrt(x * x + y * y + z * z)
            val resting = abs(magnitude - G) < MAX_MOTION
            val flatDown = gz < FACE_DOWN_Z && sqrt(gx * gx + gy * gy) < MAX_SIDEWAYS

            if (flatDown && resting) {
                if (candidateSince < 0) candidateSince = timeMs
                if (timeMs - candidateSince >= engageDelayMs) {
                    isFaceDown = true
                    candidateSince = -1L
                    releaseSince = -1L
                    onFaceDown()
                }
            } else {
                candidateSince = -1L
            }
        } else {
            // Use the raw z as well as the smoothed one so a quick flip is noticed promptly.
            if (gz > RELEASE_Z || z > RELEASE_Z + 2f) {
                if (releaseSince < 0) releaseSince = timeMs
                if (timeMs - releaseSince >= releaseDelayMs) {
                    isFaceDown = false
                    releaseSince = -1L
                    candidateSince = -1L
                    onPickedUp()
                }
            } else {
                releaseSince = -1L
            }
        }
    }
}
