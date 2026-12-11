package com.fliptodnd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceDownDetectorTest {
    private var downs = 0
    private var ups = 0
    private val d = FaceDownDetector(onFaceDown = { downs++ }, onPickedUp = { ups++ })
    private var t = 0L

    private fun feed(x: Float, y: Float, z: Float, ms: Long) {
        val end = t + ms
        while (t < end) { d.onSample(x, y, z, t); t += 100 }
    }

    @Test fun faceUpNeverEngages() {
        feed(0f, 0f, 9.81f, 5000)
        assertEquals(0, downs)
    }

    @Test fun faceDownEngagesAfterDelay() {
        feed(0f, 0f, -9.81f, 1000)
        assertEquals(0, downs)
        feed(0f, 0f, -9.81f, 1000)
        assertEquals(1, downs)
        assertTrue(d.isFaceDown)
    }

    @Test fun briefFlipInHandDoesNothing() {
        feed(0f, 0f, -9.81f, 800)
        feed(0f, 6f, 7f, 500)
        feed(0f, 0f, -9.81f, 800)
        assertEquals(0, downs)
    }

    @Test fun shakingWhileFaceDownDoesNotEngage() {
        repeat(20) { feed(0f, 0f, if (it % 2 == 0) -14f else -5f, 100) }
        assertEquals(0, downs)
    }

    @Test fun pickupReleasesQuickly() {
        feed(0f, 0f, -9.81f, 2000)
        feed(0f, 7f, 7f, 600)
        assertEquals(1, ups)
        assertFalse(d.isFaceDown)
    }

    @Test fun smallBumpWhileFaceDownKeepsDnd() {
        feed(0f, 0f, -9.81f, 2000)
        feed(1f, 1f, -11f, 200)
        feed(0f, 0f, -9.81f, 2000)
        assertEquals(1, downs)
        assertEquals(0, ups)
    }

    @Test fun assumedFaceDownReleasesWhenNotFaceDown() {
        d.assumeFaceDown()
        feed(0f, 0f, 9.81f, 1000)
        assertEquals(1, ups)
    }
}
