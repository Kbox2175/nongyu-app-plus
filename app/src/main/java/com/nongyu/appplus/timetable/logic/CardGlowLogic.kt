package com.nongyu.appplus.timetable.logic

/**
 * 课程/日程卡片「快要开始渐亮外发光 + 进行中完全外发光」强度计算（纯逻辑，无 Android/Compose 依赖）。
 */
object CardGlowLogic {

    const val DEFAULT_LEAD_MINUTES: Int = 30

    /**
     * 计算卡片外发光强度（`0f..1f`）：
     * - 非今天或当前周不匹配（`isToday == false`）：返回 `0f`；
     * - 当前处于 `[startMinute, endMinute)` 区间内：返回 `1f`（完全外发光）；
     * - 距离开始不足 [leadMinutes] 分钟：从 `0f` 线性渐增至 `1f`（逐渐外发光）；
     * - 其余时段（已结束或未到提前窗口）：返回 `0f`。
     */
    fun glowIntensity(
        isToday: Boolean,
        nowMinute: Int,
        startMinute: Int,
        endMinute: Int,
        leadMinutes: Int = DEFAULT_LEAD_MINUTES,
    ): Float {
        if (!isToday || endMinute <= startMinute) return 0f
        if (nowMinute in startMinute until endMinute) return 1f
        val lead = leadMinutes.coerceAtLeast(1)
        val windowStart = startMinute - lead
        if (nowMinute in windowStart until startMinute) {
            return ((nowMinute - windowStart).toFloat() / lead.toFloat()).coerceIn(0f, 1f)
        }
        return 0f
    }
}
