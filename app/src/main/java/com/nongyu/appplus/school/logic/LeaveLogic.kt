package com.nongyu.appplus.school.logic

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 学工「请假申请」纯逻辑工具（无 Android / Compose 依赖）。
 */
object LeaveLogic {

    /** 解析逗号分隔的 `reportBackWay`（如 `"1,4,3,2"`）。 */
    fun parseReportBackWays(raw: String?): List<Int> =
        raw.orEmpty()
            .split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .distinct()

    /** 构造 `PUT /school/xsgz/leave/apply` 请求体（对齐后端文档 §二.4）。 */
    fun buildApplyPayload(
        beginTime: String,
        endTime: String,
        reason: String,
        isOut: Boolean,
        isLeaveCity: Boolean,
        beginYear: Int,
        endYear: Int,
        termNo: Int,
        attachmentGroupUuid: String = "",
        handleType: String = "XS01",
    ): JsonObject = buildJsonObject {
        put("handleType", handleType)
        put("leaveInfoReqDto", buildJsonObject {
            put("beginYear", beginYear)
            put("endYear", endYear)
            put("termNo", termNo)
            put("leaveBeginTime", beginTime.trim())
            put("leaveEndTime", endTime.trim())
            put("leaveReason", reason.trim())
            put("isOut", if (isOut) 1 else 0)
            put("isLeaveCity", if (isLeaveCity) 1 else 0)
            put("attachmentGroupUuid", attachmentGroupUuid.trim())
            put("flowCurrNodeOperateRole", handleType)
            put("uuid", "")
            put("oldLeaveUuid", "")
        })
        put("leaveOutInfoReqDto", JsonNull)
    }

    /** 构造 `PUT /school/xsgz/leave/cancel` 请求体。 */
    fun buildCancelPayload(uuid: String): JsonObject = buildJsonObject {
        put("uuid", uuid.trim())
    }

    /** 构造 `PUT /school/xsgz/leave/report-back` 请求体。 */
    fun buildReportBackPayload(
        uuid: String,
        reportBackWay: Int,
        reportBackTime: String,
        remark: String = "",
    ): JsonObject = buildJsonObject {
        put("uuid", uuid.trim())
        put("reportBackWay", reportBackWay)
        put("reportBackTime", reportBackTime.trim())
        if (remark.isNotBlank()) put("remark", remark.trim())
    }

    /** 安全从 JsonObject 提取字符串字段（用于渲染动态字段的假条详情）。 */
    fun stringOf(obj: JsonObject?, key: String): String? {
        val elem = obj?.get(key) as? JsonPrimitive ?: return null
        if (elem.isString) return elem.content.takeIf { it.isNotBlank() && it != "null" }
        return elem.content.takeIf { it.isNotBlank() && it != "null" }
    }

    /** 把后端错误码映射为可读提示文案。 */
    fun formatErrorMessage(code: String?, serverMessage: String?, httpCode: Int? = null): String =
        when (code) {
            "school_auth_required" -> "学校登录态已失效，请重新完成学校统一身份认证登录"
            "request_rejected" -> serverMessage?.takeIf { it.isNotBlank() } ?: "学工系统拒绝了本次请求"
            "invalid_params" -> serverMessage?.takeIf { it.isNotBlank() } ?: "请假参数不完整或格式有误"
            "payload_too_large" -> "附件或请求体过大（附件上限 20 MiB）"
            "upstream_error" -> "学工系统暂时不可达，请稍后重试"
            "unauthorized" -> "登录状态已失效，请重新登录"
            else -> serverMessage?.takeIf { it.isNotBlank() }
                ?: httpCode?.let { "请求失败（HTTP $it）" }
                ?: "网络异常，请稍后重试"
        }
}
