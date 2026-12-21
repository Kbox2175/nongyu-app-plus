package com.nongyu.appplus.explore.model

/**
 * 探索页内容分类（与后端 `feed.SourceType` 协议一一对应）。
 */
enum class ExploreCategory(val label: String, val wireSource: String?) {
    ALL("全部", null),
    POST("帖子", "post"),
    NOTICE("通知", "announcement"),
    SECOND_CLASS("二课", "secondclass_post"),
    ACTIVITY("活动", "activity"),
}

/**
 * 探索页排序模式（与后端 `GET /feed?sort=` 协议一一对应）。
 */
enum class ExploreSortMode(val label: String, val wireCode: String) {
    RECOMMEND("智能推荐", "recommend"),
    LATEST("最新发布", "latest"),
    HOT("热度最高", "hot"),
}

/**
 * 探索页查询条件（纯 JVM 模型）。
 */
data class ExploreQueryState(
    val category: ExploreCategory = ExploreCategory.ALL,
    val sort: ExploreSortMode = ExploreSortMode.RECOMMEND,
    val onlyPinned: Boolean = false,
    val searchQuery: String = "",
) {
    val activeFilterCount: Int
        get() = (if (category != ExploreCategory.ALL) 1 else 0) +
            (if (sort != ExploreSortMode.RECOMMEND) 1 else 0) +
            (if (onlyPinned) 1 else 0)
}

/**
 * 单张探索卡片的数据模型（纯数据，无 Android / Compose 依赖）。
 */
data class ExploreCardItem(
    val id: String,
    val feedId: Long = 0L,
    /**
     * 上游来源 id（`FeedItemDto.sourceId`）。
     *
     * 二课卡片的 `sourceId` 就是上游活动 id（`actId`），点击时用它跳转活动详情页；
     * 其它来源（帖子/通知/活动）的 id 语义各自不同，目前只用于二课。
     */
    val sourceId: Long = 0L,
    /**
     * 帖子 id（仅帖子卡片非 0）。
     *
     * 内容流卡片的 post id 在 `FeedItemDto.sourceId`，而「我的帖子」等直接来自
     * 帖子列表的卡片在 `PostDto.id`，两种来源分别写入本字段，点击时统一用它跳详情。
     */
    val postId: Long = 0L,
    val category: ExploreCategory,
    val badgeText: String,
    val title: String,
    val body: String,
    val metaLeft: String,
    val metaRight: String,
    val pinned: Boolean = false,
    /** 封面色板提示（仅用于区分卡片视觉层次，无网络图片时提供顶部色条或留空）。 */
    val hasCoverBand: Boolean = false,
    /** 默认地图轮廓上的归一化锚点 [0f..1f]（异步排版尚未就绪时作为雷达落点）。 */
    val fallbackMapX: Float = 0.5f,
    val fallbackMapY: Float = 0.45f,
    /** 帖子审核状态（仅「我的帖子」有值）：pending 待审 / rejected 驳回 / published 正常。 */
    val reviewStatus: String? = null,
    /** 驳回原因（后端 moderationReason，可空）。 */
    val moderationReason: String? = null,
    /** 帖子互动计数（非空时卡片底栏用 XML 矢量图标渲染，不再拼接 emoji 字符串）。 */
    val likeCount: Int? = null,
    val replyCount: Int? = null,
    val favoriteCount: Int? = null,
)

/**
 * 发帖板块（与后端 `content.Board` 枚举一一对应）。
 */
enum class ExplorePostBoard(val wireCode: String, val label: String) {
    COURTYARD("courtyard", "校园广场"),
    COURSE_REVIEW("course_review", "课程评价"),
    TEACHER_REVIEW("teacher_review", "教师评价"),
    FEEDBACK("feedback", "建议反馈"),
}

/**
 * 探索页数据加载状态。
 */
data class ExploreFeedSnapshot(
    val items: List<ExploreCardItem> = emptyList(),
    val nextCursor: String? = null,
    val hasMore: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    /** 首屏响应里后端下发的刷新提示（配方 + 回灌票据）；只在「无条件第一页且数据过期」时非空。 */
    val refreshHint: com.nongyu.appplus.net.model.FeedRefreshHintDto? = null,
)
