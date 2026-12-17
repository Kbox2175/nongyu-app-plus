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

    /** 是否开启遮挡蒙层：`mask` 存在且 `enabled` 不为 false（null 视为开启，与后端校验口径一致）。 */
    fun effectiveMaskEnabled(step: GuideStepDto): Boolean {
        val m = step.mask ?: return false
        return m.enabled != false
    }

    /** 是否需要显示确认按钮：要求确认；或没有任何「点击即推进」的区域时（否则会卡死）。 */
    fun shouldShowConfirm(
        maskOn: Boolean,
        hasSpotlight: Boolean,
        maskClickable: Boolean,
        targetClickable: Boolean,
        requireConfirm: Boolean,
    ): Boolean {
        if (requireConfirm) return true
        val dimAdvances = maskOn && !maskClickable
        val holeAdvances = maskOn && hasSpotlight && !targetClickable
        return !(dimAdvances || holeAdvances)
    }

    /**
     * 计算说明文字框左上角（像素）。
     *
     * 偏移口径（需与后端配置约定一致）：
     * - `below` / `above`：水平相对目标居中并加 [offsetX]；与目标边缘的间距为 [offsetY]；
     * - `left` / `right`：垂直相对目标居中并加 [offsetY]；与目标边缘的间距为 [offsetX]；
     * - `center`：屏幕居中后再平移 (offsetX, offsetY)；`top` / `bottom`：贴屏幕上/下边（留 [margin]）、水平居中；
     * - 无目标时一律按屏幕居中；`below` 放不下且 `above` 放得下时自动翻转；最终夹在屏幕内。
     */
    fun placeTextBox(
        target: GuidePixelRect?,
        placement: String,
        boxW: Float,
        boxH: Float,
        offsetX: Float,
        offsetY: Float,
        screenW: Float,
        screenH: Float,
        margin: Float,
    ): Pair<Float, Float> {
        fun centered(): Pair<Float, Float> =
            ((screenW - boxW) / 2f + offsetX) to ((screenH - boxH) / 2f + offsetY)

        var (x, y) = when {
            placement == "top" -> ((screenW - boxW) / 2f + offsetX) to (margin + offsetY)
            placement == "bottom" -> ((screenW - boxW) / 2f + offsetX) to (screenH - boxH - margin - offsetY)
            target == null || placement == "center" -> centered()
            else -> {
                val cx = (target.left + target.right) / 2f
                val cy = (target.top + target.bottom) / 2f
                when (placement) {
                    "above" -> (cx - boxW / 2f + offsetX) to (target.top - boxH - offsetY)
                    "left" -> (target.left - boxW - offsetX) to (cy - boxH / 2f + offsetY)
                    "right" -> (target.right + offsetX) to (cy - boxH / 2f + offsetY)
                    else -> {
                        val below = (cx - boxW / 2f + offsetX) to (target.bottom + offsetY)
                        val aboveY = target.top - boxH - offsetY
                        if (below.second + boxH > screenH - margin && aboveY >= margin) {
                            below.first to aboveY
                        } else {
                            below
                        }
                    }
                }
            }
        }
        x = x.coerceIn(margin, (screenW - boxW - margin).coerceAtLeast(margin))
        y = y.coerceIn(margin, (screenH - boxH - margin).coerceAtLeast(margin))
        return x to y
    }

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
