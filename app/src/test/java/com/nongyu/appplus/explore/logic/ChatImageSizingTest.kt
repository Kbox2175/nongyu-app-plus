package com.nongyu.appplus.explore.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatImageSizingTest {

    @Test
    fun `横向大图按最大宽度等比缩放并限制宽度`() {
        val size = ChatImageSizing.fit(
            imageWidthPx = 2000,
            imageHeightPx = 1000,
            density = 2f,
            maxWidthDp = 200f,
            maxHeightDp = 280f,
        )
        assertEquals(200f, size.widthDp, 0.01f)
        assertEquals(100f, size.heightDp, 0.01f)
    }

    @Test
    fun `竖向长图按最大高度等比缩放并限制高度`() {
        val size = ChatImageSizing.fit(
            imageWidthPx = 1000,
            imageHeightPx = 4000,
            density = 2f,
            maxWidthDp = 200f,
            maxHeightDp = 280f,
        )
        assertEquals(70f, size.widthDp, 0.01f)
        assertEquals(280f, size.heightDp, 0.01f)
    }

    @Test
    fun `小图保持原始尺寸不放大`() {
        val size = ChatImageSizing.fit(
            imageWidthPx = 200,
            imageHeightPx = 100,
            density = 2f,
            maxWidthDp = 200f,
            maxHeightDp = 280f,
        )
        assertEquals(100f, size.widthDp, 0.01f)
        assertEquals(50f, size.heightDp, 0.01f)
    }

    @Test
    fun `异常宽高或密度时回落到最大约束尺寸`() {
        val size = ChatImageSizing.fit(
            imageWidthPx = 0,
            imageHeightPx = 100,
            density = 2f,
            maxWidthDp = 200f,
            maxHeightDp = 280f,
        )
        assertEquals(200f, size.widthDp, 0.01f)
        assertEquals(280f, size.heightDp, 0.01f)
    }
}
