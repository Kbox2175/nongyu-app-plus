package com.nongyu.appplus.timetable.logic

import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.model.ScheduleEntry

/**
 * 同一天内课程与日程的横向防重叠布局（纯逻辑，无 Android/Compose 依赖）。
 *
 * 当两条条目的纵向时间区间重叠（例如 08:10–09:50 有课，而日程/考试为 08:30–11:30，
 * 课表中原位没有空位），将相互重叠的连通簇拆分为多个等宽横向泳道（lane）：
 * - 无重叠时：`laneIndex = 0, laneCount = 1`（保持原有整列宽，零视觉变化）；
 * - 有重叠时：课程优先占据左侧泳道，重叠日程自动向右偏移到后续泳道。
 */
object TimetableOverlapLayout {

    enum class Kind { COURSE, SCHEDULE }

    data class ItemInterval(
        val kind: Kind,
        val id: String,
        val startMinute: Int,
        val endMinute: Int,
    )

    data class LanePlacement(
        val laneIndex: Int,
        val laneCount: Int,
    )

    fun courseInterval(course: CourseEntry): ItemInterval {
        val start = TimetableGeometry.hourMinuteToMinutes(COURSE_TIMES[course.startPeriod - 1].start)
        val end = TimetableGeometry.hourMinuteToMinutes(COURSE_TIMES[course.endPeriod - 1].end)
        return ItemInterval(
            kind = Kind.COURSE,
            id = course.id,
            startMinute = start,
            endMinute = end.coerceAtLeast(start + 1),
        )
    }

    fun scheduleInterval(schedule: ScheduleEntry): ItemInterval {
        val sMin = schedule.startMinute
        val eMin = schedule.endMinute
        val (start, end) = if (sMin != null && eMin != null && eMin > sMin) {
            sMin to eMin
        } else {
            val ps = TimetableGeometry.hourMinuteToMinutes(COURSE_TIMES[schedule.startPeriod - 1].start)
            val pe = TimetableGeometry.hourMinuteToMinutes(COURSE_TIMES[schedule.endPeriod - 1].end)
            ps to pe.coerceAtLeast(ps + 1)
        }
        return ItemInterval(
            kind = Kind.SCHEDULE,
            id = schedule.id,
            startMinute = start,
            endMinute = end,
        )
    }

    /**
     * 计算同一天所有课程与日程的泳道分配。
     */
    fun assignLanes(
        courses: List<CourseEntry>,
        schedules: List<ScheduleEntry>,
    ): Map<Pair<Kind, String>, LanePlacement> {
        val items = buildList {
            courses.forEach { add(courseInterval(it)) }
            schedules.forEach { add(scheduleInterval(it)) }
        }
        if (items.isEmpty()) return emptyMap()

        val sorted = items.sortedWith(
            compareBy<ItemInterval> { it.startMinute }
                .thenBy { it.kind.ordinal }
                .thenBy { it.endMinute },
        )

        val clusters = mutableListOf<List<ItemInterval>>()
        var currentCluster = mutableListOf<ItemInterval>()
        var clusterMaxEnd = -1
        for (item in sorted) {
            if (currentCluster.isEmpty() || item.startMinute < clusterMaxEnd) {
                currentCluster.add(item)
                if (item.endMinute > clusterMaxEnd) clusterMaxEnd = item.endMinute
            } else {
                clusters.add(currentCluster)
                currentCluster = mutableListOf(item)
                clusterMaxEnd = item.endMinute
            }
        }
        if (currentCluster.isNotEmpty()) clusters.add(currentCluster)

        val result = HashMap<Pair<Kind, String>, LanePlacement>(items.size)
        for (cluster in clusters) {
            val laneEnds = mutableListOf<Int>()
            val assigned = ArrayList<Pair<ItemInterval, Int>>(cluster.size)
            for (item in cluster) {
                var chosenLane = -1
                for (i in laneEnds.indices) {
                    if (laneEnds[i] <= item.startMinute) {
                        chosenLane = i
                        laneEnds[i] = item.endMinute
                        break
                    }
                }
                if (chosenLane < 0) {
                    chosenLane = laneEnds.size
                    laneEnds.add(item.endMinute)
                }
                assigned.add(item to chosenLane)
            }
            val totalLanes = laneEnds.size.coerceAtLeast(1)
            for ((item, lane) in assigned) {
                result[item.kind to item.id] = LanePlacement(
                    laneIndex = lane,
                    laneCount = totalLanes,
                )
            }
        }
        return result
    }
}
