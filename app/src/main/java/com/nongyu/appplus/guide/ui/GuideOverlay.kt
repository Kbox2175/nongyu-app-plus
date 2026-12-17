package com.nongyu.appplus.guide.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.LocalAvatarBitmapLoader
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.guide.data.GuideRepository
import com.nongyu.appplus.guide.data.GuideSeenStore
import com.nongyu.appplus.guide.logic.GuideLogic
import com.nongyu.appplus.guide.model.GuidePixelRect
import com.nongyu.appplus.guide.model.GuideStepDto
import com.nongyu.appplus.shell.state.CurrentPageHolder
import com.nongyu.appplus.shell.state.PageNavigator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * 指导覆盖层宿主：挂在壳层最顶层。
 *
 * 职责：消费 [GuideController] 的请求 → 拉后端配置 → 判定是否展示 → 渲染 [GuideOverlay] →
 * 结束/跳过时写本地已读版本并异步上报后端。完全由后端配置驱动，这里不含任何具体指导内容。
 */
@Composable
fun GuideHost(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { GuideRepository(context) }
    val seenStore = remember { GuideSeenStore(context) }

    val request = GuideController.pending.value
    LaunchedEffect(request?.id) {
        val req = request ?: return@LaunchedEffect
        GuideController.consume(req.id)
        val config = withContext(Dispatchers.IO) { repo.fetch(req.key) }.getOrNull()
            ?: return@LaunchedEffect // 404 / 网络失败：静默不打扰（没有指导就是没有指导）
        if (!config.enabled || config.steps.isEmpty()) return@LaunchedEffect
        if (!req.force && !GuideLogic.shouldAutoShow(config, seenStore.seenVersionOf(req.key))) {
            return@LaunchedEffect
        }
        GuideController.start(req.key, config)
    }

    val session = GuideController.session
    LaunchedEffect(session?.key) { CurrentPageHolder.updateGuide(session?.key) }

    // 切到某一步时，若该步声明了 targetPage（第 0 步回落顶层 targetPage），先跳过去
    LaunchedEffect(session?.key, session?.stepIndex) {
        val s = session ?: return@LaunchedEffect
        val step = s.config.steps[s.stepIndex]
        val target = step.targetPage ?: s.config.targetPage.takeIf { s.stepIndex == 0 }
        if (!target.isNullOrBlank() && CurrentPageHolder.current.substringBefore('@') != target) {
            PageNavigator.navigateTo(target, recordBackStack = false)
        }
    }

    if (session == null) return

    fun finish(skipped: Boolean) {
        val s = GuideController.session ?: return
        seenStore.markSeen(s.key, s.config.version)
        scope.launch(Dispatchers.IO) { repo.reportSeen(s.key, s.config.version, skipped) }
        GuideController.end()
    }

    GuideOverlay(
        session = session,
        onNext = {
            if (session.stepIndex >= session.config.steps.lastIndex) finish(skipped = false)
            else GuideController.goTo(session.stepIndex + 1)
        },
        onSkip = { finish(skipped = true) },
        modifier = modifier,
    )
}

@Composable
private fun GuideOverlay(
    session: GuideSession,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val config = session.config
    val step = config.steps[session.stepIndex]
    val isLast = session.stepIndex == config.steps.lastIndex
    val density = LocalDensity.current

    val maskOn = GuideLogic.effectiveMaskEnabled(step)
    val maskClickable = step.maskClickable ?: false
    val targetClickable = step.targetClickable ?: false
    val requireConfirm = GuideLogic.effectiveRequireConfirm(step)
    val skippable = GuideLogic.effectiveSkippable(config, step)

    // 不可跳过时吞掉返回键，避免绕过必看指导
    BackHandler(enabled = true) { if (skippable) onSkip() }

    var origin by remember { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() },
    ) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        fun dp(v: Float) = with(density) { v.dp.toPx() }

        val mask = step.mask
        val padPx = dp(mask?.paddingDp ?: 6f)
        val anchor = GuideAnchorRegistry.get(step.spotlight?.anchorKey)?.let {
            GuidePixelRect(it.left - origin.x, it.top - origin.y, it.right - origin.x, it.bottom - origin.y)
        }
        val hole = GuideLogic.resolveSpotlightRect(step.spotlight, anchor, wPx, hPx, padPx)
        val showConfirm = GuideLogic.shouldShowConfirm(
            maskOn = maskOn,
            hasSpotlight = hole != null,
            maskClickable = maskClickable,
            targetClickable = targetClickable,
            requireConfirm = requireConfirm,
        )

        // ── 1. 暗色遮罩 + 镂空（只画，不拦截）──
        if (maskOn) {
            val dim = (mask?.dimAlpha ?: 0.55f).coerceIn(0f, 1f)
            val corner = dp(mask?.cornerDp ?: 14f)
            val circle = mask?.shape == "circle"
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
            ) {
                drawRect(Color.Black.copy(alpha = dim))
                hole?.let { r ->
                    if (circle) {
                        drawCircle(
                            color = Color.Transparent,
                            radius = maxOf(r.width, r.height) / 2f,
                            center = Offset((r.left + r.right) / 2f, (r.top + r.bottom) / 2f),
                            blendMode = BlendMode.Clear,
                        )
                    } else {
                        drawRoundRect(
                            color = Color.Transparent,
                            topLeft = Offset(r.left, r.top),
                            size = Size(r.width, r.height),
                            cornerRadius = CornerRadius(corner, corner),
                            blendMode = BlendMode.Clear,
                        )
                    }
                }
            }
        }

        // ── 2. 拦截面板：镂空区没有节点 = 事件天然穿透到底层真实组件 ──
        if (maskOn) {
            val advanceOnTap = !requireConfirm
            if (!maskClickable) {
                if (hole == null) {
                    TapPanel(0f, 0f, wPx, hPx, advanceOnTap, onNext)
                } else {
                    TapPanel(0f, 0f, wPx, hole.top, advanceOnTap, onNext)
                    TapPanel(0f, hole.bottom, wPx, hPx - hole.bottom, advanceOnTap, onNext)
                    TapPanel(0f, hole.top, hole.left, hole.height, advanceOnTap, onNext)
                    TapPanel(hole.right, hole.top, wPx - hole.right, hole.height, advanceOnTap, onNext)
                }
            }
            if (hole != null && !targetClickable) {
                TapPanel(hole.left, hole.top, hole.width, hole.height, advanceOnTap, onNext)
            }
        }

        // ── 3. 屏幕居中大图（image.position == screen_center）──
        val image = step.image
        if (image != null && image.position == "screen_center") {
            GuideImage(
                url = image.url,
                widthDp = image.widthDp,
                heightDp = image.heightDp,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // ── 4. 说明文字卡 ──
        val box = step.textBox
        val margin = dp(12f)
        val cardWidthPx = dp(if (box.widthDp > 0f) box.widthDp else 260f)
            .coerceAtMost(wPx - margin * 2)
        Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                GuideCard(
                    step = step,
                    stepIndex = session.stepIndex,
                    stepCount = config.steps.size,
                    showConfirm = showConfirm,
                    showSkip = skippable,
                    isLast = isLast,
                    fixedHeight = box.heightDp?.takeIf { it > 0f }?.dp,
                    onNext = onNext,
                    onSkip = onSkip,
                )
            },
        ) { measurables, c ->
            val cardW = cardWidthPx.roundToInt()
            val p = measurables.first().measure(Constraints(minWidth = cardW, maxWidth = cardW, maxHeight = c.maxHeight))
            val (x, y) = GuideLogic.placeTextBox(
                target = hole,
                placement = box.placement,
                boxW = p.width.toFloat(),
                boxH = p.height.toFloat(),
                offsetX = dp(box.offsetX),
                offsetY = dp(box.offsetY),
                screenW = c.maxWidth.toFloat(),
                screenH = c.maxHeight.toFloat(),
                margin = margin,
            )
            layout(c.maxWidth, c.maxHeight) { p.place(IntOffset(x.roundToInt(), y.roundToInt())) }
        }
    }
}

/** 一块拦截点击的矩形面板（尺寸为 0 或负时不渲染）。 */
@Composable
private fun TapPanel(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    advanceOnTap: Boolean,
    onNext: () -> Unit,
) {
    if (width <= 0.5f || height <= 0.5f) return
    val density = LocalDensity.current
    Box(
        modifier = Modifier
            .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
            .size(with(density) { width.toDp() }, with(density) { height.toDp() })
            .pointerInput(advanceOnTap) {
                detectTapGestures { if (advanceOnTap) onNext() }
            },
    )
}

@Composable
private fun GuideCard(
    step: GuideStepDto,
    stepIndex: Int,
    stepCount: Int,
    showConfirm: Boolean,
    showSkip: Boolean,
    isLast: Boolean,
    fixedHeight: Dp?,
    onNext: () -> Unit,
    onSkip: () -> Unit,
) {
    val colors = NongyuTheme.colors
    val accent = colors.brand.colorBrand
    val image = step.image
    val confirmLabel = step.confirmText?.takeIf { it.isNotBlank() } ?: if (isLast) "知道了" else "下一步"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (fixedHeight != null) Modifier.height(fixedHeight) else Modifier)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface.colorCard)
            .border(1.dp, colors.surface.colorOutline, RoundedCornerShape(18.dp))
            // 卡内点击自己消费，不落到下面的拦截面板
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (image != null && image.position == "above_text") {
            GuideImage(image.url, image.widthDp, image.heightDp, Modifier.align(Alignment.CenterHorizontally))
        }

        if (image != null && (image.position == "left" || image.position == "right")) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (image.position == "left") GuideImage(image.url, image.widthDp, image.heightDp)
                GuideText(step.text, Modifier.weight(1f))
                if (image.position == "right") GuideImage(image.url, image.widthDp, image.heightDp)
            }
        } else {
            GuideText(step.text, Modifier.fillMaxWidth())
        }

        if (image != null && image.position == "below_text") {
            GuideImage(image.url, image.widthDp, image.heightDp, Modifier.align(Alignment.CenterHorizontally))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (stepCount > 1) {
                    Text(
                        text = "${stepIndex + 1}/$stepCount",
                        color = colors.surface.colorTextSecondary,
                        fontSize = 12.sp,
                    )
                }
                if (showSkip) {
                    Text(
                        text = "跳过",
                        color = colors.surface.colorTextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onSkip)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
            }
            if (showConfirm) {
                Text(
                    text = confirmLabel,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent)
                        .clickable(onClick = onNext)
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                )
            } else {
                Spacer(Modifier.width(1.dp))
            }
        }
    }
}

@Composable
private fun GuideText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = NongyuTheme.colors.surface.colorText,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        textAlign = TextAlign.Start,
        modifier = modifier,
    )
}

/** 指导配图：走统一的位图加载器（带缓存）；加载失败则不占位，避免空白框。 */
@Composable
private fun GuideImage(
    url: String,
    widthDp: Float,
    heightDp: Float,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val loader = LocalAvatarBitmapLoader.current
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        bitmap = runCatching { loader(context, url) }.getOrNull()?.asImageBitmap()
    }
    val bmp = bitmap ?: return
    Image(
        bitmap = bmp,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(
                width = if (widthDp > 0f) widthDp.dp else 180.dp,
                height = if (heightDp > 0f) heightDp.dp else 110.dp,
            )
            .clip(RoundedCornerShape(12.dp)),
    )
}
