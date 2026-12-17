package com.nongyu.appplus.timetable.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nongyu.appplus.design.NongyuTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import com.nongyu.appplus.timetable.data.TermStartHolder
import com.nongyu.appplus.timetable.data.weekOfTerm
import com.nongyu.appplus.timetable.model.PERIOD_COUNT
import com.nongyu.appplus.timetable.model.TOTAL_WEEKS
import com.nongyu.appplus.timetable.logic.ScheduleDraft
import com.nongyu.appplus.timetable.logic.ScheduleTimeHelper
import com.nongyu.appplus.timetable.logic.ScheduleTimeSpec
import com.nongyu.appplus.timetable.logic.WEEKDAY_LABELS
import com.nongyu.appplus.timetable.model.ScheduleEntry

/**
 * 「添加日程」表单（票 #14 / 需求 12，字段按 #16 决策的六字段）。
 *
 * **不再是 Dialog**：住进导航栏变形容器里（与点课开详情卡同一套动画），
 * 所以本组件只负责内容，外框（圆角/虚化/拉高动画）由 MainShell 负责。
 *
 * 六字段：标题 / 内容 / 地点 / 起止节次 / 周次 / 颜色。
 * 周次本期简化为「当前周」（周次多选的复杂态留给后续），颜色给 6 个色点。
 *
 * 内容区必须 `verticalScroll`：导航栏容器高度有限，六字段一定超出；
 * 而**保存按钮不能放进滚动区**（上次删除按钮就是这么被裁掉的），
 * 所以它固定在本组件底部、滚动区之外。
 */
@Composable
fun ScheduleFormContent(
    draft: ScheduleDraft,
    uiScale: Float,
    onSave: (ScheduleEntry) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    /** 下拉横杠时向 Shell 回报位移（dp，正数=向下），用于跟手 / 关闭判定。 */
    onHandleDrag: (deltaDp: Float) -> Unit = {},
    onHandleDragEnd: () -> Unit = {},
    onMeasureHeight: (Dp) -> Unit = {},
) {
    val colors = NongyuTheme.colors
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp
    val density = LocalDensity.current
    val context = LocalContext.current

    var headerPx by remember { mutableIntStateOf(0) }
    var bodyPx by remember { mutableIntStateOf(0) }
    var footerPx by remember { mutableIntStateOf(0) }
    val verticalPadPx = with(density) { (s(4.dp) * 2).roundToPx() }
    val totalMeasuredPx = headerPx + bodyPx + footerPx + verticalPadPx
    LaunchedEffect(headerPx, bodyPx, footerPx) {
        if (headerPx > 0 && bodyPx > 0 && footerPx > 0) {
            onMeasureHeight(with(density) { totalMeasuredPx.toDp() })
        }
    }

    var day by remember(draft) { mutableIntStateOf(draft.day.coerceIn(0, 6)) }
    var selectedWeeks by remember(draft) { mutableStateOf(setOf(draft.week.coerceIn(1, TOTAL_WEEKS))) }
    var allWeeks by remember(draft) { mutableStateOf(false) }
    var showWeekPicker by remember { mutableStateOf(false) }
    var title by remember(draft) { mutableStateOf(draft.title) }
    var content by remember(draft) { mutableStateOf(draft.content) }
    var location by remember(draft) { mutableStateOf(draft.location) }
    var startPeriod by remember(draft) { mutableIntStateOf(draft.initialPeriod.coerceIn(1, PERIOD_COUNT)) }
    var spanPeriods by remember(draft) { mutableIntStateOf(1) }
    var useExactTime by remember(draft) {
        mutableStateOf(draft.initialStartMinute != null && draft.initialEndMinute != null)
    }
    val defaultRange = remember(draft) {
        ScheduleTimeHelper.periodDefaultMinutes(draft.initialPeriod, draft.initialPeriod)
    }
    var startMinute by remember(draft) {
        mutableIntStateOf(draft.initialStartMinute ?: defaultRange.first)
    }
    var endMinute by remember(draft) {
        mutableIntStateOf(draft.initialEndMinute ?: defaultRange.second)
    }
    var colorIndex by remember(draft) { mutableIntStateOf(draft.colorIndex) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            // 卡片内部消费点击：不消费会穿透到「卡片外退出层」，点卡片内部就退出了
            .clickable(
                indication = null,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            ) { }
            .padding(horizontal = s(16.dp), vertical = s(4.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { headerPx = it.height },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ---- 可拖拽的横杠（命中区 56×18，视觉 40×4），与课程详情卡同一套 ----
            // 拖到最底 = 关闭表单（与详情卡退出同一手感）
            Box(
                modifier = Modifier
                    .width(s(56.dp))
                    .height(s(18.dp))
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dy -> onHandleDrag(dy / density.density) },
                            onDragEnd = onHandleDragEnd,
                            onDragCancel = onHandleDragEnd,
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(s(40.dp))
                        .height(s(4.dp))
                        .clip(RoundedCornerShape(s(2.dp)))
                        .background(colors.surface.colorOutline.copy(alpha = 0.55f)),
                )
            }

            // 标题与整体内容下移 10dp（维护者要求「卡片内容整体往下」）
            Spacer(Modifier.height(s(10.dp)))

            Text(
                text = "添加日程",
                color = colors.surface.colorText,
                // 标题放大到 15sp（与课程详情卡课名同级），原来 12sp 明显偏小
                fontSize = (15f * uiScale).sp,
                lineHeight = (18f * uiScale).sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(s(2.dp)))
            val weekHeaderText = when {
                allWeeks || selectedWeeks.isEmpty() -> "每周"
                selectedWeeks.size == 1 -> "第${selectedWeeks.first()}周"
                else -> "第${selectedWeeks.sorted().joinToString("、")}周"
            }
            Text(
                text = "${WEEKDAY_LABELS.getOrNull(day) ?: ""} · $weekHeaderText",
                color = colors.brand.colorBrand,
                fontSize = (8.5f * uiScale).sp,
                lineHeight = (11f * uiScale).sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(s(6.dp)))
        }

        // ---- 可滚动字段区（内部单列量出自然总高度）----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { bodyPx = it.height },
                verticalArrangement = Arrangement.spacedBy(s(6.dp)),
            ) {
            // 0 星期（单行等宽平铺，手机端绝不换行）
            FieldLabel("星期", uiScale)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(s(3.dp)),
            ) {
                val shortWeekdays = listOf("一", "二", "三", "四", "五", "六", "日")
                shortWeekdays.forEachIndexed { idx, label ->
                    ChoiceChip(
                        label = label,
                        active = day == idx,
                        uiScale = uiScale,
                        modifier = Modifier.weight(1f),
                        horizontalPadding = 0.dp,
                    ) { day = idx }
                }
            }

            // 1 标题
            FieldLabel("标题", uiScale)
            InputBox(uiScale) {
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    textStyle = TextStyle(
                        color = colors.surface.colorText,
                        fontSize = (9.5f * uiScale).sp,
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 2 内容
            FieldLabel("内容", uiScale)
            InputBox(uiScale) {
                BasicTextField(
                    value = content,
                    onValueChange = { content = it },
                    textStyle = TextStyle(
                        color = colors.surface.colorText,
                        fontSize = (9.5f * uiScale).sp,
                    ),
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 3 地点
            FieldLabel("地点", uiScale)
            InputBox(uiScale) {
                BasicTextField(
                    value = location,
                    onValueChange = { location = it },
                    textStyle = TextStyle(
                        color = colors.surface.colorText,
                        fontSize = (9.5f * uiScale).sp,
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 4 时间模式切换（原型风格分段容器：浅灰底槽 + 选中态白底绿字）
            FieldLabel("时间方式", uiScale)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(s(11.dp)))
                    .background(colors.surface.colorBackground)
                    .padding(s(3.dp)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(s(4.dp)),
                ) {
                    SegmentTab(
                        label = "按节次",
                        active = !useExactTime,
                        uiScale = uiScale,
                        modifier = Modifier.weight(1f),
                    ) { useExactTime = false }
                    SegmentTab(
                        label = "特定时间",
                        active = useExactTime,
                        uiScale = uiScale,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (!useExactTime) {
                            val ep = (startPeriod + spanPeriods - 1).coerceAtMost(PERIOD_COUNT)
                            val (sm, em) = ScheduleTimeHelper.periodDefaultMinutes(startPeriod, ep)
                            startMinute = sm
                            endMinute = em
                        }
                        useExactTime = true
                    }
                }
            }

            if (!useExactTime) {
                val endP = (startPeriod + spanPeriods - 1).coerceAtMost(PERIOD_COUNT)
                FieldLabel("起止节次（第 $startPeriod–$endP 节）", uiScale)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(s(3.dp)),
                ) {
                    for (p in 1..PERIOD_COUNT) {
                        ChoiceChip(
                            label = p.toString(),
                            active = startPeriod == p,
                            uiScale = uiScale,
                            modifier = Modifier.weight(1f),
                            horizontalPadding = 0.dp,
                        ) { startPeriod = p }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(s(5.dp)),
                ) {
                    for (n in 1..4) {
                        ChoiceChip(
                            label = "${n}节",
                            active = spanPeriods == n,
                            uiScale = uiScale,
                            modifier = Modifier.weight(1f),
                        ) { spanPeriods = n }
                    }
                }
            } else {
                FieldLabel("特定时间段（00:00–24:00）", uiScale)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(s(11.dp)))
                        .background(colors.surface.colorBackground)
                        .border(1.dp, colors.surface.colorOutline.copy(alpha = 0.55f), RoundedCornerShape(s(11.dp)))
                        .padding(horizontal = s(8.dp), vertical = s(6.dp)),
                    horizontalArrangement = Arrangement.spacedBy(s(8.dp)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TimePillButton(
                        label = ScheduleTimeHelper.formatMinutesHhMm(startMinute),
                        uiScale = uiScale,
                        modifier = Modifier.weight(1f),
                    ) {
                        TimePickerDialog(
                            context,
                            { _, h, m ->
                                val nextStart = (h * 60 + m).coerceIn(0, 24 * 60 - 15)
                                startMinute = nextStart
                                if (endMinute <= nextStart) {
                                    endMinute = (nextStart + 60).coerceAtMost(24 * 60)
                                }
                            },
                            startMinute / 60,
                            startMinute % 60,
                            true,
                        ).show()
                    }
                    Text(
                        text = "至",
                        color = colors.surface.colorTextSecondary,
                        fontSize = (9f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                    TimePillButton(
                        label = ScheduleTimeHelper.formatMinutesHhMm(endMinute),
                        uiScale = uiScale,
                        modifier = Modifier.weight(1f),
                    ) {
                        val initMin = endMinute.coerceAtMost(23 * 60 + 59)
                        TimePickerDialog(
                            context,
                            { _, h, m ->
                                val picked = h * 60 + m
                                endMinute = picked.coerceIn(startMinute + 15, 24 * 60)
                            },
                            initMin / 60,
                            initMin % 60,
                            true,
                        ).show()
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(s(5.dp)),
                ) {
                    val presets = listOf(
                        Triple("早 06:30–07:45", 6 * 60 + 30, 7 * 60 + 45),
                        Triple("08:30–11:30", 8 * 60 + 30, 11 * 60 + 30),
                        Triple("晚 21:30–23:00", 21 * 60 + 30, 23 * 60),
                    )
                    presets.forEach { (label, ps, pe) ->
                        ChoiceChip(
                            label = label,
                            active = startMinute == ps && endMinute == pe,
                            uiScale = uiScale,
                        ) {
                            startMinute = ps
                            endMinute = pe
                        }
                    }
                }
            }

            // 5 周次（仿照课程周次编辑：CourseCalendar 多选 + 每周开关）
            FieldLabel("周次", uiScale)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(s(6.dp)),
            ) {
                val weekChipLabel = when {
                    selectedWeeks.isEmpty() -> "选择周次"
                    selectedWeeks.size == 1 -> "第${selectedWeeks.first()}周"
                    else -> "已选 ${selectedWeeks.size} 周"
                }
                ChoiceChip(
                    label = weekChipLabel,
                    active = !allWeeks,
                    uiScale = uiScale,
                    modifier = Modifier.weight(1f),
                ) {
                    allWeeks = false
                    showWeekPicker = true
                }
                ChoiceChip(
                    label = "每周",
                    active = allWeeks,
                    uiScale = uiScale,
                    modifier = Modifier.weight(1f),
                ) {
                    allWeeks = !allWeeks
                }
            }

            // 6 颜色
            FieldLabel("颜色", uiScale)
            Row(horizontalArrangement = Arrangement.spacedBy(s(6.dp))) {
                com.nongyu.appplus.timetable.logic.SchedulePalette.all().forEachIndexed { idx, c ->
                    Box(
                        modifier = Modifier
                            .size(s(20.dp))
                            .clip(RoundedCornerShape(s(10.dp)))
                            .background(Color(c.toInt()))
                            .then(
                                if (colorIndex == idx) {
                                    Modifier.border(s(2.dp), colors.brand.colorBrand, RoundedCornerShape(s(10.dp)))
                                } else Modifier,
                            )
                            .clickable { colorIndex = idx },
                    )
                }
            }
            Spacer(Modifier.height(s(8.dp)))
            }
        }

        // ---- 保存/取消：固定在滚动区之外，避免被裁 ----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { footerPx = it.height },
        ) {
            Spacer(Modifier.height(s(8.dp)))
            Row(horizontalArrangement = Arrangement.spacedBy(s(8.dp))) {
                FormButton("取消", uiScale, Modifier.weight(1f), onCancel)
                FormButton(
                    "保存",
                    uiScale,
                    Modifier.weight(1f),
                    {
                        val now = LocalDateTime.now().toString()
                        val timeSpec = if (useExactTime) {
                            ScheduleTimeSpec.ExactMinutes(startMinute, endMinute)
                        } else {
                            val end = (startPeriod + spanPeriods - 1).coerceAtMost(PERIOD_COUNT)
                            ScheduleTimeSpec.PeriodRange(startPeriod, end)
                        }
                        val sortedWeeks = selectedWeeks.sorted()
                        val built = ScheduleTimeHelper.buildEntry(
                            id = "sched-${System.currentTimeMillis()}",
                            title = title,
                            content = content,
                            location = location,
                            day = day,
                            week = sortedWeeks.firstOrNull() ?: draft.week,
                            colorIndex = colorIndex,
                            timeSpec = timeSpec,
                            nowIso = now,
                        )
                        onSave(
                            if (allWeeks || sortedWeeks.isEmpty()) built.copy(weeksList = emptyList())
                            else built.copy(weeksList = sortedWeeks),
                        )
                    },
                    primary = true,
                )
            }
            Spacer(Modifier.height(s(6.dp)))
        }

        if (showWeekPicker) {
            ScheduleWeekPickerDialog(
                day = day,
                initialWeeks = selectedWeeks,
                uiScale = uiScale,
                onConfirm = { pickedWeeks ->
                    if (pickedWeeks.isNotEmpty()) {
                        selectedWeeks = pickedWeeks
                        allWeeks = false
                    } else {
                        allWeeks = true
                    }
                    showWeekPicker = false
                },
                onDismiss = { showWeekPicker = false },
            )
        }
    }
}

@Composable
private fun FieldLabel(text: String, uiScale: Float) {
    val colors = NongyuTheme.colors
    Text(
        text = text,
        color = colors.surface.colorTextSecondary.copy(alpha = 0.85f),
        fontSize = (8f * uiScale).sp,
        lineHeight = (10f * uiScale).sp,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
private fun InputBox(uiScale: Float, content: @Composable () -> Unit) {
    val colors = NongyuTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape((8f * uiScale).dp))
            .background(colors.surface.colorBackground)
            .padding(horizontal = (8f * uiScale).dp, vertical = (5f * uiScale).dp),
    ) {
        content()
    }
}

@Composable
private fun SegmentTab(
    label: String,
    active: Boolean,
    uiScale: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = NongyuTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape((8.5f * uiScale).dp))
            .background(if (active) Color.White else Color.Transparent)
            .then(
                if (active) Modifier.border(1.dp, colors.surface.colorOutline.copy(alpha = 0.45f), RoundedCornerShape((8.5f * uiScale).dp))
                else Modifier,
            )
            .clickable(onClick = onClick)
            .padding(vertical = (7f * uiScale).dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (active) colors.brand.colorBrand else colors.surface.colorTextSecondary,
            fontSize = (9f * uiScale).sp,
            lineHeight = (12f * uiScale).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun TimePillButton(
    label: String,
    uiScale: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = NongyuTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape((8.dp * uiScale)))
            .background(Color.White)
            .border(1.dp, colors.surface.colorOutline.copy(alpha = 0.65f), RoundedCornerShape((8f * uiScale).dp))
            .clickable(onClick = onClick)
            .padding(vertical = (7.5f * uiScale).dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = colors.surface.colorText,
            fontSize = (10f * uiScale).sp,
            lineHeight = (13f * uiScale).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ChoiceChip(
    label: String,
    active: Boolean,
    uiScale: Float,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 9.dp,
    onClick: () -> Unit,
) {
    val colors = NongyuTheme.colors
    val shape = RoundedCornerShape((8f * uiScale).dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (active) colors.brand.colorBrand.copy(alpha = 0.13f) else colors.surface.colorBackground)
            .border(
                width = 1.dp,
                color = if (active) colors.brand.colorBrand.copy(alpha = 0.65f) else colors.surface.colorOutline.copy(alpha = 0.45f),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = (horizontalPadding.value * uiScale).dp, vertical = (6.5f * uiScale).dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (active) colors.brand.colorBrand else colors.surface.colorTextSecondary,
            fontSize = (8.5f * uiScale).sp,
            lineHeight = (11f * uiScale).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun FormButton(
    label: String,
    uiScale: Float,
    modifier: Modifier,
    onClick: () -> Unit,
    primary: Boolean = false,
) {
    val colors = NongyuTheme.colors
    val shape = RoundedCornerShape((10f * uiScale).dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (primary) colors.brand.colorBrand else colors.surface.colorBackground)
            .then(
                if (!primary) Modifier.border(1.dp, colors.surface.colorOutline.copy(alpha = 0.5f), shape)
                else Modifier,
            )
            .clickable(onClick = onClick)
            .padding(vertical = (10f * uiScale).dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (primary) colors.brand.colorOnBrand else colors.surface.colorTextSecondary,
            fontSize = (10f * uiScale).sp,
            lineHeight = (13f * uiScale).sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * 新建日程多选周次弹窗：复用与课程周次编辑相同的 `CourseCalendar(multiSelect = true)`。
 */
@Composable
private fun ScheduleWeekPickerDialog(
    day: Int,
    initialWeeks: Set<Int>,
    uiScale: Float,
    onConfirm: (Set<Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = NongyuTheme.colors
    fun s(dp: Dp): Dp = (dp.value * uiScale).dp
    val termStart = remember { TermStartHolder.current }
    var weeks by remember { mutableStateOf(initialWeeks) }
    val selectedDays = remember(weeks, day, termStart) {
        weeks.map { w ->
            termStart.plusWeeks((w - 1).toLong()).plusDays(day.toLong())
        }.toSet()
    }
    val initialMonth = remember(initialWeeks, day, termStart) {
        val firstW = (initialWeeks.minOrNull() ?: 1).coerceIn(1, TOTAL_WEEKS)
        YearMonth.from(termStart.plusWeeks((firstW - 1).toLong()).plusDays(day.toLong()))
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(s(20.dp)))
                .background(colors.surface.colorCard)
                .padding(s(16.dp)),
        ) {
            Text(
                text = "选择周次",
                color = colors.surface.colorText,
                fontSize = (13f * uiScale).sp,
                lineHeight = (16f * uiScale).sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(s(2.dp)))
            val summary = if (weeks.isEmpty()) {
                "未选具体周次（将设为每周）"
            } else {
                "${WEEKDAY_LABELS.getOrNull(day) ?: ""} · 第${weeks.sorted().joinToString("、")}周"
            }
            Text(
                text = summary,
                color = colors.brand.colorBrand,
                fontSize = (9f * uiScale).sp,
                lineHeight = (12f * uiScale).sp,
            )
            Spacer(Modifier.height(s(6.dp)))
            CourseCalendar(
                selectedDays = selectedDays,
                onSelectionChange = { nextDays ->
                    val toggled = (nextDays - selectedDays).firstOrNull()
                        ?: (selectedDays - nextDays).firstOrNull()
                    if (toggled != null) {
                        val w = weekOfTerm(toggled, maxWeek = TOTAL_WEEKS).coerceIn(1, TOTAL_WEEKS)
                        weeks = if (w in weeks) weeks - w else weeks + w
                    }
                },
                uiScale = uiScale,
                multiSelect = true,
                initialMonth = initialMonth,
            )
            Spacer(Modifier.height(s(12.dp)))
            Row(horizontalArrangement = Arrangement.spacedBy(s(8.dp))) {
                FormButton("取消", uiScale, Modifier.weight(1f), onDismiss)
                FormButton(
                    "确定",
                    uiScale,
                    Modifier.weight(1f),
                    { onConfirm(weeks) },
                    primary = true,
                )
            }
        }
    }
}
