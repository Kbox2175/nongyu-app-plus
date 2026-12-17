package com.nongyu.appplus.settings.data

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.nongyu.appplus.settings.model.NightMode

/**
 * 全局夜间模式设置的单例持有者。
 *
 * ## 为什么需要它
 *
 * 主题 `NongyuAppPlusTheme` 挂在 `MainActivity.setContent` 最外层，而设置状态
 * （[com.nongyu.appplus.shell.state.SettingsPanelState]）在 `MainShell` 里 ——
 * 主题包着设置，主题读不到内层的设置状态。为了**切换夜间模式时整 App 立刻换色板**，
 * 用这个单例把「夜间模式设置」提到根层：设置改了写这里，主题订阅这里。
 *
 * ## 数据流
 *
 * ```
 * 启动：SettingsStore.read().nightMode → NightModeHolder 初始值
 * 用户改设置：SettingsPanelState.nightMode 写入 → NightModeHolder.set(...)
 * 主题：MainActivity 观察 NightModeHolder.mode（State）→ 选 Dark/Green 色板
 * ```
 *
 * 与 [com.nongyu.appplus.shell.state.CurrentPageHolder] 同构（`mutableStateOf` 单例），
 * 保证 Compose 响应。
 */
object NightModeHolder {

    private val _mode = mutableStateOf(NightMode.SYSTEM)

    /** 当前夜间模式设置（Compose 响应）。 */
    val mode: State<NightMode> get() = _mode

    /** 当前夜间模式设置即时值。 */
    val current: NightMode get() = _mode.value

    /** 写入夜间模式设置（由 SettingsPanelState 或启动路径调用）。 */
    fun set(value: NightMode) {
        _mode.value = value
    }
}
