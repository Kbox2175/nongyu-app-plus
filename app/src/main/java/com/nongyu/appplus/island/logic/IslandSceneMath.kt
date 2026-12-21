package com.nongyu.appplus.island.logic

import kotlin.math.cos
import kotlin.math.sin

/**
 * 农屿 3D 星球相机与坐标纯数学工具（纯 JVM，无 Android 依赖）。
 */
object IslandSceneMath {

    fun clampPitch(pitchRad: Float): Float =
        pitchRad.coerceIn(0.12f, 1.15f)

    fun computeGodEye(
        yawRad: Float,
        pitchRad: Float,
        distance: Float,
        targetY: Float = 0f,
    ): FloatArray {
        val p = clampPitch(pitchRad)
        val cosP = cos(p)
        return floatArrayOf(
            sin(yawRad) * cosP * distance,
            sin(p) * distance + targetY,
            cos(yawRad) * cosP * distance,
        )
    }
}
