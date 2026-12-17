package com.nongyu.appplus.explore.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale

/**
 * 探索页第 1 步 & 第 4 步：校园真实底图画布（从后端 `/files/publish/map_model-{campus}.jpeg` 加载，
 * 支持淡入与从探索入口放大淡出）。
 *
 * 浅色模式下通过 ColorMatrix 将深底白线建筑图反相并调色为浅底青墨线，避免在浅色画布上出现突兀黑框。
 */
@Composable
internal fun ExploreCampusMap(
    mapBitmap: ImageBitmap?,
    alpha: Float,
    scale: Float,
    isNight: Boolean,
    modifier: Modifier = Modifier,
) {
    val lightBlueprintFilter = remember {
        // 深底(#0E1315)白线 -> 浅底(#F4F7F5 = 244,247,245)青墨线，与页面背景完全一致
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.96f, 0f, 0f, 0f, 257.4f,
                    0f, -0.80f, 0f, 0f, 262.2f,
                    0f, 0f, -0.90f, 0f, 263.9f,
                    0f, 0f, 0f, 1f, 0f,
                ),
            ),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 0.5f)
            }
            .background(Color.Transparent),
    ) {
        if (mapBitmap != null) {
            Image(
                bitmap = mapBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = if (isNight) null else lightBlueprintFilter,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
