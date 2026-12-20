package com.nongyu.appplus.explore.logic

import com.nongyu.appplus.explore.model.ExploreCommentItem
import com.nongyu.appplus.explore.model.ExploreCommentRaw

/**
 * 多级评论的纯 JVM 展示逻辑（无 Android / Compose 依赖）。
 *
 * 后端把评论按发布时间升序**平铺**返回（每条带 parentReplyId），不返回树。
 * 本对象负责把平铺列表加工成 UI 可直接渲染的展示列表：
 * - 楼层号：按后端返回顺序 1-based 编号（后端已按 publishedAt 升序）；
 * - 回复标签：一级评论为 null，其余为父评论的楼层号（作者匿名，只能用楼层号）；
 * - 缩进深度：沿父链上溯计数，封顶 [MAX_INDENT_DEPTH] 后压平——
 *   更深的评论仍可继续回复，但视觉上不再右移，避免树形看不懂（维护者 2026-12-19 定）。
 */
object ExploreCommentLogic {

    /** 缩进封顶层数：超过这个深度的评论与前一层同缩进，靠「回复 @N楼」区分。 */
    const val MAX_INDENT_DEPTH = 3

    /**
     * 把后端平铺的评论列表转成带楼层、缩进与回复标签的展示列表。
     *
     * 容错（展示层，不是兼容层）：父评论已软删/不在返回列表里时，子评论按一级评论
     * 处理（depth=1、replyToFloor=null）——这是后端软删评论后的自然结果，
     * 不是为「后端可能的多种形状」写兼容分支。
     */
    fun flatten(raw: List<ExploreCommentRaw>): List<ExploreCommentItem> {
        val byId = HashMap<Long, ExploreCommentRaw>(raw.size * 2)
        raw.forEach { byId[it.id] = it }

        // 楼层：按传入顺序编号（后端契约保证 publishedAt 升序）。
        val floorById = HashMap<Long, Int>(raw.size * 2)
        raw.forEachIndexed { index, c -> floorById[c.id] = index + 1 }

        // 深度缓存：沿父链上溯，带环检测（防御脏数据导致无限递归）。
        val depthCache = HashMap<Long, Int>(raw.size * 2)
        fun depthOf(id: Long, chain: MutableSet<Long>): Int {
            depthCache[id]?.let { return it }
            val c = byId[id] ?: return 1
            val parent = c.parentReplyId
            if (parent <= 0 || !byId.containsKey(parent) || !chain.add(id)) {
                return 1.also { depthCache[id] = it }
            }
            val d = (depthOf(parent, chain) + 1).coerceAtMost(MAX_INDENT_DEPTH)
            chain.remove(id)
            depthCache[id] = d
            return d
        }

        return raw.map { c ->
            val parent = c.parentReplyId
            ExploreCommentItem(
                id = c.id,
                postId = c.postId,
                body = c.body,
                publishedAt = c.publishedAt,
                parentReplyId = parent,
                likeCount = c.likeCount,
                likedByMe = c.likedByMe,
                floor = floorById.getValue(c.id),
                depth = depthOf(c.id, HashSet()),
                replyToFloor = if (parent > 0) floorById[parent] else null,
            )
        }
    }

    /**
     * 生成「回复 @N楼」标签；一级评论返回 null（UI 不显示）。
     */
    fun replyLabel(item: ExploreCommentItem): String? =
        item.replyToFloor?.let { floor -> "回复 @${floor}楼" }
}
