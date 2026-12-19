package com.nongyu.appplus.secondclass.data

import android.content.Context
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.SecondClassH5EntryDto
import com.nongyu.appplus.secondclass.logic.SecondClassRecipeFetcher
import com.nongyu.appplus.secondclass.logic.SecondClassWriteGateway
import com.nongyu.appplus.secondclass.logic.SecondClassWriteGateway.WriteOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 第二课堂写配方执行器与 H5 入口数据源（零 mock）。
 *
 * 1. 通过 `GET /school/secondclass/recipe/:recipeId` 取配方，填入 `client_local` 参数，
 *    经 [SecondClassRecipeFetcher] 执行真实请求。
 * 2. 通过 `GET /school/secondclass/h5-entries` 取带 PU token 的 H5 入口清单。
 * 3. 上游返回 `code == 5` 或 HTTP 401/403 时，统一触发 [PuLoginDialogScheduler.request]。
 */
class SecondClassWriteRepository(
    private val context: Context,
) : SecondClassWriteGateway {

    sealed interface H5EntriesResult {
        data class Ok(val entries: List<SecondClassH5EntryDto>) : H5EntriesResult
        data class Error(val message: String) : H5EntriesResult
    }

    suspend fun fetchH5Entries(): H5EntriesResult = withContext(Dispatchers.IO) {
        runCatching {
            val api = NetHolder.secondClass(context.applicationContext)
            val resp = api.h5Entries()
            if (!resp.isSuccessful) {
                return@withContext H5EntriesResult.Error("获取 H5 入口失败（HTTP ${resp.code()}）")
            }
            H5EntriesResult.Ok(resp.body()?.entries.orEmpty())
        }.getOrElse { e ->
            if (e is CancellationException) throw e
            H5EntriesResult.Error("获取 H5 入口失败：${e.message ?: "网络异常"}")
        }
    }

    override suspend fun signInOrOut(actId: String, qrCodeTimestamp: String?): WriteOutcome {
        val recipeId = if (qrCodeTimestamp.isNullOrBlank()) {
            "secondclass.activity.signInOrOut"
        } else {
            "secondclass.activity.signInOrOutByQrCode"
        }
        val fields = buildMap {
            put("actId", actId)
            put("activityId", actId)
            if (!qrCodeTimestamp.isNullOrBlank()) {
                put("qrCodeTimestamp", qrCodeTimestamp)
            }
        }
        return executeWriteRecipe(recipeId, fields)
    }

    override suspend fun toggleCollect(actId: String, collect: Boolean): WriteOutcome =
        executeWriteRecipe(
            recipeId = "secondclass.collect.update",
            clientFields = mapOf(
                "actId" to actId,
                "activityId" to actId,
                "collect" to if (collect) "1" else "0",
            ),
        )

    override suspend fun removeAllCollects(): WriteOutcome =
        executeWriteRecipe(recipeId = "secondclass.collect.removeAll")

    override suspend fun submitEval(actId: String, score: Int, content: String): WriteOutcome =
        executeWriteRecipe(
            recipeId = "secondclass.eval.add",
            clientFields = mapOf(
                "actId" to actId,
                "activityId" to actId,
                "score" to score.toString(),
                "content" to content,
            ),
        )

    override suspend fun toggleSignUp(
        actId: String,
        signUp: Boolean,
        memberId: String,
    ): WriteOutcome {
        if (actId.isBlank() || memberId.isBlank()) {
            return WriteOutcome.Failure("缺少活动 id 或用户 PU uid")
        }
        val recipeId = if (signUp) {
            "secondclass.activity.signUp"
        } else {
            "secondclass.activity.cancelSignUp"
        }
        return executeWriteRecipe(
            recipeId = recipeId,
            clientFields = mapOf(
                "actId" to actId,
                "memberId" to memberId,
                "validCode" to if (signUp) "38" else "39",
                "gpsCode" to "",
                "status" to if (signUp) "1" else "2",
            ),
        )
    }

    override suspend fun submitApplyCredit(
        title: String,
        categoryId: String,
        description: String,
    ): WriteOutcome =
        WriteOutcome.BackendPending(
            featureName = "自建学分申请",
            missingDetail = "该能力由 H5 页面承载，请从二课入口直接打开 WebView 提交",
        )

    override suspend fun exportReportCard(): WriteOutcome =
        WriteOutcome.BackendPending(
            featureName = "成绩单导出",
            missingDetail = "后端暂未提供 PDF 导出接口，可先使用「成绩单预览 / 设置」",
        )

    override suspend fun submitCreditAppeal(recordId: String, reason: String): WriteOutcome =
        WriteOutcome.BackendPending(
            featureName = "学时/积分申诉",
            missingDetail = "该能力由 H5 页面承载，请从二课入口直接打开 WebView 提交",
        )

    private suspend fun executeWriteRecipe(
        recipeId: String,
        clientFields: Map<String, String> = emptyMap(),
    ): WriteOutcome = withContext(Dispatchers.IO) {
        runCatching {
            val api = NetHolder.secondClass(context.applicationContext)
            val recipeResp = api.recipe(recipeId)
            if (!recipeResp.isSuccessful) {
                return@withContext WriteOutcome.Failure("获取配方失败（HTTP ${recipeResp.code()}）")
            }
            val recipe = recipeResp.body()
                ?: return@withContext WriteOutcome.Failure("配方响应为空")
            val address = recipe.url?.takeIf { it.isNotBlank() }
                ?: return@withContext WriteOutcome.Failure("配方缺少目标地址")

            val headers = recipe.headers.orEmpty().mapNotNull { h ->
                val name = h.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                SecondClassRecipeFetcher.HeaderPair(name, h.value.orEmpty())
            }
            val raw = SecondClassRecipeFetcher.fetch(
                address = address,
                method = recipe.method,
                contentType = recipe.contentType,
                headers = headers,
                formFields = clientFields,
            )

            val obj = runCatching {
                Json.parseToJsonElement(raw) as? JsonObject
            }.getOrNull() ?: return@withContext WriteOutcome.Success("操作已提交")

            val code = (obj["code"] as? JsonPrimitive)?.contentOrNull?.trim()
            val msg = (obj["message"] as? JsonPrimitive)?.contentOrNull?.trim()
                ?: (obj["msg"] as? JsonPrimitive)?.contentOrNull?.trim()
                ?: ""

            when (code) {
                "5" -> {
                    PuLoginDialogScheduler.request(PuLoginTrigger.TOKEN_EXPIRED)
                    WriteOutcome.Failure("i川农登录已过期，请重新登录")
                }
                "0", null -> WriteOutcome.Success(msg.ifBlank { "操作成功" })
                else -> WriteOutcome.Failure(msg.ifBlank { "操作失败（错误码 $code）" })
            }
        }.getOrElse { e ->
            if (e is CancellationException) throw e
            val msg = e.message.orEmpty()
            if (msg.contains("HTTP 401") || msg.contains("HTTP 403")) {
                PuLoginDialogScheduler.request(PuLoginTrigger.TOKEN_EXPIRED)
            }
            WriteOutcome.Failure(msg.ifBlank { "二课写操作失败" })
        }
    }
}
