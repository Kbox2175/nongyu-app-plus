package com.nongyu.appplus.guide.ui

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.nongyu.appplus.guide.model.GuidePixelRect

/**
 * 全局组件锚点注册表：供各页面通过 [Modifier.guideAnchor] 上报真实组件位置与尺寸，
 * 以便指导覆盖层按 `anchorKey` 精准镂空高亮。
 */
object GuideAnchorRegistry {
    private val anchors = mutableStateMapOf<String, GuidePixelRect>()

    fun update(key: String, rect: GuidePixelRect) {
        val clean = key.trim()
        if (clean.isEmpty()) return
        if (anchors[clean] != rect) {
            anchors[clean] = rect
        }
    }

    fun get(key: String?): GuidePixelRect? {
        val clean = key?.trim().orEmpty()
        if (clean.isEmpty()) return null
        return anchors[clean]
    }

    fun remove(key: String) {
        anchors.remove(key.trim())
    }
}

/**
 * 为任意 Compose 组件绑定指导锚点键；布局确定后自动上报其窗口坐标系矩形，
 * 组件离开组合时自动注销（避免遮罩框住已不在屏幕上的陈旧位置）。
 */
fun Modifier.guideAnchor(key: String): Modifier = composed {
    DisposableEffect(key) {
        onDispose { GuideAnchorRegistry.remove(key) }
    }
    onGloballyPositioned { coords ->
        if (coords.isAttached) {
            val b = coords.boundsInWindow()
            GuideAnchorRegistry.update(
                key = key,
                rect = GuidePixelRect(
                    left = b.left,
                    top = b.top,
                    right = b.right,
                    bottom = b.bottom,
                ),
            )
        }
    }
}
