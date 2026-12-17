package com.nongyu.appplus.timetable.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class CardGlowLogicTest {

    @Test
    fun `非今天不发光`() {
        assertEquals(0f, CardGlowLogic.glowIntensity(isToday = false, nowMinute = 500, startMinute = 490, endMinute = 590), 0.001f)
    }

    @Test
    fun `进行中区间内完全外发光`() {
        assertEquals(1f, CardGlowLogic.glowIntensity(isToday = true, nowMinute = 490, startMinute = 490, endMinute = 590), 0.001f)
        assertEquals(1f, CardGlowLogic.glowIntensity(isToday = true, nowMinute = 540, startMinute = 490, endMinute = 590), 0.001f)
        assertEquals(0f, CardGlowLogic.glowIntensity(isToday = true, nowMinute = 590, startMinute = 490, endMinute = 590), 0.001f)
    }

    @Test
    fun `开始前30分钟内逐渐外发光`() {
        assertEquals(0f, CardGlowLogic.glowIntensity(isToday = true, nowMinute = 460, startMinute = 490, endMinute = 590), 0.001f)
        assertEquals(0.5f, CardGlowLogic.glowIntensity(isToday = true, nowMinute = 475, startMinute = 490, endMinute = 590), 0.001f)
        assertEquals(0f, CardGlowLogic.glowIntensity(isToday = true, nowMinute = 459, startMinute = 490, endMinute = 590), 0.001f)
    }
}
