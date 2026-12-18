package com.nongyu.appplus.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.net.core.NetworkOverlayState
import kotlinx.coroutines.delay

/**
 * 全局网络阻塞遮板 + 加载动画 + 429「操作频繁」提示条（挂在应用根层，覆盖所有页面）。
 */
@Composable
fun GlobalNetworkOverlay() {
    val colors = NongyuTheme.colors
    val activeIo by NetworkOverlayState.activeForegroundIoCount.collectAsState()
    val retrying429 by NetworkOverlayState.isRetrying429.collectAsState()
    val tooltip by NetworkOverlayState.tooltipEvent.collectAsState()

    var blockingVisible by remember { mutableStateOf(false) }
    LaunchedEffect(activeIo, retrying429) {
        if (retrying429) {
            blockingVisible = true
        } else if (activeIo > 0) {
            // 超过 300ms 的网络 I/O 阻塞才亮全屏遮板，避免瞬时请求闪烁
            delay(300L)
            blockingVisible = true
        } else {
            blockingVisible = false
        }
    }

    LaunchedEffect(tooltip?.id) {
        val current = tooltip ?: return@LaunchedEffect
        delay(2600L)
        NetworkOverlayState.consumeTooltip(current.id)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (blockingVisible) {
            val infinite = rememberInfiniteTransition(label = "globalNetLoad")
            val spin by infinite.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 850, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "globalNetSpin",
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                    ) { },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.surface.colorCard)
                        .border(1.dp, colors.surface.colorOutline.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val accent = colors.brand.colorBrand
                    Canvas(
                        modifier = Modifier
                            .size(30.dp)
                            .graphicsLayer { rotationZ = spin },
                    ) {
                        drawCircle(
                            color = accent.copy(alpha = 0.18f),
                            style = Stroke(width = 3.dp.toPx()),
                        )
                        drawArc(
                            color = accent,
                            startAngle = 0f,
                            sweepAngle = 255f,
                            useCenter = false,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                    Text(
                        text = if (retrying429) "请求繁忙，正在重试..." else "正在加载...",
                        color = colors.surface.colorText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = tooltip != null,
            enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { -it },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 14.dp, start = 20.dp, end = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xEB1F2937))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFFF59E0B)),
                )
                Text(
                    text = tooltip?.message.orEmpty(),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
