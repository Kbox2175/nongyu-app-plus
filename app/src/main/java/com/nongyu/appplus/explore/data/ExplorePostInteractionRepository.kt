package com.nongyu.appplus.explore.data

import android.content.Context
import com.nongyu.appplus.explore.logic.ExploreCommentLogic
import com.nongyu.appplus.explore.model.ExploreCommentRaw
import com.nongyu.appplus.explore.model.ExplorePostDetailState
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.CreateReplyRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 帖子互动真实数据源：详情、点赞、收藏、评论（含多级回复）。
 *
 * 契约一律按后端 `internal/content/post/handler.go` 现行形状一对一实现，
 * 不写 mock、不做多形状兼容。所有端点都需 Bearer（NetHolder 统一挂会话）。
 *
 * ## 关于 postId 的来源
 * 探索卡片 [com.nongyu.appplus.explore.model.ExploreCardItem] 的 `sourceId`
 * 就是后端 `FeedItemDto.sourceId`；对 `sourceType=post` 的卡片，它就是帖子 id
 * （后端 feed.SyncPost 用 post.ID 作 SourceID）。`feedId` 是内容流条目 id，
 * 只用于点击/互动埋点，**不能**当帖子 id 调详情。
 */
object ExplorePostInteractionRepository {

    /** 加载帖子详情并把评论平铺成展示态。 */
    suspend fun loadDetail(context: Context, postId: Long): Result<ExplorePostDetailState> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(postId > 0) { "帖子 id 非法" }
                val resp = NetHolder.posts(context.applicationContext).detail(postId)
                if (!resp.isSuccessful) error("加载帖子详情失败：HTTP ${resp.code()}")
                val body = resp.body() ?: error("加载帖子详情失败：响应体为空")
                val post = body.data ?: error("加载帖子详情失败：无帖子数据")
                val rawComments = (body.replies.orEmpty()).mapNotNull { reply ->
                    val id = reply.id ?: return@mapNotNull null
                    ExploreCommentRaw(
                        id = id,
                        postId = reply.postId ?: postId,
                        body = reply.body.orEmpty(),
                        publishedAt = reply.publishedAt.orEmpty(),
                        parentReplyId = reply.parentReplyId ?: 0L,
                        likeCount = reply.likeCount,
                        likedByMe = reply.likedByMe == true,
                    )
                }
                ExplorePostDetailState(
                    postId = post.id ?: postId,
                    title = post.title.orEmpty(),
                    body = post.body.orEmpty(),
                    likeCount = post.likeCount,
                    favoriteCount = post.favoriteCount,
                    replyCount = post.replyCount,
                    likedByMe = post.likedByMe == true,
                    favoritedByMe = post.favoritedByMe == true,
                    comments = ExploreCommentLogic.flatten(rawComments),
                )
            }
        }

    /** 点赞 / 取消点赞帖子。 */
    suspend fun setPostLike(context: Context, postId: Long, add: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val api = NetHolder.posts(context.applicationContext)
                val resp = if (add) api.like(postId) else api.unlike(postId)
                if (!resp.isSuccessful) error("操作点赞失败：HTTP ${resp.code()}")
            }
        }

    /** 收藏 / 取消收藏帖子。 */
    suspend fun setPostFavorite(context: Context, postId: Long, add: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val api = NetHolder.posts(context.applicationContext)
                val resp = if (add) api.favorite(postId) else api.unfavorite(postId)
                if (!resp.isSuccessful) error("操作收藏失败：HTTP ${resp.code()}")
            }
        }

    /**
     * 发表评论。
     *
     * @param parentReplyId 0 = 评论帖子本身（一级）；非 0 = 回复同帖某条评论（多级）。
     */
    suspend fun addComment(
        context: Context,
        postId: Long,
        body: String,
        parentReplyId: Long = 0L,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(body.isNotBlank()) { "评论内容不能为空" }
            val req = CreateReplyRequest(
                body = body.trim(),
                parentReplyId = parentReplyId.takeIf { it > 0 },
            )
            val resp = NetHolder.posts(context.applicationContext).reply(postId, req)
            if (!resp.isSuccessful) error("发表评论失败：HTTP ${resp.code()}")
        }
    }

    /** 点赞 / 取消点赞某条评论（多级评论同样可点赞）。 */
    suspend fun setCommentLike(
        context: Context,
        postId: Long,
        replyId: Long,
        add: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val api = NetHolder.posts(context.applicationContext)
            val resp = if (add) api.likeReply(postId, replyId) else api.unlikeReply(postId, replyId)
            if (!resp.isSuccessful) error("操作评论点赞失败：HTTP ${resp.code()}")
        }
    }
}
