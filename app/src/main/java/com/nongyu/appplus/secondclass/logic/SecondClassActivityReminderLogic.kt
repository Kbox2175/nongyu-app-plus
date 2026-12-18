package com.nongyu.appplus.secondclass.logic

import com.nongyu.appplus.secondclass.data.WatchedSecondClassActivity
import java.time.ZoneId

/**
 * 二课报名提醒的纯逻辑排程：把被关注活动的「报名开始 / 报名截止」时间
 * 按设置里的提前量换算成触发时间。
 *
 * 纯 JVM 可测；不触碰 AlarmManager / Android。
 */
object SecondClassActivityReminderLogic {

    enum class Kind(val label: String) {
        SIGNUP_START("报名开始"),
        SIGNUP_END("报名截止"),
    }

    data class Reminder(
        val actId: String,
        val title: String,
        val kind: Kind,
        val triggerAtMillis: Long,
        val eventAtMillis: Long,
        /** 报名时间原文（给通知文案展示）。 */
        val eventTimeText: String,
    )

    fun plan(
        activities: List<WatchedSecondClassActivity>,
        startReminderEnabled: Boolean,
        startLeadMinutes: Int,
        endReminderEnabled: Boolean,
        endLeadMinutes: Int,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<Reminder> {
        if (!startReminderEnabled && !endReminderEnabled) return emptyList()
        val result = mutableListOf<Reminder>()
        for (item in activities) {
            if (item.actId.isBlank()) continue
            val title = item.title.ifBlank { "二课活动" }
            if (startReminderEnabled) {
                val start = SecondClassScheduleLogic.parseDateTime(item.signupStartTime)
                if (start != null) {
                    val eventMs = start.atZone(zoneId).toInstant().toEpochMilli()
                    val triggerMs = eventMs - startLeadMinutes.coerceAtLeast(0) * 60_000L
                    if (triggerMs > nowMillis) {
                        result += Reminder(
                            actId = item.actId,
                            title = title,
                            kind = Kind.SIGNUP_START,
                            triggerAtMillis = triggerMs,
                            eventAtMillis = eventMs,
                            eventTimeText = item.signupStartTime.orEmpty(),
                        )
                    }
                }
            }
            if (endReminderEnabled) {
                val end = SecondClassScheduleLogic.parseDateTime(item.signupEndTime)
                if (end != null) {
                    val eventMs = end.atZone(zoneId).toInstant().toEpochMilli()
                    val triggerMs = eventMs - endLeadMinutes.coerceAtLeast(0) * 60_000L
                    if (triggerMs > nowMillis) {
                        result += Reminder(
                            actId = item.actId,
                            title = title,
                            kind = Kind.SIGNUP_END,
                            triggerAtMillis = triggerMs,
                            eventAtMillis = eventMs,
                            eventTimeText = item.signupEndTime.orEmpty(),
                        )
                    }
                }
            }
        }
        return result.sortedBy { it.triggerAtMillis }
    }
}
