package com.nongyu.appplus.timetable.logic

import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.model.ScheduleEntry
import com.nongyu.appplus.timetable.model.WeekRange
import org.junit.Assert.assertEquals
import org.junit.Test

class TimetableOverlapLayoutTest {

    private fun course(id: String, startPeriod: Int, endPeriod: Int) = CourseEntry(
        id = id,
        name = "课程$id",
        teacher = "教师",
        room = "A101",
        day = 0,
        startPeriod = startPeriod,
        endPeriod = endPeriod,
        weeks = WeekRange(1, 16),
    )

    private fun schedule(
        id: String,
        startPeriod: Int = 1,
        endPeriod: Int = 2,
        startMinute: Int? = null,
        endMinute: Int? = null,
    ) = ScheduleEntry(
        id = id,
        title = "日程$id",
        content = "",
        location = "",
        day = 0,
        startPeriod = startPeriod,
        endPeriod = endPeriod,
        createdAt = "2026-12-16T00:00:00Z",
        updatedAt = "2026-12-16T00:00:00Z",
        startMinute = startMinute,
        endMinute = endMinute,
    )

    @Test
    fun `无重叠时各自独占整列宽度`() {
        val c1 = course("c1", 1, 2) // 08:10-09:50
        val s1 = schedule("s1", startMinute = 10 * 60, endMinute = 11 * 60) // 10:00-11:00
        val lanes = TimetableOverlapLayout.assignLanes(listOf(c1), listOf(s1))

        assertEquals(
            TimetableOverlapLayout.LanePlacement(0, 1),
            lanes[TimetableOverlapLayout.Kind.COURSE to "c1"],
        )
        assertEquals(
            TimetableOverlapLayout.LanePlacement(0, 1),
            lanes[TimetableOverlapLayout.Kind.SCHEDULE to "s1"],
        )
    }

    @Test
    fun `08_30到11_30日程与1_2节课程重叠时课程居左日程向右偏移`() {
        val c1 = course("c1", 1, 2) // 08:10-09:50
        val s1 = schedule("s1", startMinute = 8 * 60 + 30, endMinute = 11 * 60 + 30) // 08:30-11:30
        val lanes = TimetableOverlapLayout.assignLanes(listOf(c1), listOf(s1))

        assertEquals(
            TimetableOverlapLayout.LanePlacement(0, 2),
            lanes[TimetableOverlapLayout.Kind.COURSE to "c1"],
        )
        assertEquals(
            TimetableOverlapLayout.LanePlacement(1, 2),
            lanes[TimetableOverlapLayout.Kind.SCHEDULE to "s1"],
        )
    }

    @Test
    fun `同一簇内不重叠的两项可复用同一泳道`() {
        val c1 = course("c1", 1, 2) // 08:10-09:50
        val c2 = course("c2", 3, 4) // 10:10-11:50
        val s1 = schedule("s1", startMinute = 8 * 60 + 30, endMinute = 11 * 60 + 30) // 08:30-11:30
        val lanes = TimetableOverlapLayout.assignLanes(listOf(c1, c2), listOf(s1))

        assertEquals(0, lanes[TimetableOverlapLayout.Kind.COURSE to "c1"]?.laneIndex)
        assertEquals(1, lanes[TimetableOverlapLayout.Kind.SCHEDULE to "s1"]?.laneIndex)
        assertEquals(0, lanes[TimetableOverlapLayout.Kind.COURSE to "c2"]?.laneIndex)
        assertEquals(2, lanes[TimetableOverlapLayout.Kind.SCHEDULE to "s1"]?.laneCount)
    }
}
