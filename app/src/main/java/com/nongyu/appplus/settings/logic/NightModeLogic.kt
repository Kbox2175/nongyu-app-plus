package com.nongyu.appplus.settings.logic

import com.nongyu.appplus.settings.model.NightMode

/**
 * 「夜间模式设置」→「此刻是否应该用暗色」的纯判定。
 *
 * 三态语义：
 * - [NightMode.SYSTEM]：跟随系统深色模式（默认）；
 * - [NightMode.ON]：强制夜间；
 * - [NightMode.OFF]：强制白天。
 *
 * 纯函数、无 Android 依赖，可纯 JVM 单测。
 */
object NightModeLogic {

    /**
     * @param mode 用户的夜间模式设置
     * @param systemInDark 系统当前是否处于深色模式（由 UI 层 `isSystemInDarkTheme()` 传入）
     */
    fun isDark(mode: NightMode, systemInDark: Boolean): Boolean = when (mode) {
        NightMode.SYSTEM -> systemInDark
        NightMode.ON -> true
        NightMode.OFF -> false
    }
}
