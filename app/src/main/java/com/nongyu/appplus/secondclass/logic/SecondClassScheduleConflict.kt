package com.nongyu.appplus.secondclass.logic

import com.nongyu.appplus.timetable.logic.COURSE_TIMES
import com.nongyu.appplus.timetable.logic.TimetableGeometry
import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.model.ScheduleEntry

/**
 * 二课活动日程与已有课程 / 自定义日程的时间冲突检测（纯逻辑，可纯 JVM 单测）。
 *
 * 只比较与目标同一天、同一周次且时间区间真实重叠的条目；结束=开始不视为冲突。
 */
object SecondClassScheduleConflict {

    data class Conflict(
        val title: String,
        val isCourse: Boolean,
    )

    fun findConflict(
        target: ScheduleEntry,
        targetWeek: Int,
        existingSchedules: List<ScheduleEntry>,
        courses: List<CourseEntry>,
    ): Conflict? {
        val targetRange = minutesRange(target) ?: return null
        for (existing in existingSchedules) {
            if (existing.id == target.id) continue
            if (existing.day != target.day) continue
            if (!existing.occursIn(targetWeek)) continue
            val range = minutesRange(existing) ?: continue
            if (overlaps(targetRange, range)) {
                return Conflict(existing.title.ifBlank { "已有日程" }, isCourse = false)
            }
        }
        for (course in courses) {
            if (course.day != target.day) continue
            if (!course.occursIn(targetWeek)) continue
            val start = periodStartMinutes(course.startPeriod) ?: continue
            val end = periodEndMinutes(course.endPeriod) ?: continue
            if (overlaps(targetRange, start..end)) {
                return Conflict(course.name.ifBlank { "已有课程" }, isCourse = true)
            }
        }
        return null
    }

    private fun minutesRange(entry: ScheduleEntry): IntRange? {
        if (entry.startMinute != null && entry.endMinute != null) {
            return entry.startMinute until entry.endMinute
        }
        val start = periodStartMinutes(entry.startPeriod) ?: return null
        val end = periodEndMinutes(entry.endPeriod) ?: return null
        return start until end
    }

    private fun periodStartMinutes(period: Int): Int? =
        COURSE_TIMES.getOrNull(period - 1)
            ?.let { TimetableGeometry.hourMinuteToMinutes(it.start) }

    private fun periodEndMinutes(period: Int): Int? =
        COURSE_TIMES.getOrNull(period - 1)
            ?.let { TimetableGeometry.hourMinuteToMinutes(it.end) }

    private fun overlaps(a: IntRange, b: IntRange): Boolean =
        a.first < b.last && b.first < a.last
}
