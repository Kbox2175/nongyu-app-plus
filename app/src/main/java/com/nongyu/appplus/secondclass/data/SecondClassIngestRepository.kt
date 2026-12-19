package com.nongyu.appplus.secondclass.data

import com.nongyu.appplus.net.api.FeedApi
import com.nongyu.appplus.net.core.NongyuLogger
import com.nongyu.appplus.net.model.FeedRefreshHintDto
import com.nongyu.appplus.net.model.FeedSubmitActivitiesRequest
import com.nongyu.appplus.net.model.NetJson
import com.nongyu.appplus.net.model.SecondClassRecipeDto
import com.nongyu.appplus.secondclass.logic.PuEnvelope
import com.nongyu.appplus.secondclass.logic.PuTokenExpiredException
import com.nongyu.appplus.secondclass.logic.SecondClassIngestMapper
import com.nongyu.appplus.secondclass.logic.SecondClassRecipeFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * 二课回灌（把客户端抓到的二课活动送进内容流）的发送端。
 *
 * ## 两个入口
 * - [ingestFromRefresh]：探索页 `GET /feed` 首屏响应带 `refresh` 时，
 *   按 `recipe` 抓 `actList`，再用 `ingestToken` 调 `POST /feed/secondclass/activities`；
 * - [ingestDetail]：活动详情走 `actDetail` 的 `cache_miss` 拿到 `ingestToken` 后，
 *   调 `POST /feed/secondclass/activities/{sourceId}/detail` 局部补全。
 *
 * ## 回灌是增强功能
 * 任何一步失败都只记日志、不抛异常、不影响页面展示；票据一次性，
 * 后端按 `last_offer_at` 节流，失败后等待下次 `/feed` 重新下发即可。
 */
class SecondClassIngestRepository(
    private val feedApi: FeedApi,
    private val logger: NongyuLogger = NongyuLogger.Noop,
) {

    /** 探索页首屏触发的列表回灌；返回是否提交成功。 */
    suspend fun ingestFromRefresh(refresh: FeedRefreshHintDto): Boolean = withContext(Dispatchers.IO) {
        val token = refresh.ingestToken?.takeIf { it.isNotBlank() }
            ?: return@withContext false
        val recipe = runCatching {
            refresh.recipe?.let {
                NetJson.instance.decodeFromJsonElement(SecondClassRecipeDto.serializer(), it)
            }
        }.getOrNull() ?: return@withContext false

        val payload = runCatching { fetchPayload(recipe) }.getOrElse { e ->
            logger.log(
                NongyuLogger.Level.WARN,
                "二课回灌取数失败：${e.message ?: e::class.simpleName ?: "未知"}",
                null,
            )
            return@withContext false
        }
        submitActivities(token, payload)
    }

    /**
     * 「立刻刷新二课」：走 `GET /school/secondclass/cache/actList`。
     *
     * 命中缓存 → 提示数据已是最新；cache_miss → load 内部已按配方抓取并回灌内容流，
     * 这里只把结果翻成用户可读文案（调用方负责 toast）。
     */
    suspend fun refreshSecondClass(
        cacheRepo: SecondClassCacheRepository,
        tokenHeld: Boolean,
    ): String =
        withContext(Dispatchers.IO) {
            if (!tokenHeld) {
                return@withContext "需先登录 i川农，请点上方「登录爱川农」"
            }
            when (val loaded = cacheRepo.load(
                dataType = com.nongyu.appplus.net.model.SecondClassDataType.ACT_LIST,
                tokenHeld = true,
                formFields = mapOf("page" to "1", "sortType" to "2"),
                skipSubmit = false,
            )) {
                is SecondClassCacheRepository.Loaded.Hit ->
                    if (loaded.ingestToken.isNullOrBlank()) {
                        "二课缓存已是最新"
                    } else {
                        "已刷新二课数据并回灌内容流"
                    }

                is SecondClassCacheRepository.Loaded.Miss -> "刷新二课失败：${loaded.reason}"
            }
        }

    /** 提交列表回灌数据；返回是否提交成功。 */
    suspend fun submitActivities(ingestToken: String, payload: JsonElement?): Boolean =
        withContext(Dispatchers.IO) {
            val activities = SecondClassIngestMapper.activities(payload)
            if (activities.isEmpty()) {
                logger.log(NongyuLogger.Level.INFO, "二课回灌列表为空，跳过提交", null)
                return@withContext false
            }
            val resp = runCatching {
                feedApi.submitSecondclassActivities(
                    FeedSubmitActivitiesRequest(ingestToken = ingestToken, activities = activities),
                )
            }.getOrNull()
            val ok = resp?.isSuccessful == true
            val result = resp?.body()
            logger.log(
                NongyuLogger.Level.INFO,
                if (ok) {
                    "二课回灌提交成功：accepted=${result?.accepted ?: 0} " +
                        "duplicated=${result?.duplicated ?: 0} skipped=${result?.skipped ?: 0}"
                } else {
                    "二课回灌提交失败：HTTP ${resp?.code() ?: "无响应"}"
                },
                null,
            )
            ok
        }

    /** 详情补全回灌；返回是否提交成功。 */
    suspend fun ingestDetail(
        actId: String,
        ingestToken: String,
        payload: JsonElement?,
    ): Boolean = withContext(Dispatchers.IO) {
        val token = ingestToken.takeIf { it.isNotBlank() } ?: return@withContext false
        val req = SecondClassIngestMapper.detail(actId, payload) ?: return@withContext false
        val resp = runCatching {
            feedApi.submitSecondclassActivityDetail(actId, token, req)
        }.getOrNull()
        val ok = resp?.isSuccessful == true
        logger.log(
            NongyuLogger.Level.INFO,
            if (ok) "二课详情回灌成功：actId=$actId" else "二课详情回灌失败：actId=$actId HTTP ${resp?.code() ?: "无响应"}",
            null,
        )
        ok
    }

    /** 照配方抓一次上游数据并剥出业务 payload。 */
    private fun fetchPayload(recipe: SecondClassRecipeDto): JsonElement {
        val url = recipe.url?.takeIf { it.isNotBlank() } ?: error("配方缺少 url")
        val headers = recipe.headers.orEmpty().mapNotNull { h ->
            val name = h.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            SecondClassRecipeFetcher.HeaderPair(name, h.value.orEmpty())
        }
        val raw = SecondClassRecipeFetcher.fetch(
            address = url,
            method = recipe.method,
            contentType = recipe.contentType,
            headers = headers,
            // actList 配方参数全部 optional；客户端补上分页与时间排序（与实测首选一致）。
            formFields = mapOf("page" to "1", "sortType" to "2"),
        )
        return try {
            PuEnvelope.payloadOf(raw)
        } catch (e: PuTokenExpiredException) {
            PuLoginDialogScheduler.request(PuLoginTrigger.TOKEN_EXPIRED)
            throw e
        }
    }
}
