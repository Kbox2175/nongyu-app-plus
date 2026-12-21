package com.nongyu.appplus.explore.logic

/**
 * 聊天图片在消息气泡里的尺寸计算（纯逻辑，无 Android / Compose 依赖，可纯 JVM 单测）。
 *
 * 按图片原始宽高比缩放，不放大原图；宽高分别受 [maxWidthDp] / [maxHeightDp] 限制。
 */
object ChatImageSizing {

    data class Size(val widthDp: Float, val heightDp: Float)

    fun fit(
        imageWidthPx: Int,
        imageHeightPx: Int,
        density: Float,
        maxWidthDp: Float,
        maxHeightDp: Float,
    ): Size {
        if (imageWidthPx <= 0 || imageHeightPx <= 0 || density <= 0f) {
            return Size(maxWidthDp, maxHeightDp)
        }
        val rawWidthDp = imageWidthPx / density
        val rawHeightDp = imageHeightPx / density
        if (rawWidthDp <= 0f || rawHeightDp <= 0f) {
            return Size(maxWidthDp, maxHeightDp)
        }
        val scale = minOf(1f, maxWidthDp / rawWidthDp, maxHeightDp / rawHeightDp)
        return Size(rawWidthDp * scale, rawHeightDp * scale)
    }
}
