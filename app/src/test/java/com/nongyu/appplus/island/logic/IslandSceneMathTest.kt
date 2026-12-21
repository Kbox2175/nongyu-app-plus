package com.nongyu.appplus.island.logic

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.sqrt

class IslandSceneMathTest {

    @Test
    fun `clampPitch keeps angle inside safe bounds`() {
        assertEquals(0.12f, IslandSceneMath.clampPitch(-1.0f), 1e-5f)
        assertEquals(1.15f, IslandSceneMath.clampPitch(2.0f), 1e-5f)
        assertEquals(0.45f, IslandSceneMath.clampPitch(0.45f), 1e-5f)
    }

    @Test
    fun `computeGodEye returns point at expected distance from origin`() {
        val dist = 14.0f
        val eye = IslandSceneMath.computeGodEye(
            yawRad = 0.6f,
            pitchRad = 0.35f,
            distance = dist,
            targetY = 0f,
        )
        val actualDist = sqrt(eye[0] * eye[0] + eye[1] * eye[1] + eye[2] * eye[2])
        assertEquals(dist, actualDist, 1e-3f)
    }

    @Test
    fun `computeGodEye applies targetY offset`() {
        val eye = IslandSceneMath.computeGodEye(
            yawRad = 0f,
            pitchRad = 0.5f,
            distance = 10f,
            targetY = 2.5f,
        )
        val eyeBase = IslandSceneMath.computeGodEye(
            yawRad = 0f,
            pitchRad = 0.5f,
            distance = 10f,
            targetY = 0f,
        )
        assertEquals(eyeBase[1] + 2.5f, eye[1], 1e-4f)
    }
}
