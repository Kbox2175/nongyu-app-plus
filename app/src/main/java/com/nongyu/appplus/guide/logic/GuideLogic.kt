package com.nongyu.appplus.guide.logic

import com.nongyu.appplus.guide.model.GuideConfigDto
import com.nongyu.appplus.guide.model.GuidePixelRect
import com.nongyu.appplus.guide.model.GuideSpotlightDto
import com.nongyu.appplus.guide.model.GuideStepDto
import com.nongyu.appplus.guide.model.GuideTapAction

/**
 * 指导覆盖层纯业务逻辑（无 Android / Compose 依赖，纯 JVM 可测）。
 */
object GuideLogic {

    /**
     * 判断是否应在首次使用时自动弹出指导：
     * 仅当配置启用、至少有 1 步、且本地已读版本低于服务端 [GuideConfigDto.version] 时触发。
     */
    fun shouldAutoShow(config: GuideConfigDto, seenVersion: Int?): Boolean {
        if (!config.enabled || config.steps.isEmpty()) return false
        val seen = seenVersion ?: 0
        return seen < config.version
    }

    /** 是否开启遮挡蒙层（可空，默认关闭）。 */
    fun effectiveMaskEnabled(step: GuideStepDto): Boolean =
        step.mask?.enabled == true

    /** 是否需要点击文字确认按钮才推进（可空，默认 true）。 */
    fun effectiveRequireConfirm(step: GuideStepDto): Boolean =
        step.requireConfirm ?: true

    /** 当前步骤是否允许跳过（单步优先，缺省回落顶层，最终默认 true）。 */
    fun effectiveSkippable(config: GuideConfigDto, step: GuideStepDto): Boolean =
        step.skippable ?: config.skippable ?: true

    /**
     * 解析高亮镂空矩形（像素坐标）：
     * 1. 若已测量到组件锚点 [anchorRect]，直接在其四周扩展 [paddingPx]；
     * 2. 否则读取后端下发的归一化 [GuideSpotlightDto.rect] 换算为屏幕像素矩形再扩展 [paddingPx]。
     */
    fun resolveSpotlightRect(
        spotlight: GuideSpotlightDto?,
        anchorRect: GuidePixelRect?,
        screenWidthPx: Float,
        screenHeightPx: Float,
        paddingPx: Float,
    ): GuidePixelRect? {
        val base = anchorRect ?: spotlight?.rect?.let { r ->
            if (r.w <= 0f || r.h <= 0f || screenWidthPx <= 0f || screenHeightPx <= 0f) {
                null
            } else {
                val left = (r.x * screenWidthPx).coerceIn(0f, screenWidthPx)
                val top = (r.y * screenHeightPx).coerceIn(0f, screenHeightPx)
                val right = ((r.x + r.w) * screenWidthPx).coerceIn(left, screenWidthPx)
                val bottom = ((r.y + r.h) * screenHeightPx).coerceIn(top, screenHeightPx)
                GuidePixelRect(left = left, top = top, right = right, bottom = bottom)
            }
        } ?: return null

        val pad = paddingPx.coerceAtLeast(0f)
        return GuidePixelRect(
            left = (base.left - pad).coerceAtLeast(0f),
            top = (base.top - pad).coerceAtLeast(0f),
            right = (base.right + pad).coerceAtMost(screenWidthPx.coerceAtLeast(base.right)),
            bottom = (base.bottom + pad).coerceAtMost(screenHeightPx.coerceAtLeast(base.bottom)),
        )
    }

    /**
     * 根据点击是否命中镂空区域与可空开关，决定点击行为：
     * - 点在镂空目标内：
     *   - targetClickable == true && !requireConfirm -> 透传并推进
     *   - targetClickable == true && requireConfirm  -> 仅透传（仍需点确认按钮）
     *   - targetClickable == false && !requireConfirm -> 仅推进
     *   - targetClickable == false && requireConfirm  -> 拦截
     * - 点在遮挡区域（目标外）：
     *   - maskClickable == true -> 透传（不推进）
     *   - maskClickable == false && !requireConfirm -> 推进（无确认按钮时点任意处继续）
     *   - maskClickable == false && requireConfirm  -> 拦截
     */
    fun resolveHitAction(
        inSpotlight: Boolean,
        targetClickable: Boolean,
        maskClickable: Boolean,
        requireConfirm: Boolean,
    ): GuideTapAction = if (inSpotlight) {
        when {
            targetClickable && !requireConfirm -> GuideTapAction.PASS_THROUGH_AND_ADVANCE
            targetClickable && requireConfirm -> GuideTapAction.PASS_THROUGH
            !targetClickable && !requireConfirm -> GuideTapAction.ADVANCE
            else -> GuideTapAction.BLOCK
        }
    } else {
        when {
            maskClickable -> GuideTapAction.PASS_THROUGH
            !requireConfirm -> GuideTapAction.ADVANCE
            else -> GuideTapAction.BLOCK
        }
    }
}
