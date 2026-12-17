package com.nongyu.appplus.timetable.logic

/**
 * 日程可选颜色色板（与 [CoursePalette] 共用同一套 [TimetableColorConfig] 色系）。
 */
object SchedulePalette {

    /** 6 个均匀分布的色槽下标（间隔 60°）。 */
    private val SLOTS = intArrayOf(0, 4, 8, 12, 16, 20)

    /** 色板大小（选色区的格子数）。 */
    val size: Int get() = SLOTS.size

    private fun slotAt(index: Int): Int = SLOTS[index.coerceIn(0, SLOTS.lastIndex)]

    /** 选色点展示用的 ARGB 列表（随当前激活色系变化）。 */
    fun all(config: TimetableColorConfig = CoursePalette.activeConfig): List<Long> =
        if (config.preset == TimetableColorPreset.CUSTOM && config.customColorsArgb.isNotEmpty()) {
            List(SLOTS.size) { i ->
                config.customColorsArgb[i % config.customColorsArgb.size]
            }
        } else {
            SLOTS.map { slot -> CoursePalette.swatchArgb(slot, config) }
        }

    /** 第 [index] 个选色点的 ARGB。 */
    fun argbAt(index: Int, config: TimetableColorConfig = CoursePalette.activeConfig): Long =
        if (config.preset == TimetableColorPreset.CUSTOM && config.customColorsArgb.isNotEmpty()) {
            val safe = index.coerceIn(0, SLOTS.lastIndex)
            config.customColorsArgb[safe % config.customColorsArgb.size]
        } else {
            CoursePalette.swatchArgb(slotAt(index), config)
        }

    /** 日程卡片底色（与课程卡片同一明度/饱和度体系）。 */
    fun backgroundArgb(
        index: Int,
        spanning: Boolean = false,
        config: TimetableColorConfig = CoursePalette.activeConfig,
    ): Long =
        if (config.preset == TimetableColorPreset.CUSTOM && config.customColorsArgb.isNotEmpty()) {
            val safe = index.coerceIn(0, SLOTS.lastIndex)
            CoursePalette.backgroundArgb(safe, spanning, config)
        } else {
            CoursePalette.backgroundArgb(slotAt(index), spanning, config)
        }

    /**
     * 解析某个日程该用的选色点 ARGB（`null` 时回落到默认 0 号色）。
     */
    fun argbOrNull(colorIndex: Int?, config: TimetableColorConfig = CoursePalette.activeConfig): Long? =
        colorIndex?.let { argbAt(it, config) }
}
