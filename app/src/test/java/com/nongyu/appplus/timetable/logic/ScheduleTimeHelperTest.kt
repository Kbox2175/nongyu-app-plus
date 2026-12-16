package com.nongyu.appplus.timetable.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScheduleTimeHelperTest {

    @Test
    fun `buildEntry 支持按节次与特定时间段双模式`() {
        val periodEntry = ScheduleTimeHelper.buildEntry(
            id = "p1",
            title = "自习",
            content = "",
            location = "图书馆",
            day = 2,
            week = 15,
            colorIndex = 1,
            timeSpec = ScheduleTimeSpec.PeriodRange(3, 4),
            nowIso = "2026-12-16T00:00:00Z",
        )
        assertEquals(3, periodEntry.startPeriod)
        assertEquals(4, periodEntry.endPeriod)
        assertNull(periodEntry.startMinute)
        assertNull(periodEntry.endMinute)

        val exactEntry = ScheduleTimeHelper.buildEntry(
            id = "e1",
            title = "模拟测试",
            content = "",
            location = "A305",
            day = 3,
            week = 15,
            colorIndex = 0,
            timeSpec = ScheduleTimeSpec.ExactMinutes(8 * 60 + 30, 11 * 60 + 30),
            nowIso = "2026-12-16T00:00:00Z",
        )
        assertEquals(8 * 60 + 30, exactEntry.startMinute)
        assertEquals(11 * 60 + 30, exactEntry.endMinute)
        assertEquals(1, exactEntry.startPeriod)
        assertEquals(4, exactEntry.endPeriod)
    }

    @Test
    fun `formatMinutesHhMm 边界格式化正确`() {
        assertEquals("00:00", ScheduleTimeHelper.formatMinutesHhMm(0))
        assertEquals("08:30", ScheduleTimeHelper.formatMinutesHhMm(8 * 60 + 30))
        assertEquals("24:00", ScheduleTimeHelper.formatMinutesHhMm(24 * 60))
    }
}
