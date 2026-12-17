package com.nongyu.appplus.guide.logic

import com.nongyu.appplus.guide.model.GuideConfigDto
import com.nongyu.appplus.guide.model.GuideMaskDto
import com.nongyu.appplus.guide.model.GuidePixelRect
import com.nongyu.appplus.guide.model.GuideRectDto
import com.nongyu.appplus.guide.model.GuideSpotlightDto
import com.nongyu.appplus.guide.model.GuideStepDto
import com.nongyu.appplus.guide.model.GuideTapAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideLogicTest {

    private val sampleStep = GuideStepDto(stepId = "s1", text = "提示文案")

    @Test
    fun `shouldAutoShow checks enabled, non-empty steps, and seenVersion`() {
        val cfg = GuideConfigDto(guideKey = "k1", version = 2, enabled = true, steps = listOf(sampleStep))
        assertTrue(GuideLogic.shouldAutoShow(cfg, seenVersion = null))
        assertTrue(GuideLogic.shouldAutoShow(cfg, seenVersion = 1))
        assertFalse(GuideLogic.shouldAutoShow(cfg, seenVersion = 2))
        assertFalse(GuideLogic.shouldAutoShow(cfg.copy(enabled = false), seenVersion = null))
        assertFalse(GuideLogic.shouldAutoShow(cfg.copy(steps = emptyList()), seenVersion = null))
    }

    @Test
    fun `resolveSpotlightRect prefers anchorRect and falls back to normalized rect`() {
        val anchor = GuidePixelRect(100f, 200f, 300f, 260f)
        val spotlight = GuideSpotlightDto(
            anchorKey = "btn",
            rect = GuideRectDto(0.5f, 0.5f, 0.2f, 0.1f),
        )

        val fromAnchor = GuideLogic.resolveSpotlightRect(spotlight, anchor, 1080f, 1920f, paddingPx = 10f)
        assertNotNull(fromAnchor)
        assertEquals(90f, fromAnchor!!.left, 0.01f)
        assertEquals(190f, fromAnchor.top, 0.01f)
        assertEquals(310f, fromAnchor.right, 0.01f)
        assertEquals(270f, fromAnchor.bottom, 0.01f)

        val fromNorm = GuideLogic.resolveSpotlightRect(spotlight, null, 1000f, 2000f, paddingPx = 0f)
        assertNotNull(fromNorm)
        assertEquals(500f, fromNorm!!.left, 0.01f)
        assertEquals(1000f, fromNorm.top, 0.01f)
        assertEquals(700f, fromNorm.right, 0.01f)
        assertEquals(1200f, fromNorm.bottom, 0.01f)

        assertNull(GuideLogic.resolveSpotlightRect(null, null, 1000f, 2000f, 0f))
    }

    @Test
    fun `resolveHitAction handles maskClickable, targetClickable, and requireConfirm`() {
        assertEquals(
            GuideTapAction.BLOCK,
            GuideLogic.resolveHitAction(inSpotlight = false, targetClickable = false, maskClickable = false, requireConfirm = true),
        )
        assertEquals(
            GuideTapAction.PASS_THROUGH,
            GuideLogic.resolveHitAction(inSpotlight = false, targetClickable = false, maskClickable = true, requireConfirm = true),
        )
        assertEquals(
            GuideTapAction.ADVANCE,
            GuideLogic.resolveHitAction(inSpotlight = false, targetClickable = false, maskClickable = false, requireConfirm = false),
        )
        assertEquals(
            GuideTapAction.PASS_THROUGH_AND_ADVANCE,
            GuideLogic.resolveHitAction(inSpotlight = true, targetClickable = true, maskClickable = false, requireConfirm = false),
        )
        assertEquals(
            GuideTapAction.PASS_THROUGH,
            GuideLogic.resolveHitAction(inSpotlight = true, targetClickable = true, maskClickable = false, requireConfirm = true),
        )
    }

    @Test
    fun `nullable switches resolve defaults cleanly`() {
        val cfg = GuideConfigDto(skippable = false, steps = listOf(sampleStep))
        assertFalse(GuideLogic.effectiveSkippable(cfg, sampleStep))
        assertTrue(GuideLogic.effectiveSkippable(cfg, sampleStep.copy(skippable = true)))
        assertTrue(GuideLogic.effectiveRequireConfirm(sampleStep))
        assertFalse(GuideLogic.effectiveMaskEnabled(sampleStep))
        assertTrue(GuideLogic.effectiveMaskEnabled(sampleStep.copy(mask = GuideMaskDto(enabled = true))))
        // 后端缺省时输出 enabled=null，口径为「开启」
        assertTrue(GuideLogic.effectiveMaskEnabled(sampleStep.copy(mask = GuideMaskDto())))
        assertFalse(GuideLogic.effectiveMaskEnabled(sampleStep.copy(mask = GuideMaskDto(enabled = false))))
    }

    @Test
    fun `backend null mask fields decode without error`() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; explicitNulls = false }
        val raw = """
            {"guideKey":"k","version":1,"enabled":true,"steps":[{"stepId":"a","text":"t",
            "textBox":{"placement":"below","offsetX":0,"offsetY":12,"widthDp":260,"heightDp":null},
            "mask":{"enabled":null,"dimAlpha":null,"shape":"circle","cornerDp":null,"paddingDp":null},
            "spotlight":{"anchorKey":"x"}}]}
        """.trimIndent()
        val cfg = json.decodeFromString(GuideConfigDto.serializer(), raw)
        val step = cfg.steps.single()
        assertNull(step.textBox.heightDp)
        assertNull(step.mask!!.dimAlpha)
        assertTrue(GuideLogic.effectiveMaskEnabled(step))
    }

    @Test
    fun `shouldShowConfirm avoids dead-end steps`() {
        // 要求确认 -> 一定显示
        assertTrue(GuideLogic.shouldShowConfirm(true, true, false, false, requireConfirm = true))
        // 不要求确认，但暗区可点穿且目标也可点穿 -> 没有任何「点击推进」区，必须给按钮
        assertTrue(GuideLogic.shouldShowConfirm(true, true, true, true, requireConfirm = false))
        // 无遮罩、不要求确认 -> 点哪都推进不了，必须给按钮
        assertTrue(GuideLogic.shouldShowConfirm(false, false, false, false, requireConfirm = false))
        // 有拦截暗区且不要求确认 -> 点暗区推进，不需要按钮
        assertFalse(GuideLogic.shouldShowConfirm(true, true, false, true, requireConfirm = false))
    }

    @Test
    fun `placeTextBox places, flips, and clamps`() {
        val target = GuidePixelRect(400f, 300f, 600f, 360f)
        // below：水平居中，间距 = offsetY
        val below = GuideLogic.placeTextBox(target, "below", 200f, 100f, 0f, 12f, 1000f, 2000f, 10f)
        assertEquals(400f, below.first, 0.01f)
        assertEquals(372f, below.second, 0.01f)
        // 目标贴底：below 放不下 -> 翻到 above
        val low = GuidePixelRect(400f, 1900f, 600f, 1960f)
        val flipped = GuideLogic.placeTextBox(low, "below", 200f, 100f, 0f, 12f, 1000f, 2000f, 10f)
        assertEquals(1788f, flipped.second, 0.01f)
        // 目标在最右：夹回屏幕内
        val right = GuidePixelRect(900f, 300f, 990f, 360f)
        val clamped = GuideLogic.placeTextBox(right, "below", 300f, 100f, 0f, 12f, 1000f, 2000f, 10f)
        assertEquals(690f, clamped.first, 0.01f)
        // 无目标：屏幕居中
        val center = GuideLogic.placeTextBox(null, "below", 200f, 100f, 0f, 0f, 1000f, 2000f, 10f)
        assertEquals(400f, center.first, 0.01f)
        assertEquals(950f, center.second, 0.01f)
        // right：垂直居中，间距 = offsetX
        val r = GuideLogic.placeTextBox(target, "right", 200f, 100f, 8f, 0f, 1000f, 2000f, 10f)
        assertEquals(608f, r.first, 0.01f)
        assertEquals(280f, r.second, 0.01f)
    }
}
