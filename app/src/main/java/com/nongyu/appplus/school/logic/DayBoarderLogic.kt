package com.nongyu.appplus.school.logic

import com.nongyu.appplus.net.model.DayBoarderBatchDto
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 学工「校外住宿（走读）」纯逻辑工具（无 Android / Compose 依赖）。
 */
object DayBoarderLogic {

    /** 当前批次是否允许申请（`batchApplyState == "CAN_APPLY"`）。 */
    fun isBatchOpen(batch: DayBoarderBatchDto?): Boolean =
        batch?.batchApplyState.equals("CAN_APPLY", ignoreCase = true)

    /** 申请类型展示文案（1=在外住宿，2=走读）。 */
    fun applyTypeLabel(applyType: Int): String = when (applyType) {
        1 -> "在外住宿"
        2 -> "走读"
        else -> "其他"
    }

    /** 构造 `POST /school/xsgz/day-boarder/apply` 请求体（对齐后端文档 §三.4）。 */
    fun buildApplyPayload(
        applyType: Int,
        batchUuid: String,
        flowBranchNo: Int?,
        beginDate: String,
        endDate: String,
        roomManagerName: String,
        roomManagerTel: String,
        address: String,
        guardianName: String,
        guardianTel: String,
        applicationDate: String,
        attachmentGroupUuid: String = "",
    ): JsonObject = buildJsonObject {
        put("applyType", applyType)
        put("batchUuid", batchUuid.trim())
        if (flowBranchNo != null) put("flowBranchNo", flowBranchNo)
        put("beginAndEndDate", "${beginDate.trim()}~${endDate.trim()}")
        put("roomManagerName", roomManagerName.trim())
        put("roomManagerTel", roomManagerTel.trim())
        put("address", address.trim())
        put("guardianName", guardianName.trim())
        put("guardianTel", guardianTel.trim())
        put("applicationDate", applicationDate.trim())
        if (attachmentGroupUuid.isNotBlank()) put("attachmentGroupUuid", attachmentGroupUuid.trim())
    }

    /** 把后端错误码映射为可读提示文案。 */
    fun formatErrorMessage(code: String?, serverMessage: String?, httpCode: Int? = null): String =
        when (code) {
            "school_auth_required" -> "学校登录态已失效，请重新完成学校统一身份认证登录"
            "request_rejected" -> serverMessage?.takeIf { it.isNotBlank() } ?: "学工系统拒绝了本次请求"
            "invalid_params" -> serverMessage?.takeIf { it.isNotBlank() } ?: "申请参数不完整或格式有误"
            "payload_too_large" -> "附件或请求体过大（附件上限 20 MiB）"
            "upstream_error" -> "学工系统暂时不可达，请稍后重试"
            "unauthorized" -> "登录状态已失效，请重新登录"
            else -> serverMessage?.takeIf { it.isNotBlank() }
                ?: httpCode?.let { "请求失败（HTTP $it）" }
                ?: "网络异常，请稍后重试"
        }
}
