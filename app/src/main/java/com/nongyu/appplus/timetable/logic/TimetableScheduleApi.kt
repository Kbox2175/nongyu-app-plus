package com.nongyu.appplus.timetable.logic

import com.nongyu.appplus.timetable.model.PERIOD_COUNT
import com.nongyu.appplus.timetable.model.ScheduleEntry

/**
 * 打开「添加日程」表单的统一草稿参数（替代裸 `Triple<Int, Int, Int>`）。
 *
 * 工具条 `+`、空白格、时间尺拖拽及外部功能（AI 助手等）均通过它发起。
 */
data class ScheduleDraft(
    val day: Int,
    val week: Int,
    val initialPeriod: Int = 1,
    val initialStartMinute: Int? = null,
    val initialEndMinute: Int? = null,
    val title: String = "",
    val location: String = "",
    val content: String = "",
    val colorIndex: Int = (0 until SchedulePalette.size).random(),
)

/**
 * 日程时间规格：支持「按节次」与「特定时间段（00:00–24:00）」双模式。
 */
sealed interface ScheduleTimeSpec {
    data class PeriodRange(val startPeriod: Int, val endPeriod: Int) : ScheduleTimeSpec
    data class ExactMinutes(val startMinute: Int, val endMinute: Int) : ScheduleTimeSpec
}

/**
 * 全局统一的日程操作 API（表单唤起、保存、更新、批量导入、删除、详情开关）。
 */
interface TimetableScheduleApi {
    fun openAdd(draft: ScheduleDraft)
    fun save(entry: ScheduleEntry)
    fun updateEntry(updated: ScheduleEntry)
    fun upsertAll(entries: List<ScheduleEntry>): Int
    fun removeById(id: String)
    fun removeByIds(ids: Set<String>): Int
    fun toggleDetail(id: String)
}

/**
 * 跨模块调用的统一 `TimetableScheduleApi` 注册槽（供设置页考试同步、AI 助手等非 Shell 树组件直接调用）。
 */
object TimetableScheduleApiHolder {
    var api: TimetableScheduleApi? = null
        private set

    internal fun bind(instance: TimetableScheduleApi) {
        api = instance
    }
}

/**
 * 日程时间换算与条目构造纯逻辑工具（无 Android/Compose 依赖）。
 */
object ScheduleTimeHelper {
    fun coveringPeriodRange(startMinute: Int, endMinute: Int): Pair<Int, Int> {
        val overlapping = COURSE_TIMES.mapIndexedNotNull { index, pt ->
            val ps = TimetableGeometry.hourMinuteToMinutes(pt.start)
            val pe = TimetableGeometry.hourMinuteToMinutes(pt.end)
            if (ps < endMinute && pe > startMinute) index + 1 else null
        }
        if (overlapping.isNotEmpty()) {
            return overlapping.first() to overlapping.last()
        }
        val nearest = COURSE_TIMES.indices.minByOrNull { idx ->
            kotlin.math.abs(TimetableGeometry.hourMinuteToMinutes(COURSE_TIMES[idx].start) - startMinute)
        } ?: 0
        val p = (nearest + 1).coerceIn(1, PERIOD_COUNT)
        return p to p
    }

    fun formatMinutesHhMm(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 24 * 60)
        return "%02d:%02d".format(clamped / 60, clamped % 60)
    }

    fun periodDefaultMinutes(startPeriod: Int, endPeriod: Int): Pair<Int, Int> {
        val sIdx = (startPeriod - 1).coerceIn(0, PERIOD_COUNT - 1)
        val eIdx = (endPeriod - 1).coerceIn(sIdx, PERIOD_COUNT - 1)
        val s = TimetableGeometry.hourMinuteToMinutes(COURSE_TIMES[sIdx].start)
        val e = TimetableGeometry.hourMinuteToMinutes(COURSE_TIMES[eIdx].end)
        return s to e.coerceAtLeast(s + 15)
    }

    fun buildEntry(
        id: String,
        title: String,
        content: String,
        location: String,
        day: Int,
        week: Int,
        colorIndex: Int,
        timeSpec: ScheduleTimeSpec,
        nowIso: String,
    ): ScheduleEntry {
        val (startPeriod, endPeriod, startMin, endMin) = when (timeSpec) {
            is ScheduleTimeSpec.PeriodRange -> {
                val sp = timeSpec.startPeriod.coerceIn(1, PERIOD_COUNT)
                val ep = timeSpec.endPeriod.coerceIn(sp, PERIOD_COUNT)
                Quad(sp, ep, null, null)
            }
            is ScheduleTimeSpec.ExactMinutes -> {
                val sm = timeSpec.startMinute.coerceIn(0, 24 * 60 - 15)
                val em = timeSpec.endMinute.coerceIn(sm + 15, 24 * 60)
                val (sp, ep) = coveringPeriodRange(sm, em)
                Quad(sp, ep, sm, em)
            }
        }
        return ScheduleEntry(
            id = id,
            title = title.ifBlank { "新日程" },
            content = content,
            location = location,
            day = day.coerceIn(0, 6),
            startPeriod = startPeriod,
            endPeriod = endPeriod,
            weeksList = listOf(week),
            colorIndex = colorIndex,
            createdAt = nowIso,
            updatedAt = nowIso,
            startMinute = startMin,
            endMinute = endMin,
        )
    }

    private data class Quad(val a: Int, val b: Int, val c: Int?, val d: Int?)
}
