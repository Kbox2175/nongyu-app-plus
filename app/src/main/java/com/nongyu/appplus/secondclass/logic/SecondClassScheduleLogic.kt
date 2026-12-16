package com.nongyu.appplus.secondclass.logic

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * 二课活动「报名时间添加到课表日程」的纯逻辑（无 Android / Compose 依赖，可纯 JVM 单测）。
 *
 * ## 报名时间格式
 * 上游 `actDetail.signupStartTime` 实测形如 `2026-12-05 08:00`，
 * 历史 feed 夹具里也有带秒和 `.0` 的 `2018-04-17 08:00:00.0`，三种都按同一家族解析。
 */
object SecondClassScheduleLogic {

    /** 「报名时间临近」窗口：开始前 0..20 分钟内（含边界）。 */
    const val NEARBY_WINDOW_MINUTES = 20

    private val FORMATTERS: List<DateTimeFormatter> = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.S"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
    )

    /** 解析报名/活动时间文本；无法解析返回 null（不猜、不兜底）。 */
    fun parseDateTime(raw: String?): LocalDateTime? {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        for (fmt in FORMATTERS) {
            runCatching { return LocalDateTime.parse(text, fmt) }
        }
        return null
    }

    /**
     * 报名时间是否临近：[now, now + windowMinutes] 内开始。
     *
     * 已开始（当前正在报名中）或已结束都返回 false —— 只有「马上要开始」才提示。
     */
    fun isSignupNearby(
        signupStartTime: String?,
        now: LocalDateTime,
        windowMinutes: Int = NEARBY_WINDOW_MINUTES,
    ): Boolean {
        val start = parseDateTime(signupStartTime) ?: return false
        val minutes = ChronoUnit.MINUTES.between(now, start)
        return minutes in 0..windowMinutes.toLong()
    }

    /**
     * 报名开始日期属于学期第几周（不钳制，允许超出 `TOTAL_WEEKS`）。
     *
     * 不钳制是有意的：钳到 16 周会把「下学期才报名」的日程错放到第 16 周；
     * 课表网格只画 1..16 周，超出的日程不在网格显示，但提醒仍按真实日期触发。
     */
    fun termWeekOf(date: LocalDate, termStart: LocalDate): Int {
        val termMonday = termStart.minusDays((termStart.dayOfWeek.value - 1).toLong())
        val days = ChronoUnit.DAYS.between(termMonday, date)
        return Math.floorDiv(days, 7L).toInt() + 1
    }

    /** 默认结束时间（分钟）：同一天有报名结束时间且晚于开始则用它，否则开始 +60 分钟。 */
    fun defaultEndMinute(
        startMinute: Int,
        signupEndTime: String?,
        startDate: LocalDate,
    ): Int {
        val end = parseDateTime(signupEndTime)
        if (end != null && end.toLocalDate() == startDate) {
            val endMinute = end.hour * 60 + end.minute
            if (endMinute > startMinute) return endMinute.coerceAtMost(24 * 60)
        }
        return (startMinute + 60).coerceIn(startMinute + 15, 24 * 60)
    }

    /** 日程条目 id：按活动 + 报名日期稳定生成，重复添加走 upsert 更新而不是新增。 */
    fun scheduleEntryId(actId: String, signupStart: LocalDateTime): String =
        "secondclass_${actId}_${signupStart.toLocalDate()}_${signupStart.hour}${signupStart.minute}"

    /** 报名截止日程 id：与报名开始日程分开，避免同一活动的两个日程互相覆盖。 */
    fun signupEndScheduleEntryId(actId: String, signupEnd: LocalDateTime): String =
        "secondclass_${actId}_end_${signupEnd.toLocalDate()}_${signupEnd.hour}${signupEnd.minute}"
}
