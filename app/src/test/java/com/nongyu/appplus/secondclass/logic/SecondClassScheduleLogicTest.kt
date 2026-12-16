package com.nongyu.appplus.secondclass.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class SecondClassScheduleLogicTest {

    private val termStart = LocalDate.of(2026, 9, 7) // 周一

    @Test
    fun `parseDateTime accepts three upstream shapes`() {
        assertEquals(LocalDateTime.of(2026, 12, 5, 8, 0), SecondClassScheduleLogic.parseDateTime("2026-12-05 08:00"))
        assertEquals(LocalDateTime.of(2018, 4, 17, 8, 0), SecondClassScheduleLogic.parseDateTime("2018-04-17 08:00:00.0"))
        assertEquals(null, SecondClassScheduleLogic.parseDateTime(""))
        assertEquals(null, SecondClassScheduleLogic.parseDateTime(null))
        assertEquals(null, SecondClassScheduleLogic.parseDateTime("不是时间"))
    }

    @Test
    fun `isSignupNearby only true within 0 to 20 minutes before start`() {
        val start = "2026-12-16 18:00"
        assertTrue(SecondClassScheduleLogic.isSignupNearby(start, LocalDateTime.of(2026, 12, 16, 17, 40)))
        assertTrue(SecondClassScheduleLogic.isSignupNearby(start, LocalDateTime.of(2026, 12, 16, 17, 59)))
        assertTrue(SecondClassScheduleLogic.isSignupNearby(start, LocalDateTime.of(2026, 12, 16, 18, 0)))
        assertFalse(SecondClassScheduleLogic.isSignupNearby(start, LocalDateTime.of(2026, 12, 16, 17, 39)))
        assertFalse(SecondClassScheduleLogic.isSignupNearby(start, LocalDateTime.of(2026, 12, 16, 18, 1)))
        assertFalse(SecondClassScheduleLogic.isSignupNearby(null, LocalDateTime.of(2026, 12, 16, 17, 50)))
    }

    @Test
    fun `termWeekOf does not clamp so next-term signup keeps real week`() {
        assertEquals(1, SecondClassScheduleLogic.termWeekOf(LocalDate.of(2026, 9, 7), termStart))
        assertEquals(2, SecondClassScheduleLogic.termWeekOf(LocalDate.of(2026, 9, 14), termStart))
        assertEquals(15, SecondClassScheduleLogic.termWeekOf(LocalDate.of(2026, 12, 16), termStart))
        // 下周（第17周）不钳到16
        assertEquals(17, SecondClassScheduleLogic.termWeekOf(LocalDate.of(2026, 12, 28), termStart))
    }

    @Test
    fun `defaultEndMinute uses same-day signup end else one hour`() {
        val date = LocalDate.of(2026, 12, 16)
        // 报名结束与开始同一天 23:59
        assertEquals(23 * 60 + 59, SecondClassScheduleLogic.defaultEndMinute(18 * 60, "2026-12-16 23:59", date))
        // 结束时间晚于开始但时间更早（跨天）→ 回落 +60
        assertEquals(19 * 60, SecondClassScheduleLogic.defaultEndMinute(18 * 60, "2026-12-17 08:00", date))
        // 无法解析 → +60
        assertEquals(19 * 60, SecondClassScheduleLogic.defaultEndMinute(18 * 60, null, date))
        // 23:30 开始 → 封顶 24:00
        assertEquals(24 * 60, SecondClassScheduleLogic.defaultEndMinute(23 * 60 + 30, null, date))
    }

    @Test
    fun `scheduleEntryId is stable per act and signup start`() {
        val a = SecondClassScheduleLogic.scheduleEntryId("100378622", LocalDateTime.of(2026, 12, 5, 8, 0))
        val b = SecondClassScheduleLogic.scheduleEntryId("100378622", LocalDateTime.of(2026, 12, 5, 8, 0))
        val c = SecondClassScheduleLogic.scheduleEntryId("100378622", LocalDateTime.of(2026, 12, 6, 8, 0))
        assertEquals(a, b)
        assertEquals(false, a == c)
    }
}
