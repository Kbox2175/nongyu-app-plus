package com.nongyu.appplus.explore.model

/**
 * 探索页帖子互动域的纯 JVM 模型（无 Android / Compose 依赖）。
 *
 * 数据来源是后端 `internal/content/post/` 的详情端点；这些模型是
 * `PostDetailDto` / `PostReplyDto` 经 [com.nongyu.appplus.explore.logic.ExploreCommentLogic]
 * 处理后的展示态，UI 只认这些模型，不直接摸 DTO。
 */

/**
 * 一条评论的**原始**结构（与后端 `replyView` 一对一，未经楼层/缩进加工）。
 *
 * 作者匿名：后端不下发作者标识，展示时用楼层号区分「回复 @N楼」。
 */
data class ExploreCommentRaw(
    val id: Long,
    val postId: Long,
    val body: String,
    /** RFC3339 字符串。 */
    val publishedAt: String,
    /** 父评论 id；0 表示一级评论（直接评论帖子）。 */
    val parentReplyId: Long,
    val likeCount: Int,
    val likedByMe: Boolean,
)

/**
 * 一条评论的**展示**结构：在 [ExploreCommentRaw] 基础上补楼层、缩进深度与回复标签。
 *
 * 层级策略（维护者 2026-12-19 定）：数据层不限制深度，UI 用扁平列表 +
 * 「回复 @N楼」标签；缩进封顶 3 层后压平（见 ExploreCommentLogic.MAX_INDENT_DEPTH）。
 */
data class ExploreCommentItem(
    val id: Long,
    val postId: Long,
    val body: String,
    val publishedAt: String,
    val parentReplyId: Long,
    val likeCount: Int,
    val likedByMe: Boolean,
    /** 1-based 楼层，按后端 publishedAt 升序依次编号。 */
    val floor: Int,
    /** 缩进层级，从 1 开始，封顶 3（更深的评论仍可回复，但视觉上压平）。 */
    val depth: Int,
    /** 回复目标楼层；一级评论为 null。父评论已删/不在列表时也为 null。 */
    val replyToFloor: Int?,
)

/** 帖子详情 + 扁平评论列表的展示态。 */
data class ExplorePostDetailState(
    val postId: Long,
    val title: String,
    val body: String,
    val likeCount: Int,
    val favoriteCount: Int,
    val replyCount: Int,
    val likedByMe: Boolean,
    val favoritedByMe: Boolean,
    val comments: List<ExploreCommentItem>,
)
