package com.nongyu.appplus.explore.data

import android.content.Context
import com.nongyu.appplus.explore.logic.ExploreWaterfallLogic
import com.nongyu.appplus.explore.model.ExploreCardItem
import com.nongyu.appplus.explore.model.ExploreCategory
import com.nongyu.appplus.explore.model.ExploreFeedSnapshot
import com.nongyu.appplus.explore.model.ExploreQueryState
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.FeedItemDto
import com.nongyu.appplus.net.model.FeedItemRefRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 探索页真实数据源仓库：对接后端统一内容流 `GET /feed`（帖子、通知、二课活动统一重排，不写 mock 兜底）。
 */
object ExploreRepository {

    suspend fun load(
        context: Context,
        queryState: ExploreQueryState = ExploreQueryState(),
        cursor: String? = null,
    ): ExploreFeedSnapshot = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val qTrimmed = queryState.searchQuery.trim().takeIf { it.isNotEmpty() }
        val feedResp = runCatching {
            NetHolder.feed(appCtx).list(
                source = queryState.category.wireSource,
                pinned = if (queryState.onlyPinned) true else null,
                query = qTrimmed,
                sort = queryState.sort.wireCode,
                cursor = cursor,
                limit = 20,
            )
        }.getOrNull()

        if (feedResp != null && feedResp.isSuccessful) {
            val body = feedResp.body()
            val showAds = com.nongyu.appplus.settings.data.SettingsStore(appCtx)
                .read()
                .showPersonalizedAds
            val items = body?.items.orEmpty()
                .filter { dto -> showAds || !dto.sponsored }
                .mapIndexed { idx, dto ->
                    mapFeedItem(dto, idx)
                }
            return@withContext ExploreFeedSnapshot(
                items = items,
                nextCursor = body?.next?.takeIf { it.isNotBlank() },
                hasMore = body?.hasMore ?: false,
                isLoading = false,
                isLoadingMore = false,
                errorMessage = null,
                refreshHint = body?.refresh,
            )
        }

        ExploreFeedSnapshot(
            items = emptyList(),
            nextCursor = null,
            hasMore = false,
            isLoading = false,
            isLoadingMore = false,
            errorMessage = "暂时无法连接到校园服务，请检查网络后重试",
        )
    }

    /**
     * 上报一次内容流点击信号。`userProfilingEnabled` 关闭时完全不上报。
     * 失败静默（信号上报是旁路，不影响浏览）。
     */
    suspend fun recordClick(context: Context, itemId: Long) {
        if (itemId <= 0L) return
        val appCtx = context.applicationContext
        if (!com.nongyu.appplus.settings.data.SettingsStore(appCtx).read().userProfilingEnabled) return
        withContext(Dispatchers.IO) {
            runCatching { NetHolder.feed(appCtx).recordClick(FeedItemRefRequest(itemId)) }
        }
    }

    /**
     * 上报一次内容流互动信号（如打开二课活动详情）。`userProfilingEnabled` 关闭时完全不上报。
     */
    suspend fun recordEngage(context: Context, itemId: Long) {
        if (itemId <= 0L) return
        val appCtx = context.applicationContext
        if (!com.nongyu.appplus.settings.data.SettingsStore(appCtx).read().userProfilingEnabled) return
        withContext(Dispatchers.IO) {
            runCatching { NetHolder.feed(appCtx).recordEngage(FeedItemRefRequest(itemId)) }
        }
    }

    private fun mapFeedItem(dto: FeedItemDto, idx: Int): ExploreCardItem {
        val (ax, ay) = ExploreWaterfallLogic.deterministicMapAnchor(idx)
        val (category, defaultBadge, metaLeft) = when (dto.sourceType) {
            "announcement" -> Triple(
                ExploreCategory.NOTICE,
                if (dto.pinned) "置顶通知" else "校园通知",
                "官方通知",
            )
            "secondclass_post" -> Triple(
                ExploreCategory.SECOND_CLASS,
                "第二课堂",
                "二课活动",
            )
            "activity" -> Triple(
                ExploreCategory.ACTIVITY,
                "校园活动",
                "农屿活动",
            )
            else -> Triple(
                ExploreCategory.POST,
                if (dto.pinned) "置顶动态" else "校园动态",
                "",
            )
        }
        val isPost = dto.sourceType != "announcement" &&
            dto.sourceType != "secondclass_post" &&
            dto.sourceType != "activity"
        return ExploreCardItem(
            id = "feed_${dto.id}",
            feedId = dto.id,
            sourceId = dto.sourceId,
            postId = if (dto.sourceType == "post") dto.sourceId else 0L,
            category = category,
            badgeText = defaultBadge,
            title = dto.title.ifBlank { "校园动态" },
            body = dto.summary?.trim().orEmpty(),
            metaLeft = metaLeft,
            metaRight = dto.feedAt.take(10),
            pinned = dto.pinned,
            hasCoverBand = !dto.coverUrl.isNullOrBlank() || dto.pinned || (idx % 3 == 0),
            fallbackMapX = ax,
            fallbackMapY = ay,
            likeCount = if (isPost) dto.likeCount else null,
            replyCount = if (isPost) dto.replyCount else null,
        )
    }
}
