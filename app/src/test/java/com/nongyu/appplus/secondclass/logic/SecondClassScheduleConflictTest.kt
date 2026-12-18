package com.nongyu.appplus.secondclass.logic

import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.model.ScheduleEntry
import com.nongyu.appplus.timetable.model.WeekRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SecondClassScheduleConflictTest {

    private fun schedule(
        id: String,
        title: String,
        day: Int = 0,
        startMinute: Int = 10 * 60,
        endMinute: Int = 11 * 60,
        weeks: List<Int> = listOf(1),
    ) = ScheduleEntry(
        id = id,
        title = title,
        content = "",
        location = "",
        day = day,
        startPeriod = 1,
        endPeriod = 2,
        weeksList = weeks,
        createdAt = "2026-12-18T00:00:00",
        updatedAt = "2026-12-18T00:00:00",
        startMinute = startMinute,
        endMinute = endMinute,
    )

    private fun course(
        id: String,
        name: String,
        day: Int = 0,
        startPeriod: Int = 3,
        endPeriod: Int = 4,
        weeks: WeekRange = WeekRange(1, 16),
    ) = CourseEntry(
        id = id,
        name = name,
        teacher = "",
        room = "",
        day = day,
        startPeriod = startPeriod,
        endPeriod = endPeriod,
        weeks = weeks,
    )

    @Test
    fun `与已有日程时间重叠时命中冲突，周次不同或同id不冲突`() {
        val target = schedule("new", "二课：活动报名")
        val overlap = schedule("old", "已有日程", startMinute = 10 * 60 + 30, endMinute = 11 * 60 + 30)
        val otherWeek = schedule("week2", "第二周日程", weeks = listOf(2))
        val sameId = schedule("new", "同一条", startMinute = 10 * 60 + 30, endMinute = 11 * 60 + 30)

        val conflict = SecondClassScheduleConflict.findConflict(
            target = target,
            targetWeek = 1,
            existingSchedules = listOf(sameId, otherWeek, overlap),
            courses = emptyList(),
        )
        assertNotNull(conflict)
        assertEquals("已有日程", conflict?.title)
        assertNull(
            SecondClassScheduleConflict.findConflict(
                target = target,
                targetWeek = 1,
                existingSchedules = listOf(sameId, otherWeek),
                courses = emptyList(),
            ),
        )
    }

    @Test
    fun `与同周课程时间重叠时命中课程冲突`() {
        val target = schedule("new", "二课：活动报名", startMinute = 10 * 60 + 30, endMinute = 11 * 60 + 30)
        val conflict = SecondClassScheduleConflict.findConflict(
            target = target,
            targetWeek = 1,
            existingSchedules = emptyList(),
            courses = listOf(course("c1", "高等数学", startPeriod = 3, endPeriod = 4)),
        )
        assertNotNull(conflict)
        assertEquals("高等数学", conflict?.title)
        assertEquals(true, conflict?.isCourse)

        // 第 2 周的课不冲突
        assertNull(
            SecondClassScheduleConflict.findConflict(
                target = target,
                targetWeek = 1,
                existingSchedules = emptyList(),
                courses = listOf(course("c2", "下学期课程", weeks = WeekRange(2, 16))),
            ),
        )
    }
}
