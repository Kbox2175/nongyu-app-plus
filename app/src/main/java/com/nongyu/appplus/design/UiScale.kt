package com.nongyu.appplus.design


/**
 * 屏宽自适应基准与换算（全工程唯一出处）。
 *
 * 固定 dp 在不同 dp 宽度的设备上观感差异极大：
 * 蓝叠 1920x1080@240dpi = 1280dp 宽，手机 1080x2400@420dpi ≈ 411dp 宽，
 * 同一组固定 dp 在大画布上显得很小、在小画布上显得很大。
 * 因此以 411dp（典型手机）为基准按屏宽缩放。
 *
 * 上限曾经放到 1.55，实测在大画布上整套 UI 被等比放大得过于笨重，
 * 现压到 1.25（手机上就是 1.0，720dp 左右的平板上约 1.25）。
 *
 * 改动基准值只需改这里 —— 之前 MainShell 与 TimetableScreen 各写了一份，
 * 改一处忘另一处就会两屏比例不一致。
 */
const val UI_SCALE_BASE_WIDTH_DP: Float = 411f

/** 下限：再窄的屏也不把 UI 缩到看不清。 */
const val UI_SCALE_MIN: Float = 0.85f

/** 上限：见类注释，1.55 的时代已经过去。 */
const val UI_SCALE_MAX: Float = 1.25f

/** 屏宽（dp）→ 自适应系数，夹在 `[UI_SCALE_MIN, UI_SCALE_MAX]`。 */
fun uiScaleFor(widthDp: Float): Float =
    (widthDp / UI_SCALE_BASE_WIDTH_DP).coerceIn(UI_SCALE_MIN, UI_SCALE_MAX)

/** 分栏左侧导航栏的响应式宽度比例（占可用宽度的 17%，夹在 `[56dp, 92dp]`）。 */
const val RAIL_WIDTH_FRACTION: Float = 0.17f
const val RAIL_WIDTH_MIN_DP: Float = 56f
const val RAIL_WIDTH_MAX_DP: Float = 92f

/** 根据容器可用宽度（dp）计算左侧分栏导航条宽度，保证真机与平板观感比例一致。 */
fun responsiveRailWidthDp(containerWidthDp: Float): Float =
    (containerWidthDp * RAIL_WIDTH_FRACTION).coerceIn(RAIL_WIDTH_MIN_DP, RAIL_WIDTH_MAX_DP)

/** 聊天气泡最大宽度按容器宽度比例计算（68%，夹在 `[210dp, 360dp]`）。 */
fun responsiveBubbleMaxWidthDp(containerWidthDp: Float): Float =
    (containerWidthDp * 0.68f).coerceIn(210f, 360f)

/** 悬浮底部导航栏避让高度（随 `uiScale` 等比缩放）。 */
fun responsiveBottomBarClearanceDp(uiScale: Float): Float = 94f * uiScale
