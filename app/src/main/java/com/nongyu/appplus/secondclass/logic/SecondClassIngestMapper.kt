package com.nongyu.appplus.secondclass.logic

import com.nongyu.appplus.net.model.FeedActivityDetailRequest
import com.nongyu.appplus.net.model.FeedActivityInput
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 把二课上游 payload 映射成内容流回灌请求体（纯 JVM 可测）。
 *
 * 字段一一对应后端 `feed.ActivityInput` / `feed.ActivityDetailInput`：
 * 列表只搬结构化的活动字段，详情只带详情独有的字段（正文、报名时间、学时、状态）。
 * 不做任何兼容猜测——上游缺字段就留空，由后端决定是否跳过该条。
 */
object SecondClassIngestMapper {

    /** 列表 payload（`actList` 的 content 数组）→ 回灌活动列表。 */
    fun activities(payload: JsonElement?): List<FeedActivityInput> {
        val arr = payload as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj.str("id") ?: return@mapNotNull null
            val title = obj.str("title") ?: return@mapNotNull null
            FeedActivityInput(
                id = id,
                title = title,
                description = obj.str("description").orEmpty(),
                logo = obj.str("logo").orEmpty(),
                addr = obj.str("addr").orEmpty(),
                signupStartTime = obj.str("signupStartTime").orEmpty(),
                signupEndTime = obj.str("signupEndTime").orEmpty(),
                startTime = obj.str("startTime").orEmpty(),
                endTime = obj.str("endTime").orEmpty(),
                realPeriod = obj.str("realPeriod").orEmpty(),
                statusName = obj.str("statusName").orEmpty(),
                typeName = obj.str("typeName").orEmpty(),
                tagNames = obj.strList("tagNames"),
                allowCollegeNames = obj.strList("allowCollegeNames"),
                allowClassNames = obj.strList("allowClassNames"),
                groupName = obj.str("groupName").orEmpty(),
                gid = obj.str("gid").orEmpty(),
            )
        }
    }

    /**
     * 详情 payload（`actDetail` 的 content 对象）→ 详情补全请求。
     *
     * `realPeriod` 在上游详情里是数字（如 `0.00`），按原样透传；
     * 缺失时给 `0`，后端把它当数字解析。
     */
    fun detail(
        actId: String,
        payload: JsonElement?,
    ): FeedActivityDetailRequest? {
        val obj = payload as? JsonObject ?: return null
        val id = actId.takeIf { it.isNotBlank() } ?: obj.str("id") ?: return null
        // 详情侧 realPeriod 实测是数字（0.00）；上游若给字符串也转成数字，后端按 json.Number 收。
        val realPeriod = when (val el = obj["realPeriod"]) {
            null, is JsonNull -> JsonPrimitive(0)
            is JsonPrimitive -> JsonPrimitive(el.content.toDoubleOrNull() ?: 0.0)
            else -> JsonPrimitive(0)
        }
        return FeedActivityDetailRequest(
            id = id,
            description = obj.str("description").orEmpty(),
            signupStartTime = obj.str("signupStartTime").orEmpty(),
            signupEndTime = obj.str("signupEndTime").orEmpty(),
            realPeriod = realPeriod,
            statusName = obj.str("statusName").orEmpty(),
        )
    }

    private fun JsonObject.str(key: String): String? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        return (el as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
    }

    private fun JsonObject.strList(key: String): List<String> {
        val arr = this[key] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            when (el) {
                is JsonPrimitive -> el.content.takeIf { it.isNotBlank() }
                is JsonObject -> (el.str("name") ?: el.str("tagName"))?.takeIf { it.isNotBlank() }
                else -> null
            }
        }
    }
}
