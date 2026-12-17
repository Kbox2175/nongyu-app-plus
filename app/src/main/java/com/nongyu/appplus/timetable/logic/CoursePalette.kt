package com.nongyu.appplus.timetable.logic

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 课程与日程共用的卡片色系预设。
 */
enum class TimetableColorPreset(
    val index: Int,
    val label: String,
    val baseHue: Float,
    val saturation: Float,
    val lightness: Float,
    val spanningLightness: Float,
    val hueSpan: Float,
) {
    FRESH(0, "清新柔彩", 155f, 0.52f, 0.91f, 0.85f, 360f),
    MORANDI(1, "莫兰迪灰", 210f, 0.28f, 0.89f, 0.83f, 360f),
    CANDY(2, "活力糖果", 330f, 0.68f, 0.89f, 0.82f, 360f),
    OCEAN(3, "碧海晴空", 195f, 0.48f, 0.90f, 0.84f, 150f),
    FOREST(4, "森系大地", 115f, 0.38f, 0.89f, 0.83f, 150f),
    CUSTOM(5, "自定义色系", 155f, 0.52f, 0.90f, 0.84f, 240f);

    companion object {
        fun fromIndex(index: Int): TimetableColorPreset =
            entries.firstOrNull { it.index == index } ?: FRESH
    }
}

/**
 * 当前激活的课表卡片色系配置（课程与日程共用）。
 */
data class TimetableColorConfig(
    val preset: TimetableColorPreset = TimetableColorPreset.FRESH,
    val customColorsArgb: List<Long> = emptyList(),
) {
    val effectiveBaseHue: Float get() = preset.baseHue
    val effectiveSaturation: Float get() = preset.saturation
    val effectiveLightness: Float get() = preset.lightness
    val effectiveSpanningLightness: Float get() = preset.spanningLightness
    val effectiveHueSpan: Float get() = preset.hueSpan
}

/**
 * 课程与日程卡片配色（纯 Kotlin，无 Android / Compose 依赖）：
 *
 * 1. 按最大色距顺序 [SPREAD_ORDER] 分配 24 个色槽，避免多门课挤在红色区；
 * 2. 课程与日程共用同一套 [TimetableColorConfig]；
 * 3. 文字统一使用深中性灰（`#1E293B` / `#475569`），不与卡片底色同色系混糊。
 */
object CoursePalette {

    /** 色槽数。24 槽 = 每槽间隔 15°。 */
    const val SLOT_COUNT: Int = 24

    /** 深中性主文字色（#1E293B）。 */
    const val PRIMARY_TEXT_ARGB: Long = 0xFF1E293BL

    /** 深中性次要文字色（#475569）。 */
    const val SECONDARY_TEXT_ARGB: Long = 0xFF475569L

    /** 最大色距色槽序列：前 8 门课间隔至少 45°，前 16 门间隔至少 22.5°。 */
    private val SPREAD_ORDER = intArrayOf(
        0, 12, 6, 18, 3, 15, 9, 21,
        1, 13, 7, 19, 4, 16, 10, 22,
        2, 14, 8, 20, 5, 17, 11, 23,
    )

    @Volatile
    var activeConfig: TimetableColorConfig = TimetableColorConfig()

    /** 色槽 → 色相（0f..360f）。 */
    fun hueForSlot(slot: Int, config: TimetableColorConfig = activeConfig): Float {
        val normSlot = ((slot % SLOT_COUNT) + SLOT_COUNT) % SLOT_COUNT
        val t = normSlot.toFloat() / SLOT_COUNT.toFloat()
        val span = config.effectiveHueSpan
        val raw = if (span >= 359f) {
            config.effectiveBaseHue + t * 360f
        } else {
            config.effectiveBaseHue + (t - 0.5f) * span
        }
        return ((raw % 360f) + 360f) % 360f
    }

    /**
     * 给一组课程名分配最大色距的互异色槽。
     * 按 `(fnv1a, 名字)` 排序后按 [SPREAD_ORDER] 依次取槽，保证同屏颜色差异最大化。
     */
    fun assignHueSlots(names: Collection<String>): Map<String, Int> {
        val ordered = names.distinct().sortedWith(compareBy({ fnv1a(it) }, { it }))
        val result = LinkedHashMap<String, Int>(ordered.size)
        ordered.forEachIndexed { idx, name ->
            result[name] = SPREAD_ORDER[idx % SLOT_COUNT]
        }
        return result
    }

    /** 单个名字的首选色槽（未考虑冲突）。 */
    fun preferredSlot(name: String): Int = (fnv1a(name) % SLOT_COUNT).toInt()

    /** 课程卡片底色（ARGB 打包成 Long）。 */
    fun backgroundArgb(
        slot: Int,
        spanning: Boolean,
        config: TimetableColorConfig = activeConfig,
    ): Long {
        if (config.preset == TimetableColorPreset.CUSTOM && config.customColorsArgb.isNotEmpty()) {
            val base = config.customColorsArgb[((slot % config.customColorsArgb.size) + config.customColorsArgb.size) % config.customColorsArgb.size]
            return if (spanning) darkenArgb(base, 0.07f) else base
        }
        val l = if (spanning) config.effectiveSpanningLightness else config.effectiveLightness
        return hslToArgb(hueForSlot(slot, config), config.effectiveSaturation, l)
    }

    /** 选色点 / 预览小色块用的饱和一点的色值。 */
    fun swatchArgb(slot: Int, config: TimetableColorConfig = activeConfig): Long {
        if (config.preset == TimetableColorPreset.CUSTOM && config.customColorsArgb.isNotEmpty()) {
            return config.customColorsArgb[((slot % config.customColorsArgb.size) + config.customColorsArgb.size) % config.customColorsArgb.size]
        }
        return hslToArgb(
            hueForSlot(slot, config),
            (config.effectiveSaturation + 0.14f).coerceIn(0.25f, 0.85f),
            (config.effectiveLightness - 0.18f).coerceIn(0.55f, 0.80f),
        )
    }

    private fun darkenArgb(argb: Long, factor: Float): Long {
        val r = (((argb ushr 16) and 0xFFL) * (1f - factor)).roundToInt().coerceIn(0, 255)
        val g = (((argb ushr 8) and 0xFFL) * (1f - factor)).roundToInt().coerceIn(0, 255)
        val b = ((argb and 0xFFL) * (1f - factor)).roundToInt().coerceIn(0, 255)
        return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }

    /** 课程名主文字色（深中性灰）。 */
    @Suppress("UNUSED_PARAMETER")
    fun textArgb(slot: Int): Long = PRIMARY_TEXT_ARGB

    /** 地点等次要文字色（中灰）。 */
    @Suppress("UNUSED_PARAMETER")
    fun secondaryTextArgb(slot: Int): Long = SECONDARY_TEXT_ARGB

    /**
     * FNV-1a 32 位哈希。
     *
     * 不用 [String.hashCode]：它是 `h = 31h + c`，前缀贡献会互相抵消，
     * 「大学英语」与「大学英语二」容易落到很近的槽——这正是要避免的。
     * FNV-1a 每字节先异或再乘，前缀变化会影响全部结果位。
     */
    fun fnv1a(s: String): Long {
        var hash = 2166136261L            // FNV offset basis
        for (ch in s) {
            hash = hash xor ch.code.toLong()
            hash = (hash * 16777619L) and 0xFFFFFFFFL   // FNV prime，掩到 32 位
        }
        return hash
    }

    /**
     * HSL → ARGB。
     *
     * 自己实现而不借用 android.graphics：本文件要能被**纯 JVM 单测**覆盖，
     * 一旦 import android.* 就会在单测里抛 "not mocked"。
     */
    fun hslToArgb(hue: Float, saturation: Float, lightness: Float): Long {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val l = lightness.coerceIn(0f, 1f)

        val c = (1f - abs(2f * l - 1f)) * s
        val hp = h / 60f
        val x = c * (1f - abs(hp % 2f - 1f))

        val (r1, g1, b1) = when {
            hp < 1f -> Triple(c, x, 0f)
            hp < 2f -> Triple(x, c, 0f)
            hp < 3f -> Triple(0f, c, x)
            hp < 4f -> Triple(0f, x, c)
            hp < 5f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val m = l - c / 2f

        val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)

        return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }

    /**
     * WCAG 对比度（1..21）。
     *
     * 这是配色方案的安全网：浅底深字看着安全，实际在黄绿色相上亮度差会明显变小，
     * 必须算，不能靠看。
     */
    fun contrastRatio(argb1: Long, argb2: Long): Double {
        val l1 = relativeLuminance(argb1)
        val l2 = relativeLuminance(argb2)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    /** WCAG 相对亮度。 */
    private fun relativeLuminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val v = ((argb shr shift) and 0xFF).toDouble() / 255.0
            return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    /** 把 ARGB 拆成 (r, g, b)，供测试与调试用。 */
    fun toRgb(argb: Long): Triple<Int, Int, Int> = Triple(
        ((argb shr 16) and 0xFF).toInt(),
        ((argb shr 8) and 0xFF).toInt(),
        (argb and 0xFF).toInt(),
    )
}
