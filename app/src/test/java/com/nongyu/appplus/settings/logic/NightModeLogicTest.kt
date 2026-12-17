package com.nongyu.appplus.settings.logic

import com.nongyu.appplus.settings.model.NightMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 夜间模式三态判定的纯 JVM 单测。
 */
class NightModeLogicTest {

    @Test
    fun `跟随系统时结果等于系统深色状态`() {
        assertTrue(NightModeLogic.isDark(NightMode.SYSTEM, systemInDark = true))
        assertFalse(NightModeLogic.isDark(NightMode.SYSTEM, systemInDark = false))
    }

    @Test
    fun `强制开时始终为暗`() {
        assertTrue(NightModeLogic.isDark(NightMode.ON, systemInDark = true))
        assertTrue(NightModeLogic.isDark(NightMode.ON, systemInDark = false))
    }

    @Test
    fun `强制关时始终为亮`() {
        assertFalse(NightModeLogic.isDark(NightMode.OFF, systemInDark = true))
        assertFalse(NightModeLogic.isDark(NightMode.OFF, systemInDark = false))
    }

    @Test
    fun `默认三态值对齐枚举`() {
        assertTrue(NightMode.fromIndex(0) == NightMode.SYSTEM)
        assertTrue(NightMode.fromIndex(1) == NightMode.ON)
        assertTrue(NightMode.fromIndex(2) == NightMode.OFF)
        // 非法值回落到跟随系统
        assertTrue(NightMode.fromIndex(99) == NightMode.SYSTEM)
    }
}
