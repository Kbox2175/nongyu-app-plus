package com.nongyu.appplus.secondclass.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.nongyu.appplus.secondclass.logic.SecondClassActivityReminderLogic
import com.nongyu.appplus.settings.data.SettingsStore
import com.nongyu.appplus.settings.model.SettingsSnapshot

/**
 * 二课报名开始/截止提醒的 AlarmManager 调度器。
 *
 * 只对 [SecondClassActivityReminderStore] 里被关注的活动（已收藏 / 已加课表日程）排程。
 * 与课程提醒一样：排程前先取消旧的一批，保证设置变更或关注变化后不会残留旧闹钟。
 */
object SecondClassActivityReminderScheduler {

    private const val PREFS_SCHEDULER = "nongyu_secondclass_reminder_codes"
    private const val KEY_CODES = "scheduled_codes"
    private const val REQUEST_CODE_BASE = 100_000

    fun reschedule(
        context: Context,
        snapshot: SettingsSnapshot = SettingsStore(context).read(),
    ): List<SecondClassActivityReminderLogic.Reminder> {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return emptyList()
        cancelPreviousAlarms(appCtx, alarmManager)

        val watched = SecondClassActivityReminderStore(appCtx).list()
        val planned = SecondClassActivityReminderLogic.plan(
            activities = watched,
            startReminderEnabled = snapshot.activitySignupStartReminder,
            startLeadMinutes = snapshot.activitySignupStartLeadMinutes,
            endReminderEnabled = snapshot.activitySignupEndReminder,
            endLeadMinutes = snapshot.activitySignupEndLeadMinutes,
            nowMillis = System.currentTimeMillis(),
        )
        if (planned.isEmpty()) return emptyList()

        val scheduledCodes = mutableSetOf<String>()
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        for (item in planned) {
            val code = requestCode(item.actId, item.kind)
            val pending = buildPendingIntent(appCtx, item, code)
            runCatching {
                if (canExact) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        item.triggerAtMillis,
                        pending,
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        item.triggerAtMillis,
                        pending,
                    )
                }
                scheduledCodes += code.toString()
            }
        }
        appCtx.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_CODES, scheduledCodes)
            .apply()
        return planned
    }

    fun cancelAll(context: Context) {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        cancelPreviousAlarms(appCtx, alarmManager)
    }

    private fun requestCode(actId: String, kind: SecondClassActivityReminderLogic.Kind): Int =
        REQUEST_CODE_BASE + Math.floorMod("${actId}:${kind.name}".hashCode(), 1_000_000)

    private fun cancelPreviousAlarms(context: Context, alarmManager: AlarmManager) {
        val prefs = context.getSharedPreferences(PREFS_SCHEDULER, Context.MODE_PRIVATE)
        val oldCodes = prefs.getStringSet(KEY_CODES, emptySet()).orEmpty()
        for (raw in oldCodes) {
            val code = raw.toIntOrNull() ?: continue
            val intent = Intent(context, SecondClassActivityReminderReceiver::class.java).apply {
                action = SecondClassActivityReminderReceiver.ACTION_ACTIVITY_REMINDER
            }
            val pending = PendingIntent.getBroadcast(
                context,
                code,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        }
        prefs.edit().remove(KEY_CODES).apply()
    }

    private fun buildPendingIntent(
        context: Context,
        item: SecondClassActivityReminderLogic.Reminder,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, SecondClassActivityReminderReceiver::class.java).apply {
            action = SecondClassActivityReminderReceiver.ACTION_ACTIVITY_REMINDER
            putExtra(SecondClassActivityReminderReceiver.EXTRA_ACT_ID, item.actId)
            putExtra(SecondClassActivityReminderReceiver.EXTRA_TITLE, item.title)
            putExtra(SecondClassActivityReminderReceiver.EXTRA_KIND, item.kind.name)
            putExtra(SecondClassActivityReminderReceiver.EXTRA_EVENT_TIME, item.eventTimeText)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
