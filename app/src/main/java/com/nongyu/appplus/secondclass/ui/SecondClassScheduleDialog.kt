package com.nongyu.appplus.secondclass.ui

import android.app.TimePickerDialog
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.secondclass.logic.SecondClassScheduleLogic
import com.nongyu.appplus.settings.data.CourseReminderScheduler
import com.nongyu.appplus.settings.data.SettingsStore
import com.nongyu.appplus.timetable.data.TermStartHolder
import com.nongyu.appplus.timetable.logic.ScheduleTimeHelper
import com.nongyu.appplus.timetable.logic.ScheduleTimeSpec
import com.nongyu.appplus.timetable.logic.TimetableScheduleApiHolder
import com.nongyu.appplus.timetable.ui.JumpToDateDialog
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 「报名时间临近」提醒弹窗：报名开始时间距今 0~20 分钟内时，点详情页头部按钮先弹它。
 *
 * 两个选项：
 * - 有群号时：「复制群号并跳转 QQ」——复用底部按钮同一行为；
 * - 「继续」——关掉提示，继续进「添加到日程」弹窗。
 */
@Composable
fun SecondClassSignupNearbyDialog(
    signupStartTime: String,
    groupNo: String?,
    uiScale: Float,
    onContinue: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val colors = NongyuTheme.colors
    val startText = SecondClassScheduleLogic.parseDateTime(signupStartTime)
        ?.format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
        ?: signupStartTime

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface.colorCard)
                .padding(18.dp),
        ) {
            Text(
                text = "报名时间临近",
                color = colors.surface.colorText,
                fontSize = (16f * uiScale).sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "报名将于 $startText 开始，是否现在直接报名？",
                color = colors.surface.colorTextSecondary,
                fontSize = (12.5f * uiScale).sp,
                lineHeight = (18f * uiScale).sp,
            )
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!groupNo.isNullOrBlank()) {
                    DialogActionButton(
                        text = "复制群号并跳转 QQ",
                        uiScale = uiScale,
                        filled = true,
                        onClick = {
                            copyAndOpenQqGroup(context, groupNo)
                            onDismiss()
                        },
                    )
                }
                DialogActionButton(
                    text = "继续",
                    uiScale = uiScale,
                    filled = false,
                    onClick = onContinue,
                )
            }
        }
    }
}

/**
 * 「添加到课表日程」弹窗：设置日期、起止时间与是否开启提醒，写入课表并重排提醒。
 *
 * @param actId 二课活动 id（用于生成稳定日程 id，重复添加走 upsert 更新）。
 * @param title 活动标题，作为日程标题。
 * @param address 活动地点，作为日程地点。
 * @param signupStartTime / [signupEndTime] 报名时间，用于推出默认日期/结束时间，并写进日程内容。
 */
@Composable
fun SecondClassAddScheduleDialog(
    actId: String,
    title: String,
    address: String?,
    signupStartTime: String?,
    signupEndTime: String?,
    uiScale: Float,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    activityEndTime: String? = null,
) {
    val context = LocalContext.current
    val colors = NongyuTheme.colors
    val settings = remember { SettingsStore(context).read() }
    val leadMinutes = remember { settings.reminderLeadMinutes }

    val defaultStart = remember { SecondClassScheduleLogic.parseDateTime(signupStartTime) }
    val defaultEnd = remember { SecondClassScheduleLogic.parseDateTime(signupEndTime) }
    var date by remember {
        mutableStateOf(defaultStart?.toLocalDate() ?: LocalDate.now())
    }
    var startMinute by remember {
        mutableIntStateOf(
            defaultStart?.let { it.hour * 60 + it.minute }
                ?: (((LocalDateTime.now().hour + 1) * 60).coerceAtMost(23 * 60)),
        )
    }
    var endMinute by remember {
        mutableIntStateOf(
            if (settings.activityScheduleDurationMode == 1) {
                (startMinute + 60).coerceIn(startMinute + 15, 24 * 60)
            } else {
                SecondClassScheduleLogic.defaultEndMinute(
                    startMinute = startMinute,
                    signupEndTime = signupEndTime,
                    startDate = date,
                )
            },
        )
    }
    var reminderEnabled by remember { mutableStateOf(true) }
    var showDatePicker by remember { mutableStateOf(false) }
    var pendingConflict by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface.colorCard)
                .padding(18.dp),
        ) {
            Text(
                text = "添加到课表日程",
                color = colors.surface.colorText,
                fontSize = (16f * uiScale).sp,
                fontWeight = FontWeight.ExtraBold,
            )
            if (title.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = title,
                    color = colors.surface.colorTextSecondary,
                    fontSize = (12f * uiScale).sp,
                    lineHeight = (16f * uiScale).sp,
                )
            }
            Spacer(Modifier.height(14.dp))

            // 日期
            DialogFieldLabel("日期", uiScale)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface.colorBackground)
                    .border(1.dp, colors.surface.colorOutline.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .clickable { showDatePicker = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) +
                        " " + weekdayLabel(date),
                    color = colors.surface.colorText,
                    fontSize = (13f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "选择日期",
                    color = colors.brand.colorBrand,
                    fontSize = (11f * uiScale).sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(Modifier.height(12.dp))
            // 时间
            DialogFieldLabel("时间", uiScale)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DialogTimePill(
                    label = ScheduleTimeHelper.formatMinutesHhMm(startMinute),
                    uiScale = uiScale,
                    modifier = Modifier.weight(1f),
                ) {
                    TimePickerDialog(
                        context,
                        { _, h, m ->
                            val picked = (h * 60 + m).coerceIn(0, 24 * 60 - 15)
                            startMinute = picked
                            pendingConflict = null
                            if (endMinute <= picked) {
                                endMinute = (picked + 60).coerceAtMost(24 * 60)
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
                    fontSize = (11f * uiScale).sp,
                    fontWeight = FontWeight.SemiBold,
                )
                DialogTimePill(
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
                            pendingConflict = null
                        },
                        initMin / 60,
                        initMin % 60,
                        true,
                    ).show()
                }
            }

            Spacer(Modifier.height(14.dp))
            // 提醒开关
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "开启提醒",
                        color = colors.surface.colorText,
                        fontSize = (13f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "开始前 $leadMinutes 分钟提醒（提前量在课表设置里修改）",
                        color = colors.surface.colorTextSecondary,
                        fontSize = (10.5f * uiScale).sp,
                    )
                }
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { reminderEnabled = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = colors.brand.colorBrand,
                    ),
                )
            }

            Spacer(Modifier.height(16.dp))
            if (pendingConflict != null) {
                Text(
                    text = "与「${pendingConflict}」时间冲突，再次点击「保存」仍要添加",
                    color = Color(0xFFC6362B),
                    fontSize = (11f * uiScale).sp,
                    lineHeight = (15f * uiScale).sp,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DialogActionButton(
                    text = "取消",
                    uiScale = uiScale,
                    filled = false,
                    modifier = Modifier.weight(1f),
                    onClick = onDismiss,
                )
                DialogActionButton(
                    text = "保存",
                    uiScale = uiScale,
                    filled = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val api = TimetableScheduleApiHolder.api
                        if (api == null) {
                            showTextToast(context, "课表尚未就绪，请稍后再试", uiScale)
                            return@DialogActionButton
                        }
                        val week = SecondClassScheduleLogic.termWeekOf(date, TermStartHolder.current)
                        val now = LocalDateTime.now().toString()
                        val startAt = date.atTime(startMinute / 60, startMinute % 60)
                        val titleText = if (settings.activityScheduleTitlePrefix) {
                            "二课：${title.ifBlank { "活动报名" }}"
                        } else {
                            title.ifBlank { "二课活动报名" }
                        }
                        val contentText = buildString {
                            append("二课活动报名")
                            val range = listOfNotNull(signupStartTime, signupEndTime)
                                .filter { it.isNotBlank() }
                                .joinToString(" ~ ")
                            if (range.isNotBlank()) append("\n报名时间：$range")
                            if (settings.activityScheduleNoteActId) append("\n活动 ID：$actId")
                        }
                        val built = ScheduleTimeHelper.buildEntry(
                            id = SecondClassScheduleLogic.scheduleEntryId(actId, startAt),
                            title = titleText,
                            content = contentText,
                            location = address.orEmpty(),
                            day = date.dayOfWeek.value - 1,
                            week = week,
                            colorIndex = if (settings.activityScheduleColorByType) 1 else 0,
                            timeSpec = ScheduleTimeSpec.ExactMinutes(startMinute, endMinute),
                            nowIso = now,
                        ).copy(reminderEnabled = reminderEnabled)
                        val entries = mutableListOf(built)
                        // 同时写入报名截止日程（若报名截止时间可解析且晚于当前日期）。
                        if (settings.activityScheduleBothSignupTimes && defaultEnd != null) {
                            val endDate = defaultEnd.toLocalDate()
                            val endStart = defaultEnd.hour * 60 + defaultEnd.minute
                            val endWeek = SecondClassScheduleLogic.termWeekOf(endDate, TermStartHolder.current)
                            entries += ScheduleTimeHelper.buildEntry(
                                id = SecondClassScheduleLogic.signupEndScheduleEntryId(actId, defaultEnd),
                                title = "二课：${title.ifBlank { "活动" }} 报名截止",
                                content = buildString {
                                    append("二课活动报名截止")
                                    if (settings.activityScheduleNoteActId) append("\n活动 ID：$actId")
                                },
                                location = address.orEmpty(),
                                day = endDate.dayOfWeek.value - 1,
                                week = endWeek,
                                colorIndex = if (settings.activityScheduleColorByType) 2 else 0,
                                timeSpec = ScheduleTimeSpec.ExactMinutes(
                                    endStart,
                                    (endStart + 30).coerceAtMost(24 * 60),
                                ),
                                nowIso = now,
                            ).copy(reminderEnabled = reminderEnabled)
                        }
                        // 时间冲突提示：首次遇到冲突只提示，再次点保存才继续写入
                        if (settings.activityScheduleConflictWarn && pendingConflict == null) {
                            val existingSchedules =
                                com.nongyu.appplus.shell.state.CurrentSchedulesHolder.schedules
                            val courses = runCatching {
                                com.nongyu.appplus.timetable.data.LocalCourseReader.read(context)
                            }.getOrDefault(emptyList())
                            val conflict = entries.mapIndexedNotNull { idx, entry ->
                                val entryWeek = if (idx == 0) {
                                    week
                                } else {
                                    SecondClassScheduleLogic.termWeekOf(
                                        defaultEnd?.toLocalDate() ?: date,
                                        TermStartHolder.current,
                                    )
                                }
                                com.nongyu.appplus.secondclass.logic.SecondClassScheduleConflict.findConflict(
                                    target = entry,
                                    targetWeek = entryWeek,
                                    existingSchedules = existingSchedules + entries.take(idx),
                                    courses = courses,
                                )
                            }.firstOrNull()
                            if (conflict != null) {
                                pendingConflict = conflict.title
                                showTextToast(context, "时间冲突：${conflict.title}", uiScale)
                                return@DialogActionButton
                            }
                        }
                        api.upsertAll(entries)
                        // 关注这个活动（已加课表日程）→ 按设置排报名开始/截止提醒
                        com.nongyu.appplus.secondclass.data.SecondClassActivityReminderStore(context).upsert(
                            com.nongyu.appplus.secondclass.data.WatchedSecondClassActivity(
                                actId = actId,
                                title = title,
                                signupStartTime = signupStartTime,
                                signupEndTime = signupEndTime,
                                fromSchedule = true,
                            ),
                        )
                        // 记录二课活动日程关联，供「活动结束后自动清理日程」使用
                        com.nongyu.appplus.secondclass.data.SecondClassScheduleLinkStore(context).upsert(
                            actId = actId,
                            scheduleIds = entries.map { it.id },
                            cleanupAtTime = activityEndTime ?: signupEndTime,
                        )
                        // 日程有独立的 per-entry 提醒，写入后立即按最新日程重排提醒
                        CourseReminderScheduler.reschedule(context, SettingsStore(context).read())
                        com.nongyu.appplus.secondclass.data.SecondClassActivityReminderScheduler.reschedule(
                            context,
                            SettingsStore(context).read(),
                        )
                        showTextToast(context, "已添加到课表日程", uiScale)
                        onSaved()
                    },
                )
            }
        }
    }

    if (showDatePicker) {
        JumpToDateDialog(
            dayMode = true,
            currentDate = date,
            uiScale = uiScale,
            classDays = emptySet(),
            onPick = { picked -> date = picked; pendingConflict = null },
            onDismiss = { showDatePicker = false },
        )
    }
}

private fun weekdayLabel(date: LocalDate): String =
    listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[date.dayOfWeek.value - 1]

@Composable
private fun DialogFieldLabel(text: String, uiScale: Float) {
    val colors = NongyuTheme.colors
    Text(
        text = text,
        color = colors.surface.colorTextSecondary,
        fontSize = (11f * uiScale).sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(bottom = 4.dp),
    )
}

@Composable
private fun DialogTimePill(
    label: String,
    uiScale: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = NongyuTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface.colorBackground)
            .border(1.dp, colors.surface.colorOutline.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = colors.surface.colorText,
            fontSize = (13f * uiScale).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
private fun DialogActionButton(
    text: String,
    uiScale: Float,
    filled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = NongyuTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (filled) colors.brand.colorBrand else colors.surface.colorBackground)
            .border(
                1.dp,
                if (filled) colors.brand.colorBrand else colors.surface.colorOutline.copy(alpha = 0.55f),
                shape,
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (filled) colors.brand.colorOnBrand else colors.surface.colorText,
            fontSize = (13f * uiScale).sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}
