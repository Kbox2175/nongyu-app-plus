package com.nongyu.appplus.secondclass.logic

import com.nongyu.appplus.secondclass.data.WatchedSecondClassActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class SecondClassActivityReminderLogicTest {

    private val zone = ZoneOffset.ofHours(8)

    private fun millis(text: String): Long =
        requireNotNull(SecondClassScheduleLogic.parseDateTime(text))
            .toInstant(zone).toEpochMilli()

    @Test
    fun `只对关注的未来活动按提前量排程，并跳过过去或缺失时间`() {
        val watched = listOf(
            WatchedSecondClassActivity(
                actId = "a1",
                title = "活动A",
                signupStartTime = "2026-12-18 12:00",
                signupEndTime = "2026-12-19 12:00",
                fromSchedule = true,
            ),
            WatchedSecondClassActivity(
                actId = "a2",
                title = "已过期",
                signupStartTime = "2026-12-18 09:00",
                signupEndTime = "2026-12-18 09:30",
            ),
            WatchedSecondClassActivity(
                actId = "a3",
                title = "无时间",
            ),
        )
        val reminders = SecondClassActivityReminderLogic.plan(
            activities = watched,
            startReminderEnabled = true,
            startLeadMinutes = 15,
            endReminderEnabled = true,
            endLeadMinutes = 60,
            nowMillis = millis("2026-12-18 10:00"),
            zoneId = zone,
        )
        assertEquals(2, reminders.size)
        assertEquals(SecondClassActivityReminderLogic.Kind.SIGNUP_START, reminders[0].kind)
        assertEquals(millis("2026-12-18 11:45"), reminders[0].triggerAtMillis)
        assertEquals("a1", reminders[0].actId)
        assertEquals(SecondClassActivityReminderLogic.Kind.SIGNUP_END, reminders[1].kind)
        assertEquals(millis("2026-12-19 11:00"), reminders[1].triggerAtMillis)
    }

    @Test
    fun `关闭报名开始或截止开关时不排对应提醒`() {
        val watched = listOf(
            WatchedSecondClassActivity(
                actId = "a1",
                signupStartTime = "2026-12-18 12:00",
                signupEndTime = "2026-12-19 12:00",
            ),
        )
        val onlyStart = SecondClassActivityReminderLogic.plan(
            activities = watched,
            startReminderEnabled = true,
            startLeadMinutes = 10,
            endReminderEnabled = false,
            endLeadMinutes = 60,
            nowMillis = millis("2026-12-18 10:00"),
            zoneId = zone,
        )
        assertEquals(listOf(SecondClassActivityReminderLogic.Kind.SIGNUP_START), onlyStart.map { it.kind })

        val disabled = SecondClassActivityReminderLogic.plan(
            activities = watched,
            startReminderEnabled = false,
            startLeadMinutes = 10,
            endReminderEnabled = false,
            endLeadMinutes = 60,
            nowMillis = millis("2026-12-18 10:00"),
            zoneId = zone,
        )
        assertTrue(disabled.isEmpty())
    }
}
