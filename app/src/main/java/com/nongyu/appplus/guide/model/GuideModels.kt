package com.nongyu.appplus.guide.model

import kotlinx.serialization.Serializable

/**
 * 指导覆盖层配置（后端 `GET /guides/{key}` 响应）。
 */
@Serializable
data class GuideConfigDto(
    val guideKey: String = "",
    val version: Int = 1,
    val enabled: Boolean = true,
    val targetPage: String? = null,
    val skippable: Boolean? = null,
    val steps: List<GuideStepDto> = emptyList(),
)

/**
 * 单步指导配置。
 */
@Serializable
data class GuideStepDto(
    val stepId: String = "",
    val targetPage: String? = null,
    val mask: GuideMaskDto? = null,
    val maskClickable: Boolean? = null,
    val targetClickable: Boolean? = null,
    val spotlight: GuideSpotlightDto? = null,
    val text: String = "",
    val textBox: GuideTextBoxDto = GuideTextBoxDto(),
    val requireConfirm: Boolean? = null,
    val confirmText: String? = null,
    val skippable: Boolean? = null,
    val image: GuideImageDto? = null,
)

/**
 * 遮挡蒙层配置。后端对 `enabled/dimAlpha/cornerDp/paddingDp` 缺省时输出 `null`，
 * 所以全部可空；`enabled == null` 与 `true` 同义（后端校验口径：非 false 即开启）。
 */
@Serializable
data class GuideMaskDto(
    val enabled: Boolean? = null,
    val dimAlpha: Float? = null,
    /** `"rounded_rect"` | `"circle"`；缺省按 rounded_rect。 */
    val shape: String? = null,
    val cornerDp: Float? = null,
    val paddingDp: Float? = null,
)

/**
 * 高亮/镂空定位目标：优先使用客户端组件锚点 [anchorKey]，未注册时回落归一化 [rect]。
 */
@Serializable
data class GuideSpotlightDto(
    val anchorKey: String? = null,
    val rect: GuideRectDto? = null,
)

/**
 * 归一化屏幕矩形（0f..1f 相对屏幕宽高）。
 */
@Serializable
data class GuideRectDto(
    val x: Float = 0f,
    val y: Float = 0f,
    val w: Float = 0f,
    val h: Float = 0f,
)

/**
 * 指示说明文字框配置（必选）。
 */
@Serializable
data class GuideTextBoxDto(
    /** `"below"` | `"above"` | `"left"` | `"right"` | `"center"` | `"top"` | `"bottom"` */
    val placement: String = "below",
    val offsetX: Float = 0f,
    val offsetY: Float = 12f,
    val widthDp: Float = 260f,
    val heightDp: Float? = null,
)

/**
 * 可选图片指导配置。
 */
@Serializable
data class GuideImageDto(
    val url: String = "",
    /** `"above_text"` | `"below_text"` | `"left"` | `"right"` | `"screen_center"` */
    val position: String = "above_text",
    val widthDp: Float = 180f,
    val heightDp: Float = 110f,
)

/** 像素坐标系下的矩形（纯 Kotlin，无 Android 依赖）。 */
data class GuidePixelRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)

    fun contains(x: Float, y: Float): Boolean = x in left..right && y in top..bottom
}

/** 点击指导覆盖层后的决策动作。 */
enum class GuideTapAction {
    /** 消费事件并拦截（无动作）。 */
    BLOCK,
    /** 透传到底层真实组件（不推进指导）。 */
    PASS_THROUGH,
    /** 仅推进到下一步（或结束指导）。 */
    ADVANCE,
    /** 透传到底层组件同时推进到下一步。 */
    PASS_THROUGH_AND_ADVANCE,
}
