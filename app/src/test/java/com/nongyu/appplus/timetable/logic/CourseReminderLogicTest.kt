package com.nongyu.appplus.timetable.logic

import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.model.WeekRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class CourseReminderLogicTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val termStart = LocalDate.of(2026, 9, 7) // 周一，第 1 周

    private fun sampleCourses(): List<CourseEntry> = listOf(
        CourseEntry(
            id = "c1",
            name = "高等数学",
            teacher = "张老师",
            room = "一教101",
            day = 0, // 周一
            startPeriod = 1, // 08:10
            endPeriod = 2,
            weeks = WeekRange(1, 2),
            weeksList = listOf(1, 2),
        ),
        CourseEntry(
            id = "c2",
            name = "大学英语",
            teacher = "李老师",
            room = "二教202",
            day = 0, // 周一
            startPeriod = 3, // 10:10
            endPeriod = 4,
            weeks = WeekRange(1, 2),
            weeksList = listOf(1, 2),
        ),
        CourseEntry(
            id = "c3",
            name = "体育",
            teacher = "王老师",
            room = "操场",
            day = 1, // 周二
            startPeriod = 1, // 08:10
            endPeriod = 2,
            weeks = WeekRange(2, 2),
            weeksList = listOf(2), // 仅第 2 周
        ),
    )

    @Test
    fun `disabled reminder returns empty list`() {
        val now = LocalDate.of(2026, 9, 7).atTime(7, 0).atZone(zone).toInstant().toEpochMilli()
        val result = CourseReminderLogic.findUpcomingReminders(
            courses = sampleCourses(),
            termStart = termStart,
            nowMillis = now,
            zoneId = zone,
            enabled = false,
            leadMinutes = 15,
            mutedCourseNames = emptySet(),
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun `leadMinutes and mutedCourseNames filter reminders accurately`() {
        // 第 1 周周一 08:00：08:10 的高等数学提前 15 分钟是 07:55，已过；10:10 的大学英语提前 15 分钟是 09:55，应保留
        val now = LocalDate.of(2026, 9, 7).atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
        val result = CourseReminderLogic.findUpcomingReminders(
            courses = sampleCourses(),
            termStart = termStart,
            nowMillis = now,
            zoneId = zone,
            enabled = true,
            leadMinutes = 15,
            mutedCourseNames = setOf("高等数学"),
            horizonDays = 10,
        )
        assertTrue(result.none { it.courseName == "高等数学" })
        val first = result.first()
        assertEquals("大学英语", first.courseName)
        val expectedTrigger = LocalDate.of(2026, 9, 7).atTime(LocalTime.of(9, 55)).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedTrigger, first.triggerAtMillis)
        assertTrue(result.any { it.courseName == "体育" })
    }

    @Test
    fun `schedule reminders only include entries with reminderEnabled`() {
        val now = LocalDate.of(2026, 9, 7).atTime(7, 0).atZone(zone).toInstant().toEpochMilli()
        val enabled = com.nongyu.appplus.timetable.model.ScheduleEntry(
            id = "s1",
            title = "二课报名",
            content = "",
            location = "线上",
            day = 0,
            startPeriod = 1,
            endPeriod = 1,
            weeksList = listOf(1),
            createdAt = "2026-09-01T00:00:00",
            updatedAt = "2026-09-01T00:00:00",
            startMinute = 9 * 60,
            endMinute = 10 * 60,
            reminderEnabled = true,
        )
        val disabled = enabled.copy(id = "s2", title = "不提醒", reminderEnabled = false)
        val result = CourseReminderLogic.findUpcomingScheduleReminders(
            schedules = listOf(enabled, disabled),
            termStart = termStart,
            nowMillis = now,
            zoneId = zone,
            enabled = true,
            leadMinutes = 15,
            mutedNames = emptySet(),
            horizonDays = 2,
        )
        assertEquals(1, result.size)
        assertTrue(result[0].isSchedule)
        assertEquals("二课报名", result[0].courseName)
        assertEquals("09:00", result[0].startTimeText)
        // 08:45 触发
        val expected = LocalDate.of(2026, 9, 7).atTime(LocalTime.of(8, 45)).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expected, result[0].triggerAtMillis)
    }
}
