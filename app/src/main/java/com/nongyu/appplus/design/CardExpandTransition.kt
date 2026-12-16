package com.nongyu.appplus.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 可复用的「卡片点击放大 → 顶部绿色封面渐变为详情页顶部绿色渐变」过渡原点信息。
 *
 * 任何列表卡片（探索二课卡片、二课列表卡片、探索帖子等）在点击跳转前记录自身在根坐标系中的矩形与圆角，
 * 详情页包裹 [CardExpandTransitionContainer] 即可自动获得零重排的 60/120fps GPU 放大过渡动画。
 */
data class CardExpandOrigin(
    val boundsInRoot: Rect,
    val cornerDp: Dp = 16.dp,
    val startCoverColors: List<Color> = emptyList(),
)

/**
 * 轻量级过渡协调器：列表卡片点击时写入 [pendingOrigin]，详情页首帧消费并清空。
 */
object CardExpandCoordinator {
    private var pendingOrigin: CardExpandOrigin? = null

    fun capture(origin: CardExpandOrigin) {
        pendingOrigin = origin
    }

    fun consume(): CardExpandOrigin? {
        val current = pendingOrigin
        pendingOrigin = null
        return current
    }
}

/**
 * 记录卡片在根坐标系中的位置，方便任意列表卡片一键接入放大过渡。
 */
fun Modifier.rememberCardExpandBounds(
    onBoundsChanged: (Rect) -> Unit,
): Modifier = this.onGloballyPositioned { coords ->
    onBoundsChanged(coords.boundsInRoot())
}

/**
 * 可复用的纯 GPU 零重排卡片放大 + 顶部渐变过渡容器：
 * - 子树只在最终全屏尺寸测量一次，动画全程只驱动 `graphicsLayer`（`scaleX/scaleY/translation/clip`），
 *   彻底避免每帧重新 `measure/layout` 导致的卡顿掉帧；
 * - 减去容器自身在根窗口的偏移（状态栏避让），保证首帧与原卡片严丝合缝；
 * - 顶部封面色带从 [CardExpandOrigin.startCoverColors]（或 [startTopColor]）平滑插值渐变为 [endHeroGradientColors]，
 *   并在展开到位后柔和交接给详情页顶部 Hero 横幅。
 */
@Composable
fun CardExpandTransitionContainer(
    transitionKey: Any?,
    startTopColor: Color,
    endHeroGradientColors: List<Color>,
    surfaceColor: Color,
    modifier: Modifier = Modifier,
    durationMillis: Int = 340,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val origin = remember(transitionKey) { CardExpandCoordinator.consume() }
    val progress = remember(transitionKey) { Animatable(0f) }
    var containerLeftPx by remember(transitionKey) { mutableFloatStateOf(0f) }
    var containerTopPx by remember(transitionKey) { mutableFloatStateOf(0f) }

    LaunchedEffect(transitionKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
        )
    }

    val t = progress.value
    if (origin == null || origin.boundsInRoot.width <= 1f || origin.boundsInRoot.height <= 1f || t >= 0.999f) {
        val fallbackScale = if (origin == null && t < 0.999f) 0.96f + 0.04f * t else 1f
        val fallbackAlpha = if (origin == null && t < 0.999f) t else 1f
        Box(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = fallbackScale
                    scaleY = fallbackScale
                    alpha = fallbackAlpha
                },
        ) {
            content()
        }
        return
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                val r = coords.boundsInRoot()
                containerLeftPx = r.left
                containerTopPx = r.top
            },
    ) {
        val fullW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val fullH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val rect = origin.boundsInRoot
        val localLeft = rect.left - containerLeftPx
        val localTop = rect.top - containerTopPx

        val startScaleX = (rect.width / fullW).coerceIn(0.05f, 1f)
        val startScaleY = (rect.height / fullH).coerceIn(0.05f, 1f)
        val curScaleX = startScaleX + (1f - startScaleX) * t
        val curScaleY = startScaleY + (1f - startScaleY) * t
        val curTransX = localLeft * (1f - t)
        val curTransY = localTop * (1f - t)
        val curCorner = (origin.cornerDp.value * (1f - t)).dp

        val startColors = if (origin.startCoverColors.isNotEmpty()) {
            origin.startCoverColors
        } else {
            listOf(startTopColor, startTopColor)
        }
        val targets = if (endHeroGradientColors.size >= 2) {
            endHeroGradientColors
        } else {
            listOf(startTopColor, startTopColor)
        }
        val maxStops = maxOf(startColors.size, targets.size)
        val morphedGradient = remember(t, startColors, targets) {
            List(maxStops) { idx ->
                val sc = startColors[idx.coerceAtMost(startColors.lastIndex)]
                val ec = targets[idx.coerceAtMost(targets.lastIndex)]
                lerp(sc, ec, t)
            }
        }

        // 内容从早期就开始柔和淡入，避免中段出现空白白框
        val contentAlpha = (t / 0.55f).coerceIn(0.12f, 1f)
        val coverAlpha = (1f - ((t - 0.50f) / 0.50f).coerceIn(0f, 1f))
        val startPadTop = (12f / startScaleY).coerceAtMost(64f)
        val startCoverH = (66f / startScaleY).coerceAtMost(260f)
        val coverTopPad = (startPadTop + (78f - startPadTop) * t).dp
        val coverHorizontalPad = (12f + 4f * t).dp
        val coverHeight = (startCoverH + (108f - startCoverH) * t).dp
        val coverCorner = (10f + 8f * t).dp

        // 全屏一次布局，全程纯 GPU graphicsLayer 变换（零重排）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = curScaleX
                    scaleY = curScaleY
                    translationX = curTransX
                    translationY = curTransY
                    shape = RoundedCornerShape(curCorner)
                    clip = true
                }
                .background(surfaceColor),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = contentAlpha },
            ) {
                content()
            }

            if (coverAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = coverHorizontalPad,
                            end = coverHorizontalPad,
                            top = coverTopPad,
                        )
                        .height(coverHeight)
                        .graphicsLayer { alpha = coverAlpha }
                        .clip(RoundedCornerShape(coverCorner))
                        .background(Brush.linearGradient(morphedGradient)),
                )
            }
        }
    }
}
