package com.nongyu.appplus.settings.ui

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.settings.model.SettingsSnapshot
import com.nongyu.appplus.shell.state.SettingsPanelState
import com.nongyu.appplus.timetable.logic.CoursePalette
import com.nongyu.appplus.timetable.logic.SchedulePalette
import com.nongyu.appplus.timetable.logic.TimetableColorConfig
import com.nongyu.appplus.timetable.logic.TimetableColorPreset

internal fun SettingsSnapshot.toTimetableColorConfig(): TimetableColorConfig =
    TimetableColorConfig(
        preset = TimetableColorPreset.fromIndex(cardColorPreset),
        customColorsArgb = cardCustomColors,
    )

private fun defaultCustomPalette(): List<Long> =
    List(6) { i ->
        CoursePalette.backgroundArgb(
            slot = i * 4,
            spanning = false,
            config = TimetableColorConfig(preset = TimetableColorPreset.FRESH),
        )
    }

private fun argbToHsv(argb: Long): FloatArray {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(argb.toInt(), hsv)
    return hsv
}

private fun hsvToArgbLong(h: Float, s: Float, v: Float): Long {
    val c = AndroidColor.HSVToColor(
        floatArrayOf(
            ((h % 360f) + 360f) % 360f,
            s.coerceIn(0f, 1f),
            v.coerceIn(0f, 1f),
        ),
    )
    return c.toLong() and 0xFFFFFFFFL
}

/**
 * 课程表「卡片色系」设置弹窗内容：
 * - 实时预览（课程与日程共用同一色系 + 深中性灰文字）
 * - 预设色系选择
 * - 点击「自定义 +」后展开：上方逐个点选色槽圆点，下方绘画软件式 2D SV 选色框 + 色相条单独调色
 */
@Composable
internal fun TimetableColorSchemeSubpage(
    settingsState: SettingsPanelState,
    titleColor: Color,
    subColor: Color,
) {
    val colors = NongyuTheme.colors
    val snap = settingsState.snapshot
    val activeConfig = snap.toTimetableColorConfig()
    val brand = colors.brand.colorBrand

    val customList = snap.cardCustomColors.ifEmpty { defaultCustomPalette() }
    var editingCustom by remember {
        mutableStateOf(activeConfig.preset == TimetableColorPreset.CUSTOM)
    }
    var selectedSlot by remember { mutableIntStateOf(0) }
    val safeSelectedSlot = selectedSlot.coerceIn(0, customList.lastIndex)

    val initialHsv = remember(safeSelectedSlot, customList[safeSelectedSlot]) {
        argbToHsv(customList[safeSelectedSlot])
    }
    var hue by remember(safeSelectedSlot, customList[safeSelectedSlot]) {
        mutableFloatStateOf(initialHsv[0])
    }
    var sat by remember(safeSelectedSlot, customList[safeSelectedSlot]) {
        mutableFloatStateOf(initialHsv[1])
    }
    var value by remember(safeSelectedSlot, customList[safeSelectedSlot]) {
        mutableFloatStateOf(initialHsv[2])
    }

    fun applyConfig(next: TimetableColorConfig) {
        CoursePalette.activeConfig = next
        settingsState.updateSnapshot {
            copy(
                cardColorPreset = next.preset.index,
                cardCustomColors = next.customColorsArgb,
            )
        }
    }

    fun updateSlotColor(h: Float, s: Float, v: Float) {
        hue = h
        sat = s
        value = v
        val nextList = customList.toMutableList()
        nextList[safeSelectedSlot] = hsvToArgbLong(h, s, v)
        applyConfig(
            TimetableColorConfig(
                preset = TimetableColorPreset.CUSTOM,
                customColorsArgb = nextList,
            ),
        )
    }

    // 1. 实时效果预览
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface.colorCard)
            .border(1.dp, colors.surface.colorOutline.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "实时预览（课程与日程统一配色）",
            color = titleColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val samples = listOf(
                Triple("高等数学", "10-A208", 0),
                Triple("程序设计", "10-A304", 1),
                Triple("大学物理", "10-B213", 2),
                Triple("我的日程", "图书馆", 3),
            )
            samples.forEach { (name, room, idx) ->
                val bgArgb = if (idx == 3) {
                    SchedulePalette.backgroundArgb(idx, spanning = false, config = activeConfig)
                } else {
                    val slot = if (activeConfig.preset == TimetableColorPreset.CUSTOM) idx else idx * 6
                    CoursePalette.backgroundArgb(slot, spanning = false, config = activeConfig)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(bgArgb.toInt()))
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = name,
                        color = Color(CoursePalette.PRIMARY_TEXT_ARGB.toInt()),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = room,
                        color = Color(CoursePalette.SECONDARY_TEXT_ARGB.toInt()),
                        fontSize = 8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    // 2. 自定义 + 入口（点击后在上方逐个点选色槽圆点，下方绘画选色框单独调该颜色）
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface.colorCard)
            .border(
                width = if (activeConfig.preset == TimetableColorPreset.CUSTOM) 1.5.dp else 1.dp,
                color = if (activeConfig.preset == TimetableColorPreset.CUSTOM) brand
                else colors.surface.colorOutline.copy(alpha = 0.4f),
                shape = RoundedCornerShape(14.dp),
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    editingCustom = !editingCustom
                    if (editingCustom && activeConfig.preset != TimetableColorPreset.CUSTOM) {
                        applyConfig(
                            TimetableColorConfig(
                                preset = TimetableColorPreset.CUSTOM,
                                customColorsArgb = customList,
                            ),
                        )
                    }
                },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "自定义 +",
                    color = if (activeConfig.preset == TimetableColorPreset.CUSTOM) brand else titleColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (editingCustom) "点选下方色点，单独调整每个颜色" else "点击逐个自定义色系中的每个颜色",
                    color = subColor,
                    fontSize = 10.sp,
                )
            }
            if (editingCustom && customList.size > 2) {
                Text(
                    text = "删当前色",
                    color = Color(0xFFD94848),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            val next = customList.toMutableList()
                            next.removeAt(safeSelectedSlot)
                            selectedSlot = safeSelectedSlot.coerceAtMost(next.lastIndex)
                            applyConfig(
                                TimetableColorConfig(
                                    preset = TimetableColorPreset.CUSTOM,
                                    customColorsArgb = next,
                                ),
                            )
                        }
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
        }

        if (editingCustom) {
            // 上方：逐个颜色圆点 + 添加色槽按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                customList.forEachIndexed { idx, argb ->
                    val isSelected = idx == safeSelectedSlot
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(argb.toInt()))
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) brand else colors.surface.colorOutline.copy(alpha = 0.55f),
                                shape = CircleShape,
                            )
                            .clickable {
                                selectedSlot = idx
                                if (activeConfig.preset != TimetableColorPreset.CUSTOM) {
                                    applyConfig(
                                        TimetableColorConfig(
                                            preset = TimetableColorPreset.CUSTOM,
                                            customColorsArgb = customList,
                                        ),
                                    )
                                }
                            },
                    )
                }
                if (customList.size < 8) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(colors.surface.colorBackground)
                            .border(1.dp, brand.copy(alpha = 0.6f), CircleShape)
                            .clickable {
                                val nextHue = ((hue + 45f) % 360f)
                                val nextColor = hsvToArgbLong(nextHue, sat.coerceAtLeast(0.18f), value.coerceAtLeast(0.88f))
                                val next = customList + nextColor
                                selectedSlot = next.lastIndex
                                applyConfig(
                                    TimetableColorConfig(
                                        preset = TimetableColorPreset.CUSTOM,
                                        customColorsArgb = next,
                                    ),
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "+",
                            color = brand,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // 下方：绘画软件式 2D SV 选色框（只修改当前选中的圆点）
            val pureHueColor = Color(CoursePalette.hslToArgb(hue, 1f, 0.5f).toInt())
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .pointerInput(safeSelectedSlot, hue) {
                        detectTapGestures { pos ->
                            val s = (pos.x / size.width).coerceIn(0f, 1f)
                            val v = (1f - pos.y / size.height).coerceIn(0f, 1f)
                            updateSlotColor(hue, s, v)
                        }
                    }
                    .pointerInput(safeSelectedSlot, hue) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val s = (change.position.x / size.width).coerceIn(0f, 1f)
                            val v = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                            updateSlotColor(hue, s, v)
                        }
                    },
            ) {
                drawRect(
                    brush = Brush.horizontalGradient(listOf(Color.White, pureHueColor)),
                )
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))),
                )
                val cx = sat.coerceIn(0f, 1f) * size.width
                val cy = (1f - value.coerceIn(0f, 1f)) * size.height
                drawCircle(
                    color = Color.White,
                    radius = 7.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx()),
                )
                drawCircle(
                    color = Color(0xFF1E293B),
                    radius = 8.5.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }

            // 360° 色相滑条
            val hueStops = List(7) { i ->
                Color(CoursePalette.hslToArgb(i * 60f, 0.9f, 0.55f).toInt())
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .pointerInput(safeSelectedSlot, sat, value) {
                        detectTapGestures { pos ->
                            val h = ((pos.x / size.width).coerceIn(0f, 1f)) * 360f
                            updateSlotColor(h, sat, value)
                        }
                    }
                    .pointerInput(safeSelectedSlot, sat, value) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val h = ((change.position.x / size.width).coerceIn(0f, 1f)) * 360f
                            updateSlotColor(h, sat, value)
                        }
                    },
            ) {
                drawRect(brush = Brush.horizontalGradient(hueStops))
                val hx = (hue.coerceIn(0f, 360f) / 360f) * size.width
                drawCircle(
                    color = Color.White,
                    radius = 9.dp.toPx(),
                    center = Offset(hx, size.height / 2f),
                    style = Stroke(width = 2.5.dp.toPx()),
                )
            }
        }
    }

    // 3. 预设色系列表
    TimetableColorPreset.entries
        .filter { it != TimetableColorPreset.CUSTOM }
        .forEach { preset ->
            val selected = activeConfig.preset == preset
            val previewConfig = TimetableColorConfig(preset = preset)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface.colorCard)
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) brand else colors.surface.colorOutline.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(12.dp),
                    )
                    .clickable {
                        editingCustom = false
                        applyConfig(
                            TimetableColorConfig(
                                preset = preset,
                                customColorsArgb = customList,
                            ),
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = preset.label,
                    color = if (selected) brand else titleColor,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    SchedulePalette.all(previewConfig).forEach { argb ->
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(Color(argb.toInt())),
                        )
                    }
                }
            }
        }
    Spacer(Modifier.height(4.dp))
}
