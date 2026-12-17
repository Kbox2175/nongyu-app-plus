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
    }
}
