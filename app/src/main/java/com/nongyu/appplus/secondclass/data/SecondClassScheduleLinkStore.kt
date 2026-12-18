package com.nongyu.appplus.secondclass.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.ZoneId

/**
 * 二课活动日程与活动 id / 清理时间的关联记录。
 *
 * 用于「活动结束后自动清理日程」：添加活动日程时记下对应的 ScheduleEntry id
 * 与活动结束时间（优先活动 endTime，缺失时回退报名截止时间），到期后由
 * [SecondClassScheduleCleanup] 删除这些日程。
 */
@Serializable
data class SecondClassScheduleLink(
    val actId: String,
    val scheduleIds: List<String> = emptyList(),
    val cleanupAtEpochMillis: Long = 0L,
)

class SecondClassScheduleLinkStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun list(): List<SecondClassScheduleLink> {
        val raw = prefs.getString(KEY_LINKS, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(SecondClassScheduleLink.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    fun upsert(
        actId: String,
        scheduleIds: List<String>,
        cleanupAtTime: String?,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ) {
        val cleanupAt = com.nongyu.appplus.secondclass.logic.SecondClassScheduleLogic
            .parseDateTime(cleanupAtTime)
            ?.atZone(zoneId)?.toInstant()?.toEpochMilli()
            ?: 0L
        val current = list().toMutableList()
        val idx = current.indexOfFirst { it.actId == actId }
        val old = current.getOrNull(idx)
        val item = SecondClassScheduleLink(
            actId = actId,
            scheduleIds = (old?.scheduleIds.orEmpty() + scheduleIds).distinct(),
            cleanupAtEpochMillis = maxOf(old?.cleanupAtEpochMillis ?: 0L, cleanupAt),
        )
        if (idx >= 0) current[idx] = item else current.add(item)
        save(current)
    }

    fun remove(actIds: Set<String>) {
        if (actIds.isEmpty()) return
        save(list().filterNot { it.actId in actIds })
    }

    private fun save(items: List<SecondClassScheduleLink>) {
        val encoded = json.encodeToString(ListSerializer(SecondClassScheduleLink.serializer()), items)
        prefs.edit().putString(KEY_LINKS, encoded).apply()
    }

    private companion object {
        const val PREFS_NAME = "nongyu_secondclass_schedule_links"
        const val KEY_LINKS = "schedule_links_v1"
    }
}

/**
 * 按设置清理已结束二课活动的日程。
 */
object SecondClassScheduleCleanup {

    fun cleanupIfEnabled(context: Context, nowMillis: Long = System.currentTimeMillis()): Int {
        val appCtx = context.applicationContext
        val snapshot = com.nongyu.appplus.settings.data.SettingsStore(appCtx).read()
        if (!snapshot.activityScheduleAutoCleanup) return 0
        val linkStore = SecondClassScheduleLinkStore(appCtx)
        val expired = linkStore.list().filter { link ->
            link.cleanupAtEpochMillis in 1..nowMillis && link.scheduleIds.isNotEmpty()
        }
        if (expired.isEmpty()) return 0
        val removeIds = expired.flatMap { it.scheduleIds }.toSet()
        val scheduleStore = com.nongyu.appplus.timetable.data.ScheduleLocalStore(appCtx)
        val before = scheduleStore.load()
        val removed = before.filter { it.id in removeIds }
        if (removed.isNotEmpty()) {
            scheduleStore.save(before.filterNot { it.id in removeIds })
            val api = com.nongyu.appplus.timetable.logic.TimetableScheduleApiHolder.api
            removed.forEach { entry -> runCatching { api?.removeById(entry.id) } }
            runCatching {
                com.nongyu.appplus.settings.data.CourseReminderScheduler.reschedule(appCtx, snapshot)
            }
        }
        linkStore.remove(expired.map { it.actId }.toSet())
        return removed.size
    }
}
