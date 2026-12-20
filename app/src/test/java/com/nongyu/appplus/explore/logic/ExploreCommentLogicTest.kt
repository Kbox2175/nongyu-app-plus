package com.nongyu.appplus.explore.logic

import com.nongyu.appplus.explore.model.ExploreCommentItem
import com.nongyu.appplus.explore.model.ExploreCommentRaw
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExploreCommentLogicTest {

    private fun raw(id: Long, parent: Long, body: String = "c$id") = ExploreCommentRaw(
        id = id,
        postId = 1L,
        body = body,
        publishedAt = "2026-12-19T12:00:00Z",
        parentReplyId = parent,
        likeCount = 0,
        likedByMe = false,
    )

    @Test
    fun flatten_assignsFloorsAndReplyLabels() {
        // 后端按发布时间升序平铺：1 楼（根）→ 2 楼（回复 1 楼）→ 3 楼（回复 2 楼）
        val result = ExploreCommentLogic.flatten(
            listOf(raw(1, 0), raw(2, 1), raw(3, 2)),
        )

        assertEquals(listOf(1, 2, 3), result.map { it.floor })
        assertEquals(listOf(1, 2, 3), result.map { it.depth })
        assertNull(result[0].replyToFloor)
        assertEquals(1, result[1].replyToFloor)
        assertEquals(2, result[2].replyToFloor)
        assertEquals(null, ExploreCommentLogic.replyLabel(result[0]))
        assertEquals("回复 @1楼", ExploreCommentLogic.replyLabel(result[1]))
        assertEquals("回复 @2楼", ExploreCommentLogic.replyLabel(result[2]))
    }

    @Test
    fun flatten_capsIndentDepthAtThreeButKeepsReplyLabel() {
        // 5 层链：深度应封顶 3，但回复标签仍指向真实父楼层。
        val result = ExploreCommentLogic.flatten(
            listOf(raw(1, 0), raw(2, 1), raw(3, 2), raw(4, 3), raw(5, 4)),
        )

        assertEquals(listOf(1, 2, 3, 3, 3), result.map { it.depth })
        // 5 楼的父是 4 楼 → 仍显示「回复 @4楼」，不因压平而丢层级信息。
        assertEquals("回复 @4楼", ExploreCommentLogic.replyLabel(result[4]))
        assertEquals(5, result[4].floor)
    }

    @Test
    fun flatten_deletedParentFallsBackToRoot() {
        // 父评论 99 已软删/不在返回列表：子评论按一级处理，不显示悬空回复标签。
        val result = ExploreCommentLogic.flatten(listOf(raw(7, 99)))

        assertEquals(1, result[0].floor)
        assertEquals(1, result[0].depth)
        assertNull(result[0].replyToFloor)
    }

    @Test
    fun flatten_keepsLikeStatePerComment() {
        val liked = ExploreCommentRaw(
            id = 8, postId = 1L, body = "赞", publishedAt = "2026-12-19T12:00:00Z",
            parentReplyId = 0, likeCount = 7, likedByMe = true,
        )
        val result = ExploreCommentLogic.flatten(listOf(liked))

        assertEquals(7, result[0].likeCount)
        assertEquals(true, result[0].likedByMe)
    }

    @Test
    fun flatten_handlesEmptyList() {
        assertEquals(emptyList<ExploreCommentItem>(), ExploreCommentLogic.flatten(emptyList()))
    }
}
