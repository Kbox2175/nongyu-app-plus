package com.nongyu.appplus.secondclass.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * 被关注的二课活动（用于「报名开始前提醒」「报名截止前提醒」）。
 *
 * 只保存活动 id、标题、报名开始/截止时间以及关注来源：
 * - `fromSchedule`：用户把活动报名时间加进了课表日程；
 * - `fromCollect`：用户在活动详情里看到了「已收藏」状态（`collectFlag == "1"`）。
 *
 * 报名提醒只对这些被关注的活动排程，避免给全量活动刷屏。
 */
@Serializable
data class WatchedSecondClassActivity(
    val actId: String,
    val title: String = "",
    val signupStartTime: String? = null,
    val signupEndTime: String? = null,
    val fromSchedule: Boolean = false,
    val fromCollect: Boolean = false,
)

class SecondClassActivityReminderStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun list(): List<WatchedSecondClassActivity> {
        val raw = prefs.getString(KEY_WATCHED, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(WatchedSecondClassActivity.serializer()), raw)
        }.getOrDefault(emptyList())
    }

    fun upsert(item: WatchedSecondClassActivity) {
        val current = list().toMutableList()
        val idx = current.indexOfFirst { it.actId == item.actId }
        val merged = if (idx >= 0) {
            val old = current[idx]
            old.copy(
                title = item.title.ifBlank { old.title },
                signupStartTime = item.signupStartTime ?: old.signupStartTime,
                signupEndTime = item.signupEndTime ?: old.signupEndTime,
                fromSchedule = old.fromSchedule || item.fromSchedule,
                fromCollect = old.fromCollect || item.fromCollect,
            )
        } else {
            item
        }
        if (idx >= 0) current[idx] = merged else current.add(merged)
        save(current)
    }

    /** 取消某个来源的关注；两个来源都取消后整条移除。 */
    fun removeSource(actId: String, source: WatchSource) {
        val current = list().toMutableList()
        val idx = current.indexOfFirst { it.actId == actId }
        if (idx < 0) return
        val old = current[idx]
        val updated = when (source) {
            WatchSource.SCHEDULE -> old.copy(fromSchedule = false)
            WatchSource.COLLECT -> old.copy(fromCollect = false)
        }
        if (!updated.fromSchedule && !updated.fromCollect) current.removeAt(idx) else current[idx] = updated
        save(current)
    }

    fun clear() {
        prefs.edit().remove(KEY_WATCHED).apply()
    }

    enum class WatchSource { SCHEDULE, COLLECT }

    private fun save(items: List<WatchedSecondClassActivity>) {
        val encoded = json.encodeToString(ListSerializer(WatchedSecondClassActivity.serializer()), items)
        prefs.edit().putString(KEY_WATCHED, encoded).apply()
    }

    private companion object {
        const val PREFS_NAME = "nongyu_secondclass_watched"
        const val KEY_WATCHED = "watched_activities_v1"
    }
}
